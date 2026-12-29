// PureTTS 0.9: use the Yomi weights independently of Chibi's speaker.
// Slots correspond to normalized Unicode scalar positions, not UTF-8 bytes.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn puretts_yomi_open(path: *const c_char) -> *mut zh_frontend::MiliYomiZh {
    if path.is_null() { return ptr::null_mut(); }
    catch_unwind(AssertUnwindSafe(|| {
        let Ok(p) = (unsafe { CStr::from_ptr(path) }).to_str() else { return ptr::null_mut() };
        match zh_frontend::MiliYomiZh::from_file(Path::new(p)) {
            Ok(model) => Box::into_raw(Box::new(model)),
            Err(_) => ptr::null_mut(),
        }
    })).unwrap_or(ptr::null_mut())
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn puretts_yomi_close(model: *mut zh_frontend::MiliYomiZh) {
    if !model.is_null() { unsafe { drop(Box::from_raw(model)) }; }
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn puretts_yomi_predict(model: *const zh_frontend::MiliYomiZh,
    input: *const u8, bytes: usize, slots: *mut u8, count: usize) -> i32 {
    if model.is_null() || input.is_null() || slots.is_null() || count==0 || count>4096 { return 0; }
    catch_unwind(AssertUnwindSafe(|| {
        let Ok(text)=std::str::from_utf8(unsafe { std::slice::from_raw_parts(input,bytes) }) else { return 0 };
        if text.chars().count()!=count { return 0; }
        let (pred,conf)=unsafe { &*model }.predict_with_conf(text);
        if pred.pinyin.len()!=count || conf.len()!=count { return 0; }
        let out=unsafe { std::slice::from_raw_parts_mut(slots,count*8) };
        out.fill(0);
        for (i,reading) in pred.pinyin.iter().enumerate() {
            let Some(py)=reading else {continue};
            if !conf[i].is_finite() || conf[i]<0.80 {continue}
            let b=py.as_bytes();
            if b.len()<2 || b.len()>7 || !matches!(b[b.len()-1],b'1'..=b'5') ||
               !b[..b.len()-1].iter().all(u8::is_ascii_lowercase) {continue}
            // NeuTTS encodes neutral tone with no digit.
            let len=if b[b.len()-1]==b'5' { b.len()-1 } else { b.len() };
            out[i*8..i*8+len].copy_from_slice(&b[..len]);
        }
        1
    })).unwrap_or(0)
}

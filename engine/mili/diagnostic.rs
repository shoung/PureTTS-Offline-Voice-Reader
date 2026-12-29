// PureTTS adaptation to chibi_tts_ffi/src/ffi.rs. The fixed probe never accesses user text.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn puretts_neural_yomi(handle: *const ChibiTtsHandle) -> i32 {
    if handle.is_null() { return 0; }
    let engine = &unsafe { &*handle }.engine;
    if !engine.has_mili_yomi_zh() { return 0; }
    catch_unwind(AssertUnwindSafe(|| {
        let Ok(front) = engine.frontend_mandarin("这把吉他弹得真好听，不是子弹") else { return 1; };
        if front.pinyin.get(4).is_some_and(|p| p == "tan2") &&
           front.pinyin.get(12).is_some_and(|p| p == "dan4") { 2 } else { 1 }
    })).unwrap_or(0)
}

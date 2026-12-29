package tw.listen.pocket;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Confined to the synthesis executor. Network voices require explicit selection. */
final class SystemNarrator {
    private static final Pattern FEMALE=Pattern.compile("(^|[^a-z])(female|woman|girl|f[0-9]+)([^a-z]|$)|女聲|女声|女性|여성|giọng nữ");
    private static final Pattern MALE=Pattern.compile("(^|[^a-z])(male|man|boy|m[0-9]+)([^a-z]|$)|男聲|男声|男性|남성|giọng nam");
    static int gender(String name,Set<String> features){
        StringBuilder label=new StringBuilder(name);
        if(features!=null)for(String f:features)if(f!=null && f.toLowerCase(Locale.ROOT).matches(".*(gender|male|woman|female).*"))label.append(' ').append(f);
        String s=label.toString().toLowerCase(Locale.ROOT);
        if(FEMALE.matcher(s).find())return 0;
        if(MALE.matcher(s).find())return 1;
        return 2;
    }
    static final class Option {
        final String engine, name, language, provider;
        final int gender;
        final boolean network;
        Option(String e,String n,String l,boolean net,String provider,Set<String> features) {
            engine=e;name=n;language=l;network=net;this.provider=provider;
            gender=SystemNarrator.gender(name,features);
        }
        String id() { return "system:"+engine+":"+name; }
    }
    private TextToSpeech tts;
    private String engine;
    private final Context context;
    SystemNarrator(Context c) { context=c.getApplicationContext(); }
    private void open(String requested) throws IOException {
        if (tts!=null && Objects.equals(engine,requested)) return;
        close();
        CountDownLatch ready=new CountDownLatch(1);
        AtomicInteger status=new AtomicInteger(TextToSpeech.ERROR);
        TextToSpeech instance=new TextToSpeech(context,s->{ status.set(s); ready.countDown(); },requested);
        try {
            if (!ready.await(15,TimeUnit.SECONDS) || status.get()!=TextToSpeech.SUCCESS)
                throw new IOException("系統語音引擎無法啟動");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); instance.shutdown(); throw new IOException(e);
        } catch (IOException e) { instance.shutdown(); throw e; }
        tts=instance; engine=requested;
    }
    List<Option> options() throws IOException {
        open(null);
        Map<String,String> engines=new LinkedHashMap<>();
        for (TextToSpeech.EngineInfo info:tts.getEngines()){
            String brand="com.google.android.tts".equals(info.name)?"Google":
                    info.name.contains("samsung")?"Samsung":info.label;
            engines.put(info.name,brand==null||brand.isEmpty()||brand.length()>24?"Android":brand);
        }
        List<Option> result=new ArrayList<>();
        for (String e:engines.keySet()) {
            try {
                open(e);
                Set<Voice> voices=tts.getVoices();
                if (voices!=null) for (Voice v:voices)
                    if (!v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                        result.add(new Option(e,v.getName(),v.getLocale().toLanguageTag(),v.isNetworkConnectionRequired(),engines.get(e),v.getFeatures()));
            } catch (IOException | RuntimeException ignored) { close(); }
        }
        return result;
    }
    short[] speak(String text,String requested,String name,String language,boolean allowNetwork) throws IOException {
        open(requested);
        Locale locale=Locale.forLanguageTag(language);
        Voice chosen=null;
        Set<Voice> voices=tts.getVoices();
        if (voices!=null) for (Voice v:voices) {
            if (v.isNetworkConnectionRequired() && !allowNetwork) continue;
            if (v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
            if (name!=null && !name.isEmpty()) {
                if (name.equals(v.getName())) { chosen=v; break; }
            } else if (v.getLocale().getLanguage().equals(locale.getLanguage())) {
                if (chosen==null || (!v.isNetworkConnectionRequired() && chosen.isNetworkConnectionRequired())
                    || (v.isNetworkConnectionRequired()==chosen.isNetworkConnectionRequired() && v.getLocale().equals(locale))) chosen=v;
            }
        }
        if (chosen==null || tts.setVoice(chosen)!=TextToSpeech.SUCCESS)
            throw new IOException("找不到可用的系統聲線，請先安裝離線語音");
        File file=File.createTempFile("speech-", ".wav", context.getCacheDir());
        CountDownLatch done=new CountDownLatch(1);
        AtomicInteger result=new AtomicInteger(TextToSpeech.ERROR);
        String id=UUID.randomUUID().toString();
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            public void onStart(String u) {}
            public void onDone(String u) { if (id.equals(u)) { result.set(TextToSpeech.SUCCESS); done.countDown(); } }
            public void onError(String u) { if (id.equals(u)) done.countDown(); }
        });
        try {
            if (tts.synthesizeToFile(text,null,file,id)!=TextToSpeech.SUCCESS ||
                !done.await(90,TimeUnit.SECONDS) || result.get()!=TextToSpeech.SUCCESS) {
                tts.stop(); throw new IOException("系統語音合成失敗");
            }
            return readWave(file);
        } catch (InterruptedException e) {
            tts.stop(); Thread.currentThread().interrupt(); throw new IOException(e);
        } finally { file.delete(); }
    }
    private static boolean tag(byte[] b,int p,String s) {
        for (int i=0;i<4;i++) if (b[p+i]!=(byte)s.charAt(i)) return false;
        return true;
    }
    private static short[] readWave(File f) throws IOException {
        try (RandomAccessFile in=new RandomAccessFile(f,"r")) {
            if (in.length()<44 || in.length()>64*1024*1024) throw new IOException("語音檔案格式錯誤");
            byte[] bytes=new byte[(int)in.length()]; in.readFully(bytes);
            ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            if (!tag(bytes,0,"RIFF") || !tag(bytes,8,"WAVE")) throw new IOException("語音檔案格式錯誤");
            int rate=0, channels=0, bits=0, format=0, start=0, size=0;
            for (int p=12;p+8<=bytes.length;) {
                int len=b.getInt(p+4);
                if (len<0 || (long)p+8+len>bytes.length) throw new IOException("語音檔案不完整");
                if (tag(bytes,p,"fmt ") && len>=16) {
                    format=b.getShort(p+8)&65535; channels=b.getShort(p+10)&65535;
                    rate=b.getInt(p+12); bits=b.getShort(p+22)&65535;
                } else if (tag(bytes,p,"data")) { start=p+8; size=len; break; }
                p+=8+len+(len&1);
            }
            if (format!=1 || bits!=16 || channels<1 || channels>8 || rate<8000 || rate>192000 || start==0)
                throw new IOException("不支援的系統語音格式");
            int count=size/(channels*2);
            if (count==0 || (long)count*24000/rate>24000*120) throw new IOException("語音長度異常");
            short[] mono=new short[count];
            for (int i=0;i<count;i++) {
                int sum=0;
                for (int c=0;c<channels;c++) sum+=b.getShort(start+(i*channels+c)*2);
                mono[i]=(short)(sum/channels);
            }
            int n=(int)((long)count*24000/rate);
            short[] out=new short[n];
            for (int i=0;i<n;i++) {
                double x=(double)i*rate/24000;
                int a=Math.min(count-1,(int)x), z=Math.min(count-1,a+1);
                out[i]=(short)(mono[a]+(mono[z]-mono[a])*(x-a));
            }
            return out;
        }
    }
    void close() { if (tts!=null) { tts.shutdown(); tts=null; } engine=null; }
}

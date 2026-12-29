package tw.listen.pocket;

import android.content.Context;
import android.content.res.AssetManager;
import android.icu.text.Transliterator;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class Narrator {
    private long handle;
    private File folder, cloneFolder;
    private Transliterator converter;
    private SystemNarrator system;
    private String currentVoice="";
    private long mili;
    private long yomiHandle;
    private static native long openCorrection(String path);
    private static native void closeCorrection(long bridge);
    private static native short[] renderAssisted(long model,byte[] text,String language,long bridge);
    private String miliId="";
    private static native long openMili(String speaker,String yomi);
    private static native short[] renderMili(long handle,byte[] input);
    private static native void closeMili(long handle);
    private static native long openEngine(String location);
    private static native void setNativeVoice(long handle,String path,byte[] transcript,String language);
    private static native void createNativeVoice(long handle,String encoder,short[] samples,byte[] transcript,String output,int[] warnings);
    private static native short[] render(long handle,byte[] input,String language);
    private static native void closeEngine(long handle);
    private static byte[] utf8(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static void copy(AssetManager assets,String path,File dest) throws IOException {
        String[] files=assets.list(path);
        if (files!=null && files.length>0) {
            if (!dest.isDirectory() && !dest.mkdirs()) throw new IOException("無法建立語音資料夾");
            for (String name:files) copy(assets,path+"/"+name,new File(dest,name));
        } else {
            if (dest.isFile()) return;
            File partial=new File(dest.getParentFile(),dest.getName()+".partial");
            try (InputStream in=assets.open(path,AssetManager.ACCESS_STREAMING);
                 FileOutputStream out=new FileOutputStream(partial)) {
                byte[] buf=new byte[131072]; int n;
                while ((n=in.read(buf))!=-1) out.write(buf,0,n);
                out.getFD().sync();
            }
            if (!partial.renameTo(dest)) throw new IOException("無法儲存語音資料");
        }
    }
    void init(Context c) {
        if (system==null) system=new SystemNarrator(c);
        if (cloneFolder==null) cloneFolder=new File(c.getNoBackupFilesDir(),"personal-voice");
        if (converter==null) {
            try { converter=Transliterator.getInstance("Traditional-Simplified"); }
            catch (RuntimeException ignored) { }
        }
    }
    private void prepare(Context c) throws IOException {
        init(c);
        releaseMili();
        if (handle!=0) return;
        System.loadLibrary("neutts"); System.loadLibrary("paper");
        folder=new File(c.getNoBackupFilesDir(),"mini1-v1");
        File marker=new File(folder,"ready-v12");
        if (!marker.isFile()) { copy(c.getAssets(),"tts",folder); marker.createNewFile(); }
        handle=openEngine(folder.getAbsolutePath());
        if (handle==0) throw new IOException("無法啟動語音");
    }
    java.util.List<SystemNarrator.Option> systemOptions(Context c) throws IOException {
        init(c); return system.options();
    }
    private String readText(File f) throws IOException {
        try (BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.UTF_8))) {
            StringBuilder b=new StringBuilder(); String line;
            while ((line=r.readLine())!=null) { if (b.length()>0) b.append('\n'); b.append(line); }
            return b.toString().trim();
        }
    }
    private void releaseMili() {
        if (mili!=0) closeMili(mili);
        mili=0; miliId="";
    }
    private void releaseCorrection() {
        if (yomiHandle!=0) closeCorrection(yomiHandle);
        yomiHandle=0;
    }
    private long correctionModel(Context c) {
        if (yomiHandle!=0) return yomiHandle;
        try {
            System.loadLibrary("mili");
            File dir=new File(c.getNoBackupFilesDir(),"mili-5e3e9c79");
            if (!dir.isDirectory() && !dir.mkdirs()) return 0;
            File model=new File(dir,"mili-yomi-zh-q8_0.gguf");
            copy(c.getAssets(),"mili/"+model.getName(),model);
            yomiHandle=openCorrection(model.getAbsolutePath());
        } catch (IOException | LinkageError | SecurityException unavailable) {
            return 0;
        }
        return yomiHandle;
    }
    private short[] speakMili(Context c,String text,String id) throws IOException {
        releaseCorrection();
        if (!id.equals(miliId)) {
            releaseMili();
            if (handle!=0) { closeEngine(handle); handle=0; currentVoice=""; }
            System.loadLibrary("mili");
            // The GGUF files are immutable. Keep only the active speaker in memory.
            File dir=new File(c.getNoBackupFilesDir(),"mili-5e3e9c79");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("無法建立語音資料夾");
            String speaker="mili-tts-zh-"+id.substring(5)+"-q8_0.gguf";
            File model=new File(dir,speaker), yomi=new File(dir,"mili-yomi-zh-q8_0.gguf");
            copy(c.getAssets(),"mili/"+speaker,model);
            copy(c.getAssets(),"mili/"+yomi.getName(),yomi);
            mili=openMili(model.getAbsolutePath(),yomi.getAbsolutePath());
            if (mili==0) throw new IOException("無法啟動語音");
            miliId=id;
        }
        // The Mandarin frontend handles traditional characters and context itself.
        return renderMili(mili,utf8(text.replace('\0',' ')));
    }
    short[] speak(Context c,String original,String language,String id) throws IOException {
        return speak(c,original,language,id,false);
    }
    short[] speak(Context c,String original,String language,String id,boolean correction) throws IOException {
        init(c);
        String text=original;
        if ("system:auto".equals(id)) return system.speak(text,null,null,language,false);
        if (id!=null && id.startsWith("system:")) {
            String[] pieces=id.split(":",3);
            if (pieces.length!=3) throw new IOException("系統聲線無效");
            return system.speak(text,pieces[1],pieces[2],language,true);
        }
        String selected=id==null || id.isEmpty() ? defaultVoice(language) : id;
        if ("zh".equals(language) && selected.matches("mili-(suqing|linxi|luchuan)"))
            return speakMili(c,original,selected);
        prepare(c);
        if ("zh".equals(language) && converter!=null) text=converter.transliterate(original);
        if (!selected.equals(currentVoice)) {
            if ("mine".equals(selected)) {
                File mtv=new File(cloneFolder,"mine.mtv"), txt=new File(cloneFolder,"mine.txt");
                if (!mtv.isFile() || !txt.isFile()) throw new IOException("找不到個人聲線");
                setNativeVoice(handle,mtv.getAbsolutePath(),utf8(readText(txt)),"zh");
            } else {
                if (!selected.matches("mei|wei|amelia|oscar|minji|junho")) throw new IOException("聲線無效");
                String transcript=readText(new File(folder,selected+".txt"));
                setNativeVoice(handle,new File(folder,selected+".mtv").getAbsolutePath(),utf8(transcript),language);
            }
            currentVoice=selected;
        }
        boolean use=correction && "zh".equals(language) && selected.matches("mei|wei|mine");
        if (!use) releaseCorrection();
        return part(text,language,0,use?correctionModel(c):0);
    }
    static String defaultVoice(String language) {
        return "zh".equals(language)?"mili-suqing":"en".equals(language)?"amelia":"ko".equals(language)?"minji":"";
    }
    private short[] part(String text,String language,int depth,long bridge) {
        byte[] input=utf8(text);
        short[] audio=bridge==0 ? render(handle,input,language) : renderAssisted(handle,input,language,bridge);
        if (audio==null && bridge!=0) audio=render(handle,input,language);
        if (audio!=null || depth>=3 || text.codePointCount(0,text.length())<4) return audio;
        int mid=text.offsetByCodePoints(0,text.codePointCount(0,text.length())/2);
        short[] a=part(text.substring(0,mid),language,depth+1,bridge);
        short[] b=part(text.substring(mid),language,depth+1,bridge);
        if (a==null || b==null) return null;
        short[] result=Arrays.copyOf(a,a.length+b.length);
        System.arraycopy(b,0,result,a.length,b.length); return result;
    }
    int createClone(Context c,short[] samples,String transcript) throws IOException {
        if (samples==null || samples.length<24000 || samples.length>24000*20 || transcript==null || transcript.trim().isEmpty())
            throw new IOException("請提供 1 至 20 秒錄音與完整逐字稿");
        prepare(c);
        if (!cloneFolder.isDirectory() && !cloneFolder.mkdirs()) throw new IOException("無法建立個人聲線資料夾");
        File temp=new File(cloneFolder,"pending.mtv");
        int[] warnings=new int[1];
        createNativeVoice(handle,new File(folder,"neutts-voice-encoder-q8_0.gguf").getAbsolutePath(),samples,utf8(transcript),temp.getAbsolutePath(),warnings);
        File txt=new File(cloneFolder,"pending.txt");
        try (FileOutputStream out=new FileOutputStream(txt)) { out.write(utf8(transcript)); out.getFD().sync(); }
        File target=new File(cloneFolder,"mine.mtv"), targetTxt=new File(cloneFolder,"mine.txt");
        if (!temp.renameTo(target) || !txt.renameTo(targetTxt)) throw new IOException("無法儲存個人聲線");
        currentVoice="";
        return warnings[0];
    }
    boolean hasClone(Context c) {
        init(c); return new File(cloneFolder,"mine.mtv").isFile() && new File(cloneFolder,"mine.txt").isFile();
    }
    void deleteClone(Context c) throws IOException {
        init(c);
        File voice=new File(cloneFolder,"mine.mtv"), transcript=new File(cloneFolder,"mine.txt");
        if (voice.exists() && !voice.delete()) throw new IOException("無法刪除個人聲線");
        if (transcript.exists() && !transcript.delete()) throw new IOException("無法刪除個人聲線");
        currentVoice="";
    }
    void close() {
        releaseCorrection();
        releaseMili();
        if (handle!=0) closeEngine(handle);
        handle=0; currentVoice="";
        if (system!=null) system.close();
    }
}

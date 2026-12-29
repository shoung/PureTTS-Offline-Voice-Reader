package tw.listen.pocket;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.*;
import android.util.Log;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Locale;
import java.util.function.Consumer;

public final class ReadingService extends Service {
    static final String PLAY="play", PAUSE="pause", PREV="prev", NEXT="next";
    static final int ID=16;
    final class Local extends Binder { ReadingService get() { return ReadingService.this; } }
    private final Local binder=new Local();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService jobs=Executors.newSingleThreadExecutor();
    private static final ExecutorService discovery=Executors.newSingleThreadExecutor();
    private Narrator voice=new Narrator();
    private final AudioAttributes speech=new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private AudioManager sound;
    private AudioFocusRequest focus;
    private MediaSession session;
    private NotificationManager notices;
    private PowerManager.WakeLock wake;
    private SharedPreferences resume;
    private volatile int generation;
    private volatile boolean closed;
    private AudioTrack track;
    private int frames, playbackStartFrames, pending=-1, buffered=-1, offsetMs;
    private long lastSaved;
    private float rate=1f;
    private short[] nextAudio;
    private boolean foreground, notified;
    private static final int EXPORT_ID=17;
    private static final ExecutorService exports=Executors.newSingleThreadExecutor();
    private volatile boolean exporting, exportCancelled;
    private boolean exportCommitted;
    private final Object exportGate=new Object();
    private volatile int exportProgress;
    private volatile String exportMessage="";

    public boolean exporting() { return exporting; }
    public int exportPercent() { return exportProgress; }
    public String exportStatus() { return exportMessage; }
    public void cancelExport() {
        synchronized (exportGate) {
            if (!exporting || exportCommitted) return;
            exportCancelled=true;
        }
        exportMessage=L.t(this,"正在取消匯出");
        changed();
    }
    // Called on the main thread after the user chooses a new SAF document.
    public void startExport(android.net.Uri dest) {
        if (busy || exporting || closed || book==null || dest==null) return;
        String selected=voiceId();
        String language=effectiveLanguage;
        final boolean correction=aiZhCorrection();
        boolean supported=("zh".equals(language) && selected.matches("mei|wei|mine|mili-suqing|mili-linxi|mili-luchuan")) ||
            ("en".equals(language) && selected.matches("amelia|oscar")) ||
            ("ko".equals(language) && selected.matches("minji|junho"));
        if (!supported || ("mine".equals(selected) && !hasClone())) {
            toast(L.t(this,"請選擇內建離線聲線或個人聲線")); return;
        }
        if (playing) pause();
        stopPreview(); reset();
        final Book snapshot=book;
        exporting=true; exportCancelled=false; exportCommitted=false; exportProgress=0; busy=true;
        exportMessage=L.t(this,"正在匯出 MP3");
        ui.removeCallbacks(expire);
        try {
            startForegroundService(new Intent(this,ReadingService.class).setAction("export"));
            int type=Build.VERSION.SDK_INT>=35 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
                : ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
            startForeground(EXPORT_ID,exportNotice(false),type);
        } catch (RuntimeException e) {
            exporting=false; busy=false; exportMessage=L.t(this,"無法啟動匯出");
            toast(exportMessage); changed(); return;
        }
        changed();
        // Release the playback model after any pending synthesis, before loading the export model.
        jobs.execute(()->{
            voice.close();
            voice=new Narrator();
            exports.execute(()->runExport(dest,snapshot,language,selected,correction));
        });
    }
    private void runExport(android.net.Uri dest,Book snapshot,String language,String selected,boolean correction) {
        PowerManager.WakeLock lock=getSystemService(PowerManager.class).newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,"tw.listen.pocket:export");
        boolean success=false;
        try {
            lock.acquire();
            Mp3Export.run(getApplicationContext(),dest,snapshot,language,selected,correction,new Mp3Export.Progress() {
                public boolean cancelled() { return exportCancelled || closed; }
                public void update(int completed,int total) {
                    int percent=(int)(100L*completed/Math.max(1,total));
                    if (percent==exportProgress) return;
                    exportProgress=percent;
                    ui.post(()->{
                        if (!exporting || closed) return;
                        if (!exportCancelled) exportMessage=String.format(Locale.TAIWAN,
                            L.t(ReadingService.this,"正在匯出 MP3：%d%%"),exportProgress);
                        notices.notify(EXPORT_ID,exportNotice(false)); changed();
                    });
                }
            });
            synchronized (exportGate) {
                success=!exportCancelled && !closed;
                if (success) exportCommitted=true;
            }
            if (!success) Mp3Export.clearCompletedDestination(getApplicationContext(),dest);
        } catch (Exception | LinkageError | OutOfMemoryError e) {
            Log.w("PocketReader","MP3 export stopped",e);
        } finally { if (lock.isHeld()) lock.release(); }
        final boolean ok=success;
        ui.post(()->{
            if (closed) return;
            exporting=false; busy=false;
            exportMessage=exportCancelled ? L.t(this,"已取消匯出") : ok ? L.t(this,"MP3 匯出完成")
                : L.t(this,"匯出失敗，請確認目的檔案與儲存空間");
            stopForeground(STOP_FOREGROUND_REMOVE);
            if (notified) dismiss();
            else stopSelf();
            notices.notify(EXPORT_ID,exportNotice(true));
            toast(exportMessage); changed();
        });
    }
    private Notification exportNotice(boolean done) {
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=new Notification.Builder(this,"read").setSmallIcon(R.drawable.listening)
            .setContentIntent(open).setContentTitle(book==null?L.t(this,"匯出 MP3"):book.title)
            .setContentText(exportMessage).setOnlyAlertOnce(true).setOngoing(!done)
            .setVisibility(Notification.VISIBILITY_PRIVATE);
        if (!done) {
            Intent cancel=new Intent(this,ReadingService.class).setAction("cancel-export");
            b.setProgress(100,exportProgress,false).addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,L.t(this,"取消匯出"),PendingIntent.getService(
                    this,17,cancel,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build());
        }
        return b.build();
    }
    private volatile List<SystemNarrator.Option> systemVoices=Collections.emptyList();
    private volatile boolean systemReady;
    private String effectiveLanguage="zh";
    private long sleepUntil;
    private String warning="";
    private volatile int previewGeneration;
    private AudioTrack previewTrack;
    public static final class VoiceOption {
        public final String id,label,detail;
        public final boolean online;
        VoiceOption(String id,String label,String detail,boolean online) {
            this.id=id; this.label=label; this.detail=detail; this.online=online;
        }
    }
    Book book;
    Runnable listener;
    boolean playing, busy, finished;
    int position;

    public static final class Entry {
        public final long id, updatedAt;
        public final String title;
        public final int position, count, offsetMs;
        public final boolean finished;
        Entry(long id, String title, int position, int count, int offsetMs, long updatedAt, boolean finished) {
            this.id=id; this.title=title; this.position=position; this.count=count;
            this.offsetMs=offsetMs; this.updatedAt=updatedAt; this.finished=finished;
        }
        JSONObject json() throws JSONException {
            return new JSONObject().put("id",id).put("title",title).put("position",position)
                .put("count",count).put("offsetMs",offsetMs).put("updatedAt",updatedAt).put("finished",finished);
        }
        static Entry parse(String json) throws JSONException {
            JSONObject o=new JSONObject(json);
            return new Entry(o.getLong("id"),o.getString("title"),o.getInt("position"),
                o.getInt("count"),o.optInt("offsetMs",0),o.optLong("updatedAt",0),o.optBoolean("finished",false));
        }
    }

    public List<Entry> history() {
        ArrayList<Entry> entries=new ArrayList<>();
        for (String key:resume.getAll().keySet()) {
            if (!key.startsWith("entry:")) continue;
            try { entries.add(Entry.parse(resume.getString(key,""))); }
            catch (JSONException | ClassCastException ignored) {}
        }
        entries.sort((a,b)->Long.compare(b.updatedAt,a.updatedAt));
        return entries;
    }

    private static String shortLanguage(String tag) {
        if (tag==null || tag.isEmpty()) return "";
        String l=Locale.forLanguageTag(tag.replace('_','-')).getLanguage();
        return "cmn".equals(l) || "yue".equals(l) ? "zh" : l;
    }
    private String detectLanguage(Book b) {
        if (b==null) return "zh";
        String declared=shortLanguage(b.language);
        if (!declared.isEmpty() && !"und".equals(declared)) return declared;
        int han=0,kana=0,hangul=0,latin=0,vietnamese=0;
        for (int i=0;i<Math.min(20,b.parts.size());i++) {
            String s=b.parts.get(i);
            for (int p=0;p<s.length();) {
                int cp=s.codePointAt(p); p+=Character.charCount(cp);
                if (cp>=0x3040 && cp<=0x30ff) kana++;
                else if ((cp>=0x1ea0 && cp<=0x1ef9) || "đĐơƠưƯăĂ".indexOf(cp)>=0) vietnamese++;
                else if (cp>=0xac00 && cp<=0xd7af) hangul++;
                else if (Character.UnicodeScript.of(cp)==Character.UnicodeScript.HAN) han++;
                else if (cp<128 && Character.isLetter(cp)) latin++;
            }
        }
        if (kana>0 && kana*12>=han && kana*16>=latin) return "ja";
        if (hangul>han && hangul*2>latin) return "ko";
        if (vietnamese>=2 && vietnamese*3>han) return "vi";
        if (latin>han*5) return "en";
        return han>0 ? "zh" : latin>0 ? "en" : "zh";
    }
    public String languageOverride() {
        return book==null ? "" : resume.getString("lang:"+book.id,"");
    }
    public String language() { return effectiveLanguage; }
    private void updateLanguage() {
        String override=languageOverride();
        effectiveLanguage=override.isEmpty() ? detectLanguage(book) : override;
    }
    public void setLanguage(String lang) {
        if (book==null || busy) return;
        String next=shortLanguage(lang);
        if (next.equals(languageOverride())) return;
        boolean was=playing;
        if (was) pause();
        reset();
        resume.edit().putString("lang:"+book.id,next).apply();
        updateLanguage(); offsetMs=0; finished=false; remember();
        if (was) play();
        changed();
    }
    public List<String> languages() {
        java.util.LinkedHashSet<String> result=new java.util.LinkedHashSet<>();
        Collections.addAll(result,"zh","en","ko");
        for (SystemNarrator.Option o:systemVoices) result.add(shortLanguage(o.language));
        result.remove("");
        return new ArrayList<>(result);
    }
    public List<VoiceOption> voices() {
        ArrayList<VoiceOption> list=new ArrayList<>();
        String[] nativeIds="zh".equals(effectiveLanguage)?new String[]{"mei","wei"}:
            "en".equals(effectiveLanguage)?new String[]{"amelia","oscar"}:
            "ko".equals(effectiveLanguage)?new String[]{"minji","junho"}:new String[0];
        if ("zh".equals(effectiveLanguage)) {
            for (String id:new String[]{"mili-suqing","mili-linxi","mili-luchuan"})
                list.add(new VoiceOption(id,VoiceNames.builtIn(id),"Mili-TTS · "+L.t("離線 · 破音字模型"),false));
        }
        for (String id:nativeIds) list.add(new VoiceOption(id,VoiceNames.builtIn(id),"NeuTTS · "+L.t("離線"),false));
        if ("zh".equals(effectiveLanguage) && hasClone()) list.add(new VoiceOption("mine",L.t("我的聲線"),L.t("離線"),false));
        ArrayList<SystemNarrator.Option> filtered=new ArrayList<>();
        for (SystemNarrator.Option o:systemVoices) {
            if (effectiveLanguage.equals(shortLanguage(o.language)))filtered.add(o);
        }
        VoiceNames.append(list,filtered);
        return list;
    }
    public String voiceId() {
        String fallback=Narrator.defaultVoice(effectiveLanguage);
        if (fallback.isEmpty()) fallback="system:auto";
        String id=resume.getString("voice:"+effectiveLanguage,fallback);
        return "hao".equals(id)?"wei":id;
    }
    boolean mineSelected(){return "mine".equals(resume.getString("voice:zh","")) && hasClone();}
    boolean applyMine(){
        if(!hasClone())return false;
        if("zh".equals(effectiveLanguage))selectVoice("mine");
        else resume.edit().putString("voice:zh","mine").apply();
        return mineSelected();
    }
    public boolean aiZhCorrection() { return resume.getBoolean("aiZhCorrection",false); }
    public boolean correctionAvailable() {
        return "zh".equals(effectiveLanguage) && voiceId().matches("mei|wei|mine");
    }
    public void setAiZhCorrection(boolean enabled) {
        if (busy || aiZhCorrection()==enabled) return;
        boolean affected=correctionAvailable(), was=playing;
        stopPreview();
        if (affected) {
            if (was) pause();
            reset();
            offsetMs=0;
        }
        resume.edit().putBoolean("aiZhCorrection",enabled).apply();
        if (affected) {
            remember();
            if (was) play();
        }
        changed();
    }
    public void selectVoice(String id) {
        if (busy || id==null || id.equals(voiceId())) return;
        boolean valid=false;
        for (VoiceOption o:voices()) if (o.id.equals(id)) { valid=true; break; }
        if (!valid) return;
        boolean was=playing;
        if (was) pause();
        reset();
        resume.edit().putString("voice:"+effectiveLanguage,id).apply();
        offsetMs=0; remember();
        if (was) play();
        changed();
    }
    public boolean systemReady() { return systemReady; }
    public void stopPreview() {
        previewGeneration++;
        previewId=null;
        previewFinished=null;
        if (previewTrack!=null) {
            previewTrack.release();
            previewTrack=null;
        }
        ui.removeCallbacks(previewEnd);
    }
    private final Runnable previewEnd=new Runnable() {
        @Override public void run() {
            if (previewTrack==null) return;
            if (previewTrack.getPlayState()==AudioTrack.PLAYSTATE_PLAYING &&
                    previewTrack.getPlaybackHeadPosition()<previewFrames) ui.postDelayed(this,100);
            else finishPreview();
        }
    };
    private int previewFrames;
    private String previewId;
    private Runnable previewFinished;
    boolean previewing(String id) { return id!=null && id.equals(previewId); }
    private void finishPreview() {
        Runnable callback=previewFinished;
        stopPreview();
        if (callback!=null) callback.run();
    }
    public void previewVoice(String id) { previewVoice(id,null); }
    public void previewVoice(String id,Runnable finished) {
        if (busy || id==null) return;
        if (previewing(id)) { stopPreview(); return; }
        String lang;
        switch (id) {
            case "mei": case "wei": case "mine": case "mili-suqing": case "mili-linxi": case "mili-luchuan": lang="zh"; break;
            case "amelia": case "oscar": lang="en"; break;
            case "minji": case "junho": lang="ko"; break;
            default:
                lang=null;
                for (SystemNarrator.Option o:systemVoices)
                    if (o.id().equals(id)) { lang=shortLanguage(o.language); break; }
                if (lang==null) return;
        }
        if (playing) pause();
        reset(); stopPreview();
        previewId=id;
        previewFinished=finished;
        final int token=previewGeneration;
        final String language=lang;
        String sample="zh".equals(lang)?"你好，這是朗讀聲線的試聽。":
            "en".equals(lang)?"Hello, this is a voice preview.":
            "ko".equals(lang)?"안녕하세요. 음성 미리 듣기입니다.":"ja".equals(lang)?"こんにちは。音声の試聴です。":
            "vi".equals(lang)?"Xin chào, đây là bản nghe thử giọng đọc.":"Hello, this is a voice preview.";
        final boolean correction=aiZhCorrection();
        final String passage=finished!=null && "zh".equals(language) && "zh".equals(effectiveLanguage) && book!=null &&
            position>=0 && position<book.parts.size() ? book.parts.get(position) : sample;
        jobs.execute(()->{
            try {
                if (closed || token!=previewGeneration) return;
                short[] pcm=voice.speak(getApplicationContext(),passage,language,id,correction);
                ui.post(()->{
                    if (closed || token!=previewGeneration) return;
                    if (pcm==null || pcm.length==0) { finishPreview(); toast(L.t("無法試聽聲線")); return; }
                    try {
                        previewFrames=pcm.length;
                        previewTrack=new AudioTrack.Builder().setAudioAttributes(speech)
                            .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                            .setBufferSizeInBytes(pcm.length*2).setTransferMode(AudioTrack.MODE_STATIC).build();
                        if (previewTrack.write(pcm,0,pcm.length)!=pcm.length) throw new IllegalStateException();
                        previewTrack.play(); ui.postDelayed(previewEnd,100);
                    } catch (RuntimeException e) { finishPreview(); toast(L.t("無法試聽聲線")); }
                });
            } catch (Exception | LinkageError | OutOfMemoryError e) {
                ui.post(()->{ if (!closed && token==previewGeneration) { finishPreview(); toast(L.t("無法試聽聲線")); } });
            }
        });
    }
    public boolean hasClone() { return new java.io.File(getNoBackupFilesDir(),"personal-voice/mine.mtv").isFile()
            && new java.io.File(getNoBackupFilesDir(),"personal-voice/mine.txt").isFile(); }
    public String cloneWarning() { return warning; }
    public void createClone(short[] mono24k,String transcript,Consumer<String> callback) {
        if (busy) return;
        short[] copy=mono24k==null?null:mono24k.clone();
        boolean was=playing;
        if (was) pause();
        reset(); stopPreview();
        jobs.execute(()->{
            String error="";
            int flags=0;
            try { flags=voice.createClone(getApplicationContext(),copy,transcript); }
            catch (Exception | LinkageError | OutOfMemoryError e) { error=L.t("建立個人聲線失敗，請確認錄音與逐字稿"); }
            final String message=error;
            final int w=flags;
            ui.post(()->{
                if (closed) return;
                warning=(w&1)!=0?L.t("錄音偏短，聲線可能較不相似"):(w&2)!=0?L.t("錄音偏長，合成可能較慢"):
                    (w&4)!=0?L.t("錄音頭尾可能有雜音"):(w&8)!=0?L.t("部分字詞時間可能有誤"):"";
                if (callback!=null) callback.accept(message);
                changed();
                if (was && !playing) play();
            });
        });
    }
    public void deleteClone() {
        if (busy) return;
        boolean active="zh".equals(effectiveLanguage) && "mine".equals(voiceId());
        boolean was=active && playing;
        if (was) pause();
        if (active) reset();
        busy=true;
        stopPreview();
        jobs.execute(()->{
            String error="";
            try { voice.deleteClone(getApplicationContext()); }
            catch (Exception e) { error=L.t("無法刪除個人聲線"); }
            final String message=error;
            ui.post(()->{
                if (closed) return;
                busy=false;
                if (message.isEmpty()) {
                    if ("mine".equals(resume.getString("voice:zh","")))
                        resume.edit().putString("voice:zh",Narrator.defaultVoice("zh")).apply();
                    warning="";
                } else toast(message);
                changed();
                if (was && !playing) play();
            });
        });
    }
    public long sleepRemainingMs() { return sleepUntil==0 ? 0 : Math.max(0,sleepUntil-SystemClock.elapsedRealtime()); }
    private final Runnable sleepCheck=()->{
        if (sleepUntil!=0 && SystemClock.elapsedRealtime()>=sleepUntil) {
            sleepUntil=0; if (playing) pause(); stopPreview(); changed();
        }
    };
    public void sleepMinutes(int minutes) {
        ui.removeCallbacks(sleepCheck);
        sleepUntil=minutes<=0?0:SystemClock.elapsedRealtime()+minutes*60000L;
        if (sleepUntil!=0) ui.postDelayed(sleepCheck,minutes*60000L);
        changed();
    }
    public void deleteHistory(long id) {
        if (busy) return;
        if (book!=null && book.id==id) {
            if (playing) pause();
            reset(); dismiss(); book=null; position=offsetMs=0; finished=false;
            resume.edit().remove("id").remove("part").remove("offsetMs").apply();
            updateLanguage();
        }
        resume.edit().remove("entry:"+id).remove("lang:"+id).apply();
        Book.delete(this,id); changed();
    }

    public float speed() { return rate; }
    private static float validRate(float speed) {
        return speed==1f || speed==1.25f || speed==1.5f || speed==1.75f || speed==2f ? speed : 1f;
    }
    public void setSpeed(float speed) {
        rate=validRate(speed);
        resume.edit().putFloat("speed",rate).apply();
        if (track!=null) {
            try { applyRate(); }
            catch (RuntimeException e) { Log.w("PocketReader","Playback speed unavailable",e); }
        }
        changed();
    }
    private void applyRate() {
        track.setPlaybackParams(new PlaybackParams().allowDefaults().setPitch(1f).setSpeed(rate));
    }
    public int elapsedMs() {
        if (track==null) return offsetMs;
        int head=track.getPlaybackHeadPosition();
        return Math.max(0,Math.min(frames,playbackStartFrames+head))/24;
    }
    private final BroadcastReceiver unplug=new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (playing) pause(); }
    };
    @Override public void onCreate() {
        super.onCreate();
        L.init(this);
        resume=getSharedPreferences("page",MODE_PRIVATE);
        // Keep the 0.8 Chinese default on an in-place upgrade, including users
        // who never explicitly selected a voice. New installs use the new default.
        if (!resume.contains("voice:zh")) {
            try {
                android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
                boolean upgrade=info.lastUpdateTime>info.firstInstallTime || resume.contains("id");
                resume.edit().putString("voice:zh",upgrade?"mei":Narrator.defaultVoice("zh")).apply();
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) { }
        }
        rate=validRate(resume.getFloat("speed",1f));
        notices=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel("read",L.t("朗讀"),NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);
        notices.createNotificationChannel(channel);
        sound=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(speech).setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(change->{ if (change<0 && playing) pause(); },ui).build();
        wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
            "tw.listen.pocket:reading");
        wake.setReferenceCounted(false);
        session=new MediaSession(this,L.t("極簡聽書"));
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { play(); }
            @Override public void onPause() { pause(); }
            @Override public void onStop() { pause(); dismiss(); }
            @Override public void onSkipToNext() { jump(position+1); }
            @Override public void onSkipToPrevious() { jump(position-1); }
        },ui);
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if (Build.VERSION.SDK_INT>=33) registerReceiver(unplug,filter,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplug,filter);
        load(null);
        refreshSystemVoices();
    }
    public void refreshSystemVoices() {
        systemReady=false;
        discovery.execute(()->{
            SystemNarrator probe=new SystemNarrator(getApplicationContext());
            try {
                List<SystemNarrator.Option> list=probe.options();
                ui.post(()->{ if (!closed) { systemVoices=list; systemReady=true; changed(); } });
            } catch (Exception | LinkageError e) {
                Log.w("PocketReader","System speech unavailable",e);
                ui.post(()->{ if (!closed) { systemReady=true; changed(); } });
            } finally { probe.close(); }
        });
    }
    @Override public IBinder onBind(Intent intent) { return binder; }
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        String a=intent==null?null:intent.getAction();
        if ("cancel-export".equals(a)) cancelExport();
        else if (PLAY.equals(a)) {
            if (book!=null && !busy) play(); else stopSelfResult(id);
        } else if (PAUSE.equals(a)) pause();
        else if (PREV.equals(a)) jump(position-1);
        else if (NEXT.equals(a)) jump(position+1);
        return START_NOT_STICKY;
    }
    void load(IncomingBook source) {
        if (busy) return;
        if (playing) pause();
        if (book!=null) remember();
        busy=true;
        changed();
        long current=resume.getLong("id",-1);
        jobs.execute(()->{
            try {
                Book incoming=source==null ? (current==-1 ? Book.restore(this) : Book.restore(this,current)) : Book.read(this,source,history());
                ui.post(()->{
                    if (closed) return;
                    reset(); dismiss();
                    book=incoming;
                    position=offsetMs=0;
                    finished=false;
                    if (book!=null && (current==book.id || entry(book.id)!=null)) restorePlace(book.id);
                    updateLanguage();
                    busy=false;
                    remember();
                    changed();
                });
            } catch (Exception | OutOfMemoryError e) {
                ui.post(()->{
                    if (closed) return;
                    busy=false;
                    String m=e instanceof SecurityException ? L.t("來源 App 未提供讀取權限，請從「開啟書本」選擇檔案") :
                            e instanceof java.io.FileNotFoundException ? L.t("無法讀取分享的檔案，請下載後再從「開啟書本」選檔") : e.getMessage();
                    String translated=L.t(m);
                    toast(m!=null && (e instanceof SecurityException || e instanceof java.io.FileNotFoundException ||
                        !translated.equals(m) || (L.traditional() && m.matches("(?s)^[\\u3400-\\u9fff].*")))
                        ?translated:L.t("無法開啟這本書，請選擇 TXT、MD、EPUB 或 PDF 檔案"));
                    changed();
                });
            }
        });
    }

    public void openHistory(long id) {
        if (busy) return;
        if (book!=null && book.id==id) return;
        Entry entry=entry(id);
        if (entry==null) return;
        if (playing) pause();
        if (book!=null) remember();
        busy=true;
        changed();
        jobs.execute(()->{
            try {
                Book incoming=Book.restore(this,id);
                ui.post(()->{
                    if (closed) return;
                    busy=false;
                    if (incoming==null) { toast(L.t("找不到這本書的閱讀紀錄")); changed(); return; }
                    reset(); dismiss();
                    book=incoming;
                    restorePlace(id);
                    updateLanguage();
                    remember();
                    changed();
                });
            } catch (Exception | OutOfMemoryError e) {
                ui.post(()->{ if (!closed) { busy=false; toast(L.t("無法開啟閱讀紀錄")); changed(); } });
            }
        });
    }

    private Entry entry(long id) {
        try { return Entry.parse(resume.getString("entry:"+id,"")); }
        catch (JSONException | ClassCastException ignored) { return null; }
    }
    private void restorePlace(long id) {
        Entry e=entry(id);
        int part=e==null ? resume.getInt("part",0) : e.position;
        position=Math.max(0,Math.min(book.parts.size()-1,part));
        offsetMs=e==null ? Math.max(0,resume.getInt("offsetMs",0)) : Math.max(0,e.offsetMs);
        finished=e!=null && e.finished;
    }
    private void remember() {
        if (book==null) return;
        int ms=elapsedMs();
        long now=System.currentTimeMillis();
        Entry e=new Entry(book.id,book.title,position,book.parts.size(),ms,now,finished);
        try {
            resume.edit().putLong("id",book.id).putInt("part",position).putInt("offsetMs",ms)
                .putString("entry:"+book.id,e.json().toString()).apply();
            lastSaved=SystemClock.elapsedRealtime();
        } catch (JSONException ignored) {}
    }
    private void changed() {
        if (listener!=null) listener.run();
        if (!notified || book==null) return;
        long actions=PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE;
        if (position>0) actions|=PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if (position+1<book.parts.size()) actions|=PlaybackState.ACTION_SKIP_TO_NEXT;
        int state=!playing ? PlaybackState.STATE_PAUSED :
            (track==null ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PLAYING);
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
            .setState(state,PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?rate:0f).build());
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,book.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST,L.t("極簡聽書")).build());
        notices.notify(ID,notification());
    }
    private void toast(String msg) { Toast.makeText(this,L.t(msg),Toast.LENGTH_LONG).show(); }
    void toggle() { if (playing) pause(); else play(); }
    private void play() {
        if (book==null || busy || closed || playing) return;
        if (sleepUntil!=0) {
            ui.removeCallbacks(sleepCheck);
            long left=sleepRemainingMs();
            if (left==0) sleepUntil=0;
            else ui.postDelayed(sleepCheck,left);
        }
        stopPreview();
        if (finished) jump(0);
        try {
            startForegroundService(new Intent(this,ReadingService.class).setAction("keep"));
            playing=true;
            session.setActive(true);
            startForeground(ID,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            notified=foreground=true;
            if (sound.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                pause(); toast(L.t("目前無法取得音訊，請稍後再試")); return;
            }
            wake.acquire(10*60*1000L);
            if (track!=null) { track.play(); ui.postDelayed(checkEnd,100); }
            else fill();
            changed();
        } catch (RuntimeException e) { fail(e); }
    }
    private void pause() {
        if (!playing) return;
        playing=false;
        ui.removeCallbacks(checkEnd);
        if (track!=null) {
            try { track.pause(); } catch (IllegalStateException ignored) { reset(); }
        }
        if (wake.isHeld()) wake.release();
        sound.abandonAudioFocusRequest(focus);
        if (foreground) { stopForeground(STOP_FOREGROUND_DETACH); foreground=false; }
        remember();
        changed();
        ui.removeCallbacks(expire);
        ui.postDelayed(expire,5*60*1000L);
    }
    private final Runnable expire=()->{ if (!playing && !exporting) dismiss(); };
    private void dismiss() {
        if (exporting) return;
        if (!notified) return;
        session.setActive(false);
        notices.cancel(ID);
        notified=false;
        stopSelf();
    }
    void jump(int to) {
        if (busy || book==null || to<0 || to>=book.parts.size()) return;
        reset();
        finished=false;
        position=to;
        offsetMs=0;
        remember();
        if (playing) fill();
        changed();
    }
    boolean preparing() { return playing && track==null; }
    private void releaseTrack() {
        ui.removeCallbacks(checkEnd);
        if (track!=null) { track.release(); track=null; }
        playbackStartFrames=0;
    }
    private void reset() {
        generation++;
        if (track!=null) offsetMs=elapsedMs();
        releaseTrack();
        pending=buffered=-1;
        nextAudio=null;
    }

    // A single producer and at most one prefetched segment. Seeking invalidates old work.
    private void fill() {
        if (!playing || closed || busy) return;
        if (track==null && buffered==position) {
            short[] pcm=nextAudio;
            buffered=-1;
            nextAudio=null;
            if (pcm!=null && offsetMs>0 && (long)offsetMs*24>=pcm.length) pcm=null;
            if (pcm==null || pcm.length==0) {
                if (position+1<book.parts.size()) { position++; offsetMs=0; remember(); changed(); fill(); }
                else complete();
                return;
            }
            try {
                frames=pcm.length;
                playbackStartFrames=(int)Math.min(frames-1,(long)offsetMs*24);
                int remainingFrames=frames-playbackStartFrames;
                track=new AudioTrack.Builder().setAudioAttributes(speech)
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(24000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(remainingFrames*2).setTransferMode(AudioTrack.MODE_STATIC).build();
                if (track.write(pcm,playbackStartFrames,remainingFrames)!=remainingFrames)
                    throw new IllegalStateException("Incomplete audio");
                applyRate();
                wake.acquire(10*60*1000L);
                track.play();
                lastSaved=SystemClock.elapsedRealtime();
                ui.postDelayed(checkEnd,100);
                changed();
            } catch (RuntimeException e) { fail(e); return; }
        }
        int target=position+(track==null?0:1);
        if (target>=book.parts.size() || pending!=-1 || buffered==target) return;
        pending=target;
        int token=generation;
        String text=book.parts.get(target);
        String lang=effectiveLanguage, selected=voiceId();
        final boolean correction=aiZhCorrection();
        jobs.execute(()->{
            if (closed || token!=generation) return;
            try {
                short[] pcm=voice.speak(getApplicationContext(),text,lang,selected,correction);
                if (pcm==null || pcm.length==0) throw new java.io.IOException(L.t("語音合成未完成"));
                ui.post(()->{
                    if (closed || token!=generation) return;
                    pending=-1;
                    buffered=target;
                    nextAudio=pcm;
                    fill();
                });
            } catch (Exception | LinkageError | OutOfMemoryError e) {
                ui.post(()->{ if (!closed && token==generation) fail(e); });
            }
        });
    }
    private final Runnable checkEnd=new Runnable() {
        @Override public void run() {
            if (track==null || !playing || closed) return;
            int remaining=frames-playbackStartFrames-track.getPlaybackHeadPosition();
            if (remaining>0 && track.getPlayState()==AudioTrack.PLAYSTATE_PLAYING) {
                if (SystemClock.elapsedRealtime()-lastSaved>=2000) remember();
                ui.postDelayed(this,Math.max(25,Math.min(350,(int)(remaining/(24*rate)))));
                return;
            }
            offsetMs=frames/24;
            releaseTrack();
            if (position+1>=book.parts.size()) { complete(); return; }
            position++;
            offsetMs=0;
            remember();
            fill();
            if (track==null) changed();
        }
    };
    private void complete() {
        finished=true;
        pause();
        dismiss();
    }
    private void fail(Throwable why) {
        Log.e("PocketReader","Offline playback failed",why);
        reset();
        pause();
        dismiss();
        String message=why.getMessage();
        toast(message!=null && message.startsWith("找不到可用的系統聲線") ? message :
            L.t("無法朗讀，請確認聲線及手機的可用儲存空間，再按播放重試"));
        changed();
    }
    private Notification.Action action(int icon, String label, String command, int request) {
        Intent i=new Intent(this,ReadingService.class).setAction(command);
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent call=PLAY.equals(command) ? PendingIntent.getForegroundService(this,request,i,flags)
            : PendingIntent.getService(this,request,i,flags);
        return new Notification.Action.Builder(icon,label,call).build();
    }
    private Notification notification() {
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,"read").setSmallIcon(R.drawable.listening).setContentIntent(open)
            .setContentTitle(book.title).setContentText((position+1)+" / "+book.parts.size())
            .setOngoing(playing).setOnlyAlertOnce(true).setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(action(android.R.drawable.ic_media_previous,L.t("上一段"),PREV,1))
            .addAction(playing ? action(android.R.drawable.ic_media_pause,L.t("暫停"),PAUSE,2)
                : action(android.R.drawable.ic_media_play,L.t("播放"),PLAY,3))
            .addAction(action(android.R.drawable.ic_media_next,L.t("下一段"),NEXT,4))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())
                .setShowActionsInCompactView(0,1,2)).build();
    }
    @Override public void onTimeout(int id,int type){
        if(exporting)cancelExport();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    @Override public void onTaskRemoved(Intent intent) {
        if (!playing && !exporting) dismiss();
        super.onTaskRemoved(intent);
    }
    @Override public void onDestroy() {
        if (book!=null) remember();
        closed=true;
        exportCancelled=true;
        playing=false;
        stopPreview();
        reset();
        ui.removeCallbacksAndMessages(null);
        if (wake.isHeld()) wake.release();
        sound.abandonAudioFocusRequest(focus);
        unregisterReceiver(unplug);
        session.release();
        notices.cancel(ID);
        jobs.execute(voice::close);
        super.onDestroy();
    }
}

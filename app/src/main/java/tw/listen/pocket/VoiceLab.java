package tw.listen.pocket;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;

/** Personal voice settings. Reference audio exists only in memory. */
final class VoiceLab {
    private static final int MIC=7342;
    private static final String LINE="清晨的陽光穿過窗邊，我們慢慢讀完這一頁文字。";
    private static final String TRANSCRIPT="清晨的阳光穿过窗边，我们慢慢读完这一页文字。";
    private final MainActivity a;
    private final ReaderPanels p;
    private final VoiceRecorder audio=new VoiceRecorder();
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean opened, consent, recording, stopping, permissionPending, creating, encoded;
    private long began, session;
    private short[] samples;
    private String message="";
    private TextView countdown;

    VoiceLab(MainActivity a,ReaderPanels p) { this.a=a; this.p=p; }

    void open() {
        close();
        if(a.reader!=null && a.reader.playing)a.reader.toggle();
        opened=true;
        render();
    }

    void pause() {
        audio.close();
        main.removeCallbacks(tick);
        if(a.reader!=null)a.reader.stopPreview();
        if(recording) {
            recording=false; stopping=false;
            message=L.t("錄音已取消，請回到頁面後重新錄製。");
            if(opened)render();
        }
        // Permission dialogs may pause the activity. Keep the request until its result arrives.
    }

    void close() {
        session++;
        opened=false;
        pause();
        samples=null; consent=false; permissionPending=false; creating=false; encoded=false;
        message=""; countdown=null;
    }

    void permission(int request,int[] grants) {
        if(request!=MIC)return;
        boolean requested=permissionPending;
        permissionPending=false;
        if(!opened || !requested)return;
        if(grants!=null && grants.length>0 && grants[0]==PackageManager.PERMISSION_GRANTED) {
            begin();
        } else {
            message=L.t("需要麥克風權限才能錄音，請允許後再試。");
            render();
        }
    }

    private void request() {
        if(!consent) {
            message=L.t("請先確認本人授權，再開始錄音。");
            render();
            return;
        }
        if(creating || permissionPending)return;
        if(a.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
            permissionPending=true;
            a.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);
        } else begin();
    }

    private void begin() {
        if(!opened || !consent || creating)return;
        if(a.reader!=null && a.reader.playing)a.reader.toggle();
        if(a.reader!=null)a.reader.stopPreview();
        audio.close();
        samples=null;
        recording=true; stopping=false; encoded=false; message="";
        began=SystemClock.elapsedRealtime();
        final long token=session;
        audio.start((pcm,error)->{
            if(!opened || session!=token)return;
            main.removeCallbacks(tick);
            recording=false; stopping=false;
            samples=pcm;
            message=error.isEmpty()?L.t("錄音完成，可以先試聽。"):L.t(error);
            render();
        });
        render();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    private final Runnable tick=new Runnable() {
        @Override public void run() {
            if(!opened || !recording)return;
            long left=Math.max(0,12000-(SystemClock.elapsedRealtime()-began));
            if(countdown!=null)countdown.setText(L.t("剩餘 ")+((left+999)/1000)+L.t(" 秒"));
            if(left>0)main.postDelayed(this,200);
        }
    };

    private void stop() {
        if(!recording || stopping)return;
        stopping=true;
        audio.stop();
        render();
    }

    private void build() {
        if(samples==null || creating || a.reader==null)return;
        if(a.reader.hasClone()) {
            p.confirm(L.t("覆寫個人聲線"),L.t("現有的個人聲線將被新的錄音取代。"),L.t("覆寫"),this::create);
        } else create();
    }

    private void create() {
        if(!opened || samples==null || creating || a.reader==null)return;
        audio.close();
        a.reader.stopPreview();
        creating=true; message=L.t("正在建立個人聲線，請稍候。");
        final long token=session;
        render();
        a.reader.createClone(samples,TRANSCRIPT,error->{
            if(!opened || token!=session)return;
            creating=false;
            if(error==null || error.isEmpty()) {
                encoded=true;
                String warning=a.reader==null?"":a.reader.cloneWarning();
                message=warning.isEmpty()?L.t("個人聲線已建立。"):L.t("個人聲線已建立。")+warning;
            } else message=error;
            render();
        });
    }

    private void previewOriginal() {
        if(samples==null)return;
        if(a.reader!=null)a.reader.stopPreview();
        final long token=session;
        message=L.t("正在播放原音。");
        audio.play(samples,()->{
            if(opened && token==session && !recording) { message=L.t("原音播放結束。"); render(); }
        });
        render();
    }

    private void previewClone() {
        if(a.reader==null)return;
        audio.close();
        message=L.t("試聽會朗讀另一句話，方便和原聲比較。");
        a.reader.previewVoice("mine");
        render();
    }

    private void apply() {
        if(a.reader==null)return;
        if(a.reader.mineSelected())return;
        if(!a.reader.applyMine()){message=L.t("找不到個人聲線");render();return;}
        message="";
        render();
        p.confirm(L.t("已套用"),L.t("已套用至中文朗讀。"),L.t("確定"),null);
    }

    private void delete() {
        if(a.reader==null || a.reader.busy)return;
        p.confirm(L.t("刪除個人聲線"),L.t("刪除後需要重新錄音才能建立。"),L.t("刪除"),()->{
            if(a.reader==null || a.reader.busy)return;
            audio.close();
            a.reader.stopPreview();
            samples=null;encoded=false;
            creating=true;
            a.reader.deleteClone();
            message=L.t("正在刪除個人聲線。");
            render();
            waitForDelete(session);
        });
    }

    private void waitForDelete(long token) {
        main.postDelayed(()->{
            if(!opened || token!=session)return;
            if(a.reader!=null && a.reader.busy) { waitForDelete(token); return; }
            creating=false;
            message=a.reader!=null && !a.reader.hasClone()?L.t("個人聲線已刪除。"):L.t("無法刪除個人聲線。");
            render();
        },250);
    }

    private void back() { close(); p.settings(); }

    private void render() {
        if(!opened)return;
        p.show("聲音克隆測試",this::back);
        countdown=null;
        p.section(L.t("本人聲音"));
        p.paragraph(L.t("請只使用自己的聲音。錄音只在裝置內處理，原音不會存成檔案。"));
        p.paragraph(L.t("禁止冒用他人身分、欺騙或製作有害內容。"));
        p.button(consent?L.t("✓ 已確認本人授權"):L.t("□ 同意用自己的聲音建立聲線"),false,()->{
            if(recording || creating)return;
            consent=!consent;
            if(!consent)samples=null;
            render();
        });
        p.section(L.t("朗讀短句"));
        p.paragraph(L.t("請以中文朗讀下列文字，約 5 至 8 秒。"));
        TextView prompt=p.paragraph(L.locale().toLanguageTag().equals("zh-Hans")?TRANSCRIPT:LINE);prompt.setTextSize(19);prompt.setTypeface(a.black);prompt.setTextColor(a.ink());
        if(recording) {
            countdown=p.paragraph(L.t("剩餘 12 秒"));
            p.button(stopping?L.t("正在完成錄音"):L.t("停止錄音"),true,this::stop);
        } else if(!creating) {
            p.button(samples==null?L.t("開始錄音"):L.t("重新錄音"),true,this::request);
            if(samples!=null) {
                p.paragraph(L.t("錄音長度 ")+String.format(java.util.Locale.TAIWAN,"%.1f",samples.length/24000.0)+L.t(" 秒"));
                p.button(L.t("試聽原聲"),false,this::previewOriginal);
                if(!encoded)p.button(L.t("建立個人聲線"),true,this::build);
            }
        }
        if(!message.isEmpty())p.paragraph(message);
        if(a.reader!=null && a.reader.hasClone() && !recording && !creating) {
            p.section(L.t("我的聲線"));
            p.button(L.t("試聽我的聲線"),false,this::previewClone);
            boolean applied=a.reader.mineSelected();
            p.button(applied?L.t("已套用至中文朗讀"):L.t("套用至中文朗讀"),true,applied?null:this::apply);
            p.button(L.t("刪除個人聲線"),false,this::delete);
        }
    }
}

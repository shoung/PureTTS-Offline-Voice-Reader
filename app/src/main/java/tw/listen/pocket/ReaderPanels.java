package tw.listen.pocket;

import android.app.Dialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.List;

final class ReaderPanels {
    private final MainActivity a;
    private Dialog dialog, question;
    private LinearLayout body,root;
    private TextView heading,sleepValue;
    private String screen="";
    private Runnable parent;
    private boolean ready,fromSettings;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final VoiceLab lab;
    private TextView exportStatus;
    private ProgressBar exportBar;
    private boolean showingProgress;
    boolean inSettings(){return dialog!=null && !screen.equals("目錄");}
    ReaderPanels(MainActivity activity){ a=activity; lab=new VoiceLab(a,this); }
    private ReadingService r(){return a.reader;}
    private int dp(int n){return a.dp(n);}
    private int faint(){return a.dark()?0x35c4b395:0x287a694f;}
    private int card(){return a.dark()?0x20e6c99c:0x107e592e;}
    private LinearLayout column(){
        LinearLayout l=new LinearLayout(a); l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=a.text(size,color,bold);t.setText(s);t.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        t.setLineSpacing(0,1.18f);return t;
    }
    void show(String name,Runnable back){
        if(dialog==null){
            dialog=new Dialog(a,android.R.style.Theme_Material_Light_NoActionBar){
                @Override public void onBackPressed(){up();}
            };
            dialog.setOnCancelListener(d->close());
            Window window=dialog.getWindow();
            window.setNavigationBarContrastEnforced(false);
            window.setNavigationBarColor(Color.TRANSPARENT);
            window.setStatusBarColor(Color.TRANSPARENT);
            if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|
                (a.dark()?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
            root=column();root.setBackgroundColor(a.dark()?0xff24251f:0xfffaf6ec);
            root.setOnApplyWindowInsetsListener((v,i)->{
                int x=Math.max(dp(18),(a.getResources().getDisplayMetrics().widthPixels-dp(560))/2);
                v.setPadding(x,i.getSystemWindowInsetTop(),x,i.getSystemWindowInsetBottom());return i;
            });
            LinearLayout bar=new LinearLayout(a);bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.addView(a.new Symbol("return",L.t("返回"),v->up()),dp(44),dp(48));
            heading=text("",20,a.ink(),true);heading.setTypeface(a.black);heading.setGravity(Gravity.CENTER);
            heading.setAccessibilityHeading(true);
            bar.addView(heading,new LinearLayout.LayoutParams(0,-1,1));
            bar.addView(new View(a),dp(44),dp(48));
            root.addView(bar,-1,dp(58));
            View rule=new View(a);rule.setBackgroundColor(faint());root.addView(rule,-1,Math.max(1,a.dp(.7f)));
            dialog.setContentView(root);
            dialog.show();window.setLayout(-1,-1);
        }
        int oldScroll=screen.equals(name) && root.getChildCount()>2 ? root.getChildAt(2).getScrollY():0;
        if(!screen.equals(name)){
            if(screen.equals("聲音克隆測試"))lab.close();
            if(r()!=null && (screen.equals("朗讀聲音") || screen.equals("設定")))r().stopPreview();
        }
        screen=name;parent=back;heading.setText(L.t(name));sleepValue=null;
        if(root.getChildCount()>2)root.removeViews(2,root.getChildCount()-2);
        ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);
        body=column();body.setPadding(dp(5),dp(10),dp(5),dp(30));
        scroll.addView(body,-1,-2);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(oldScroll>0)scroll.post(()->scroll.scrollTo(0,oldScroll));
    }
    private void up(){ if(parent==null)close();else parent.run(); }
    void close(){
        if(question!=null){question.dismiss();question=null;}
        if(dialog==null)return;
        if(screen.equals("聲音克隆測試")) lab.close();
        if(r()!=null)r().stopPreview();
        dialog.dismiss();dialog=null;screen="";parent=null;sleepValue=null;
        ui.removeCallbacks(tick);
    }
    void permission(int request,int[] grants){lab.permission(request,grants);}
    void pause(){if(screen.equals("聲音克隆測試"))lab.pause();}
    void section(String label){
        TextView t=text(label,14,a.accent(),true);t.setLetterSpacing(.1f);
        t.setPadding(dp(6),dp(15),0,dp(6)); t.setAccessibilityHeading(true);body.addView(t,-1,-2);
    }
    TextView paragraph(String line){
        TextView t=text(line,15,a.soft(),false);t.setLineSpacing(dp(3),1.15f);
        t.setPadding(dp(6),dp(10),dp(6),dp(10));body.addView(t,-1,-2);return t;
    }
    private void rule(){View line=new View(a);line.setBackgroundColor(faint());body.addView(line,-1,Math.max(1,a.dp(.55f)));}
    private TextView row(String label,String detail,String tail,Runnable onTap){
        LinearLayout line=new LinearLayout(a);line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(6),dp(10),dp(6),dp(10));line.setMinimumHeight(dp(53));
        LinearLayout col=column();
        TextView t=text(label,17,a.ink(),true);col.addView(t,-1,-2);
        if(detail!=null&&!detail.isEmpty()){
            TextView small=text(detail,13,a.soft(),false);small.setPadding(0,dp(5),0,0);col.addView(small,-1,-2);
        }
        line.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        TextView value=text(tail,15,a.accent(),true);value.setPadding(dp(8),0,0,0);line.addView(value,-2,-2);
        if(onTap!=null){
            line.setBackground(a.press(0,7));line.setOnClickListener(v->onTap.run());
            line.setFocusable(true);
        }
        body.addView(line,-1,-2);rule();return value;
    }
    void button(String caption,boolean primary,Runnable action){
        int fill=a.dark()?0xfff5e9d3:0xff39382f;
        TextView b=text(caption,17,primary?(a.dark()?0xff272921:0xfffff5df):a.accent(),true);
        b.setBackground(a.press(primary?fill:card(),7));b.setGravity(Gravity.CENTER);
        if(action!=null)b.setOnClickListener(v->action.run());
        else{
            b.setEnabled(false);b.setClickable(false);
            b.setBackground(a.press(0xff47463e,7));b.setTextColor(0xffbcb5a6);
        }
        b.setMinHeight(dp(52));b.setPadding(dp(8),dp(8),dp(8),dp(8));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);
        body.addView(b,lp);
    }
    void confirm(String title,String description,String ok,Runnable action){
        if(question!=null)question.dismiss();
        Dialog d=new Dialog(a,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        question=d;
        LinearLayout box=column();box.setPadding(dp(22),dp(22),dp(22),dp(10));
        box.setBackground(a.press(a.dark()?0xff2b2d28:0xfffbf6ec,12));
        TextView h=text(title,19,a.ink(),true);h.setTypeface(a.black);box.addView(h);
        TextView p=text(description,15,a.soft(),false);p.setPadding(0,dp(16),0,dp(15));p.setMaxLines(9);
        box.addView(p);
        LinearLayout actions=new LinearLayout(a);actions.setGravity(Gravity.END);
        for(String label:action==null?new String[]{ok}:new String[]{L.t("取消"),ok}){
            TextView t=text(label,16,label.equals(ok)?a.accent():a.soft(),true);
            t.setGravity(Gravity.CENTER);t.setBackground(a.press(0,6));
            t.setOnClickListener(v->{d.dismiss();if(action!=null && label.equals(ok))action.run();});
            t.setPadding(dp(10),0,dp(10),0);t.setMinimumWidth(dp(80));
            actions.addView(t,-2,dp(48));
        }
        box.addView(actions,-1,-2);d.setContentView(box);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0));d.show();
        d.getWindow().setLayout(Math.min(dp(390),a.getResources().getDisplayMetrics().widthPixels-dp(40)),-2);
    }
    void changed(){
        if(dialog==null || r()==null)return;
        if(screen.equals("匯出 MP3")){
            if(showingProgress!=r().exporting())export();
            else if(showingProgress && exportStatus!=null){
                exportStatus.setText(r().exportStatus());exportBar.setProgress(r().exportPercent());
            }
        }
        if(screen.equals("朗讀聲音")&&ready!=r().systemReady())ui.post(()->{if(screen.equals("朗讀聲音"))voices();});
        if(sleepValue!=null)updateTimer();
    }
    private final Runnable tick=this::updateTimer;
    private void updateTimer(){
        ui.removeCallbacks(tick);
        if(sleepValue==null||r()==null)return;
        long sec=(r().sleepRemainingMs()+999)/1000;
        sleepValue.setText(sec==0?L.t("關閉  ›"):String.format(Locale.ROOT,"%02d:%02d  ›",sec/60,sec%60));
        if(sec>0)ui.postDelayed(tick,1000);
    }
    private String language(String lang){
        return L.displayLanguage(lang);
    }
    void settings(){
        if(r()==null)return;
        if(r().exporting()){export();return;}
        show("設定",null);
        section(L.t("朗讀"));
        row(L.t("朗讀聲音"),L.t("內建聲線與 Android 系統語音"),language(r().language())+"  ›",this::voices);
        Runnable toggle=()->{ r().setAiZhCorrection(!r().aiZhCorrection()); settings(); };
        TextView tail=row(L.t("AI 中文破音字校正"),L.t("為 NeuTTS 中文聲線與個人聲線輔助選音。"),"",toggle);
        android.widget.Switch control=new android.widget.Switch(a);
        control.setChecked(r().aiZhCorrection());
        control.setContentDescription(L.t("AI 中文破音字校正"));
        control.setShowText(false);
        control.setPadding(dp(10),0,0,0);
        control.setMinHeight(dp(48));
        control.setThumbTintList(android.content.res.ColorStateList.valueOf(control.isChecked()?a.accent():a.soft()));
        control.setTrackTintList(android.content.res.ColorStateList.valueOf(control.isChecked()?(a.accent()&0xffffff)|0x66000000:faint()));
        control.setOnClickListener(v->toggle.run());
        ((LinearLayout)tail.getParent()).addView(control,-2,-2);
        tail.setVisibility(View.GONE);
        if(r().correctionAvailable() && r().book!=null){
            row(L.t("同段試聽"),VoiceNames.builtIn(r().voiceId()),r().previewing(r().voiceId())?L.t("停止"):L.t("試聽"),()->{
                r().previewVoice(r().voiceId(),()->{if(dialog!=null && screen.equals("設定"))settings();});
                settings();
            });
        }
        sleepValue=row(L.t("睡眠定時"),L.t("時間到自動暫停，保留閱讀進度"),"",this::timer);updateTimer();
        row(L.t("聲音克隆測試"),null,L.t("實驗  ›"),lab::open);
        row(L.t("匯出 MP3"),null,"›",this::export);
        section(L.t("偏好設定"));
        int choice=Math.max(0,java.util.Arrays.asList(L.tags).indexOf(L.choice(a)));
        row(L.t("介面語言"),null,L.t(L.names[choice])+"  ›",this::interfaceLanguage);
        row(L.t("隱私與開源授權"),null,"›",this::privacy);
        row(L.t("回報不當語音"),null,"›",this::report);
        section(L.t("關於"));
        String version="";
        try{version=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        row(L.t("極簡聽書"),L.t("© 2026 擎光遊戲 GetLight Games"),version,null);
    }
    private void timer(){
        show("睡眠定時",this::settings);
        paragraph(L.t("從選定時間開始倒數。到時會暫停朗讀，下次能從原處繼續。"));
        for(int minutes:new int[]{0,1,10,15,30,45,60,90}){
            row(minutes==0?L.t("關閉定時"):L.fmt("%d 分鐘",minutes),null,minutes==0&&r().sleepRemainingMs()==0?L.t("已關閉"):"",()->{
                r().sleepMinutes(minutes);settings();
            });
        }
    }
    private void interfaceLanguage(){
        show("介面語言",this::settings);
        for(int i=0;i<L.tags.length;i++){
            String code=L.tags[i];
            row(L.t(L.names[i]),null,L.choice(a).equals(code)?"✓":"",()->{
                if(L.choice(a).equals(code)){settings();return;}
                L.select(a,code);
                if(Build.VERSION.SDK_INT>=33){L.init(a);settings();}
            });
        }
    }
    void export(){
        if(r()==null)return;
        showingProgress=r().exporting();
        show("匯出 MP3",showingProgress?null:this::settings);
        if(r().book==null){paragraph(L.t("請先開啟書本。"));return;}
        section(L.t("整本書 · 離線合成"));
        TextView name=paragraph(r().book.title);name.setTypeface(a.black);name.setTextSize(20);name.setTextColor(a.ink());
        if(showingProgress){
            exportBar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
            exportBar.setMax(100);exportBar.setProgress(r().exportPercent());
            exportBar.setProgressTintList(android.content.res.ColorStateList.valueOf(a.accent()));
            body.addView(exportBar,-1,dp(30));
            exportStatus=paragraph(r().exportStatus());
            button(L.t("取消匯出"),false,()->{
                if(r()!=null&&r().exporting())r().cancelExport();
            });
            return;
        }
        if(r().voiceId().startsWith("system:")){
            paragraph(L.t("匯出僅支援內建或個人聲線，請先切換朗讀聲音。"));
            button(L.t("朗讀聲音"),true,()->{settings();voices();});return;
        }
        if(!r().exportStatus().isEmpty())paragraph(r().exportStatus());
        paragraph(language(r().language())+" · "+VoiceNames.builtIn(r().voiceId()));
        paragraph(L.t("從第一段開始匯出，朗讀會暫停。長書需要較多時間與空間，請只匯出有權使用的內容。"));
        button(L.t("選擇儲存位置"),true,a::chooseExport);
    }
    private void report(){
        show(L.t("回報不當語音"),this::settings);
        paragraph(L.t("選擇原因後，請在 GitHub 登入並確認提交。回報會公開，請勿附上私人資料。"));
        paragraph(L.t("只會預填類別和版本，不包含書籍內容或聲音。"));
        String[] reasons={"冒用身分","不當或有害內容","其他語音問題"};
        String[] labels={"Impersonation","Harmful content","Other voice issue"};
        for(int i=0;i<reasons.length;i++){
            final String category=labels[i];
            row(L.t(reasons[i]),null,"›",()->{
                android.net.Uri url=android.net.Uri.parse("https://github.com/shoung/PureTTS-Offline-Voice-Reader/issues/new")
                    .buildUpon().appendQueryParameter("title","[Voice report] "+category)
                    .appendQueryParameter("body","PureTTS 0.9 — "+category+"\n\n").build();
                Intent it=new Intent(Intent.ACTION_VIEW,url);
                Bundle extra=new Bundle();extra.putBinder("android.support.customtabs.extra.SESSION",null);
                it.putExtras(extra);it.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR",a.dark()?0xff24251f:0xfffaf6ec);
                try{a.startActivity(it);}catch(ActivityNotFoundException e){
                    TextView message=paragraph(url.toString());message.setTextIsSelectable(true);
                }
            });
        }
    }
    private void privacy(){
        show("隱私與開源授權",this::settings);
        section(L.t("本機資料"));
        paragraph(L.t("極簡聽書")+"  ·  GetLight Games");
        paragraph(L.t("書本、進度和個人聲線儲存在手機內。錄音只用來建立自己的聲線，離開測試頁後即捨棄原音。可在歷史紀錄或聲音克隆測試頁個別刪除。"));
        paragraph(L.t("內建 NeuTTS 在手機完成朗讀。選用 Android 系統語音時，文字會交由該引擎處理。使用連網聲線時，文字可能傳至其伺服器。"));
        paragraph(L.t("內建 Mili-TTS 使用本機破音字模型。"));
        paragraph(L.t("匯出的 MP3 會存放在你選擇的位置。若選擇雲端硬碟，檔案會由該服務處理。"));
        paragraph(L.t("回報由 GitHub 處理，提交後內容與帳號會公開。"));
        section(L.t("第三方授權"));
        row("PureTTS · MIT",null,"›",()->license("licenses/PureTTS-MIT.txt"));
        row("Jump3r · LGPL 2.1",null,"›",()->license("licenses/mp3/LGPL-2.1.txt"));
        row("Mili-TTS · Apache 2.0",null,"›",()->license("licenses/mili/LICENSE"));
        row("Mili-TTS · NOTICE",null,"›",()->license("licenses/mili/NOTICE.txt"));
        row("Mili-TTS · Third-party",null,"›",()->license("licenses/mili/THIRD_PARTY.txt"));
        row("NeuTTS Mini 1",null,"›",()->license("licenses/model/LICENSE"));
        row(L.t("語音引擎與聲線"),null,"›",()->license("licenses/THIRD_PARTY_NOTICES.md"));
        row("Noto Serif TC",null,"›",()->license("OFL.txt"));
        row(L.t("PDFBox 與 Bouncy Castle"),null,"›",()->license("licenses/pdf/NOTICE.txt"));
        row("Apache License 2.0",null,"›",()->license("licenses/model/Apache-2.0.txt"));
    }
    private void license(String path){
        show("開源授權",this::privacy);
        try(BufferedReader br=new BufferedReader(new InputStreamReader(a.getAssets().open(path),"UTF-8"))){
            String line;StringBuilder s=new StringBuilder();
            while((line=br.readLine())!=null)s.append(line).append('\n');
            TextView t=paragraph(s.toString());t.setTextSize(13);t.setTextIsSelectable(true);
        }catch(IOException e){paragraph(L.t("無法讀取授權檔案"));}
    }
    void voices(){
        if(r()==null)return;
        if(!screen.equals("朗讀聲音")&&!screen.equals("書本語言"))fromSettings=screen.equals("設定");
        show("朗讀聲音",fromSettings?this::settings:null);
        ready=r().systemReady();
        String lang=language(r().language());
        if(r().book!=null)row(L.t("書本語言"),r().languageOverride().isEmpty()?L.t("自動判斷"):L.t("手動指定"),lang+"  ›",this::languages);
        else paragraph(L.t("未開書時可先設定中文聲線。開書後就能選擇其他語言。"));
        List<ReadingService.VoiceOption> options=r().voices();
        boolean system=false,first=true;
        for(ReadingService.VoiceOption opt:options){
            boolean os=opt.id.startsWith("system:");
            if(os!=system||first){section(os?L.t("Android 系統語音"):L.t("內建與個人聲線"));first=false;system=os;}
            boolean selected=opt.id.equals(r().voiceId());
            TextView preview=row(opt.label,opt.detail+(selected?L.t("  ·  使用中"):""),r().previewing(opt.id)?L.t("停止"):L.t("試聽"),()->allow(opt,()->{
                r().stopPreview();r().selectVoice(opt.id);close();
            }));
            preview.setContentDescription((r().previewing(opt.id)?L.t("停止")+" ":L.t("試聽 "))+opt.label);
            preview.setPadding(dp(14),0,dp(14),0);
            preview.setGravity(Gravity.CENTER);preview.setMinimumHeight(dp(42));
            preview.setBackground(a.press(card(),7));
            preview.setOnClickListener(v->allow(opt,()->{
                r().previewVoice(opt.id,()->{
                    if(dialog!=null && screen.equals("朗讀聲音")) voices();
                });
                voices();
            }));
        }
        if(!system){
            section(L.t("Android 系統語音"));
            paragraph(ready?L.fmt("尚無%s聲線，可到系統設定安裝。",lang):L.t("正在讀取手機上的語音…"));
        }
        row(L.t("系統語音設定"),null,"›",()->{
            try{a.startActivity(new Intent("com.android.settings.TTS_SETTINGS"));refreshOnReturn=true;}
            catch(RuntimeException e){Toast.makeText(a,L.t("請到手機設定搜尋「文字轉語音」"),Toast.LENGTH_LONG).show();}
        });
        paragraph(L.t("點聲線名稱即可選用。中文試聽使用目前段落，試聽會先暫停朗讀。"));
    }
    private boolean refreshOnReturn;
    void resume(){
        if(refreshOnReturn&&r()!=null){
            refreshOnReturn=false;r().refreshSystemVoices();
            if(screen.equals("朗讀聲音"))voices();
        }
    }
    private void allow(ReadingService.VoiceOption opt,Runnable action){
        if(opt.online)confirm(L.t("使用連網語音"),L.t("系統語音引擎可能將朗讀文字傳到伺服器，並使用行動數據。"),L.t("繼續"),action);
        else action.run();
    }
    private void languages(){
        show("書本語言",this::voices);
        String sel=r().languageOverride();
        row(L.t("自動判斷"),L.t("依書籍資訊與內文判斷"),sel.isEmpty()?L.t("使用中"):"",()->{r().setLanguage("");voices();});
        LinkedHashSet<String> all=new LinkedHashSet<>();
        java.util.Collections.addAll(all,"zh","en","ja","ko","vi");
        all.addAll(r().languages());all.add(r().language());
        for(String code:all) {
            boolean local=code.equals("zh")||code.equals("en")||code.equals("ko");
            row(language(code),local?L.t("內建離線聲線"):L.t("Android 系統語音"),code.equals(sel)?L.t("使用中"):"",()->{
                r().setLanguage(code);voices();
            });
        }
    }
    void chapters(){
        if(r()==null||r().book==null||r().busy)return;
        Book b=r().book;
        show("目錄",null);
        LinearLayout info=new LinearLayout(a);info.setGravity(Gravity.CENTER_VERTICAL);
        info.setPadding(dp(5),dp(16),dp(5),dp(16));
        File f=Book.cover(a,b.id);
        if(f.isFile()){
            ImageView iv=new ImageView(a);iv.setImageBitmap(BitmapFactory.decodeFile(f.getPath()));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(62),dp(88));lp.rightMargin=dp(16);
            info.addView(iv,lp);
        }
        LinearLayout details=column();
        TextView title=text(b.title,19,a.ink(),true);title.setTypeface(a.black);title.setMaxLines(3);
        details.addView(title);
        if(!b.author.isEmpty())details.addView(text(b.author,15,a.soft(),false));
        details.addView(text(L.fmt("共 %d 段",b.parts.size()),14,a.soft(),false));
        info.addView(details,new LinearLayout.LayoutParams(0,-2,1));
        root.removeViewAt(2);root.addView(info,-1,-2);
        ListView list=new ListView(a);list.setDivider(new ColorDrawable(faint()));list.setDividerHeight(Math.max(1,a.dp(.6f)));
        boolean indexed=b.chapterStarts.length>0;
        int step=Math.max(1,(b.parts.size()+49)/50);
        int count=indexed?b.chapterStarts.length:(b.parts.size()+step-1)/step;
        int active=0;
        while(active+1<count&&(indexed?b.chapterStarts[active+1]:(active+1)*step)<=r().position)active++;
        final int current=active;
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return count;}
            public String getItem(int i){
                String title=indexed?b.chapterTitles[i]:b.parts.get(i*step);
                if(indexed && title.matches("第 [0-9]+ 頁"))return L.fmt("第 %d 頁",Integer.parseInt(title.split(" ")[1]));
                return title;
            }
            public long getItemId(int i){return indexed?b.chapterStarts[i]:i*step;}
            public View getView(int i,View old,ViewGroup parent){
                TextView t=text((i==current?"●  ":"")+getItem(i),16,i==current?a.accent():a.ink(),i==current);
                t.setMaxLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setPadding(dp(6),dp(15),dp(6),dp(15));t.setMinimumHeight(dp(58));return t;
            }
        });
        list.setOnItemClickListener((p,v,i,id)->{close();if(r()!=null&&r().book==b)a.jump((int)id);});
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));list.setSelection(Math.max(0,current-2));
    }
}

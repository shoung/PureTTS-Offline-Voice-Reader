package tw.listen.pocket;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int PICK=19, INK=0xff39382f, SOFT=0xff706454, RED=0xff96452f,
            CREAM=0xfffff5df;
    private static final float[] RATES={1f,1.25f,1.5f,1.75f,2f};
    private static final String[] LABELS={"1×","1.25×","1.5×","1.75×","2×"};
    ReadingService reader;
    private ReaderPanels panels;
    private boolean bound,dragging,cover,reading,inverse,opening,following;
    private IncomingBook awaiting;
    private FrameLayout page;
    private ImageView paper;
    private View logo;
    private boolean reopenSettings,exportPending;
    Typeface serif,medium,black;
    private TextView title,open,format,again,recents,speed,progress,state;
    private PageText pages;
    private Symbol previous,play,next,back,history,contrast,settings,chapters;
    private TextView voice;
    private View topRule,lowRule;
    private SeekBar seek;
    private int w,h,top,bottom;
    private Dialog popup;
    private boolean visible;
    private final Runnable countdown=new Runnable(){
        public void run(){
            if(!visible || !reading || reader==null)return;
            updateState();
            if(reader.sleepRemainingMs()>0)page.postDelayed(this,1000);
        }
    };

    private final ServiceConnection connection=new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName cn,IBinder binder) {
            reader=((ReadingService.Local)binder).get();
            reader.listener=MainActivity.this::refresh;
            refresh();
        }
        @Override public void onServiceDisconnected(ComponentName cn) {
            reader=null; refresh();
        }
    };
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        L.init(this);
        reopenSettings=saved!=null && saved.getBoolean("settings");
        exportPending=saved!=null && saved.getBoolean("exportPending");
        Window window=getWindow();
        window.setNavigationBarContrastEnforced(false);
        if (Build.VERSION.SDK_INT>=30) window.setDecorFitsSystemWindows(false);
        Typeface source=Typeface.createFromAsset(getAssets(),"NotoSerifTC.ttf");
        serif=Typeface.create(source,450,false);
        medium=Typeface.create(source,600,false);
        black=new Typeface.Builder(getAssets(),"NotoSerifTC.ttf")
                .setFontVariationSettings("'wght' 900").setWeight(900).build();
        if (black==null) black=Typeface.create(source,900,false);
        inverse=getPreferences(MODE_PRIVATE).getBoolean("inverse",false);
        cover=saved!=null && saved.getBoolean("cover",false);
        if (saved!=null && saved.getBoolean("waiting")) {
            Uri pending=saved.getParcelable("pending");
            if (pending!=null) awaiting=new IncomingBook(pending,null,saved.getString("mime"));
            else if (getLastNonConfigurationInstance() instanceof IncomingBook)
                awaiting=(IncomingBook)getLastNonConfigurationInstance();
            else acceptBook(getIntent());
        } else if (saved==null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)==0) {
            acceptBook(getIntent());
        }
        page=new FrameLayout(this);
        panels=new ReaderPanels(this);
        paper=new ImageView(this);
        paper.setScaleType(ImageView.ScaleType.FIT_XY);
        paper.setImageResource(R.drawable.paper);
        page.addView(paper,new FrameLayout.LayoutParams(-1,-1));
        View binding=new View(this);
        binding.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0x38543828,0x18543828,0x04543828,0x00543828}));
        page.addView(binding,new FrameLayout.LayoutParams(dp(13),-1));
        if(L.traditional()){
            ImageView mark=new ImageView(this);
            mark.setImageResource(R.drawable.wordmark);
            mark.setScaleType(ImageView.ScaleType.FIT_CENTER);logo=mark;
        }else{
            LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.VERTICAL);
            brand.setGravity(Gravity.CENTER);
            TextView head=text(44,INK,true);
            head.setTypeface(black);head.setSingleLine();head.setText("zh".equals(L.locale().getLanguage())?"极简听书":"PureTTS");
            head.setAutoSizeTextTypeUniformWithConfiguration(24,48,1,TypedValue.COMPLEX_UNIT_SP);
            brand.addView(head,new LinearLayout.LayoutParams(-1,0,3));
            TextView sub=text(14,RED,true);sub.setLetterSpacing(.08f);
            sub.setText(L.t("離線聽書"));sub.setSingleLine();
            sub.setAutoSizeTextTypeUniformWithConfiguration(11,15,1,TypedValue.COMPLEX_UNIT_SP);
            brand.addView(sub,new LinearLayout.LayoutParams(-1,0,1));logo=brand;
        }
        logo.setContentDescription(L.t("極簡聽書"));
        logo.setAccessibilityHeading(true);
        page.addView(logo);
        again=label(17,INK,true);
        again.setTypeface(black);
        again.setSingleLine();
        again.setEllipsize(TextUtils.TruncateAt.END);
        again.setOnClickListener(v->{ cover=false; following=true; refresh(); });
        open=label(18,CREAM,true);
        open.setOnClickListener(v->choose());
        open.setText(L.t("開啟書本"));
        open.setSingleLine();
        open.setAutoSizeTextTypeUniformWithConfiguration(11,18,1,TypedValue.COMPLEX_UNIT_SP);
        format=label(14,SOFT,false);
        format.setLetterSpacing(.08f);
        recents=label(16,RED,true);
        recents.setText(L.t("歷史紀錄"));
        recents.setSingleLine();
        recents.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,TypedValue.COMPLEX_UNIT_SP);
        recents.setOnClickListener(v->historyDialog());
        title=label(18,INK,true);
        title.setTypeface(black);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setSingleLine();
        title.setLetterSpacing(.04f);
        title.setAccessibilityHeading(true);
        back=new Symbol("back",L.t("回封面"),v->toCover());
        history=new Symbol("history",L.t("歷史紀錄"),v->historyDialog());
        settings=new Symbol("settings",L.t("設定"),v->panels.settings());
        chapters=new Symbol("chapters",L.t("目錄"),v->panels.chapters());
        title.setOnClickListener(v->panels.chapters());
        topRule=new View(this); page.addView(topRule);
        lowRule=new View(this); page.addView(lowRule);
        pages=new PageText(this,serif,new PageText.Actions(){
            public void seek(int at) { jump(at); }
            public void browsing(boolean manual) { updateState(); }
        });
        page.addView(pages);
        progress=label(13,SOFT,false);
        progress.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        state=label(14,SOFT,true);
        state.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        state.setOnClickListener(v->{pages.resumeFollowing(); updateState();});
        voice=label(14,RED,true);
        voice.setContentDescription(L.t("朗讀聲音"));
        voice.setOnClickListener(v->panels.voices());
        voice.setBackground(press(Color.TRANSPARENT,20));
        for(TextView item:new TextView[]{state,progress,voice}) {
            item.setSingleLine();
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setAutoSizeTextTypeUniformWithConfiguration(10,item==progress?13:14,1,TypedValue.COMPLEX_UNIT_SP);
        }
        speed=label(17,RED,true);
        speed.setOnClickListener(v->speedDialog());
        seek=new SeekBar(this);
        seek.setContentDescription(L.t("閱讀進度"));
        seek.setPadding(dp(9),0,dp(9),0);
        seek.setSplitTrack(false);
        page.addView(seek);
        contrast=new Symbol("contrast",L.t("切換頁面反白"),v->{
            inverse=!inverse;
            getPreferences(MODE_PRIVATE).edit().putBoolean("inverse",inverse).apply();
            theme(); refresh();
        });
        previous=new Symbol("prev",L.t("上一段"),v->{if (reader!=null) jump(reader.position-1);});
        play=new Symbol("play",L.t("播放"),v->{
            if (reader!=null && !reader.busy) {
                if (!reader.playing) pages.resumeFollowing();
                reader.toggle();
            }
        });
        next=new Symbol("next",L.t("下一段"),v->{if (reader!=null) jump(reader.position+1);});
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) { dragging=true; }
            public void onProgressChanged(SeekBar bar,int pos,boolean user) {
                if (!user || reader==null || reader.book==null) return;
                if (dragging) {
                    pages.show(reader.book,pos,true);
                    progress.setText(pageNo(pos,reader.book.parts.size()));
                    state.setText(L.t("選擇段落"));
                } else jump(pos);
            }
            public void onStopTrackingTouch(SeekBar bar) {
                dragging=false; jump(bar.getProgress());
            }
        });
        page.setOnApplyWindowInsetsListener((v,i)->{
            top=i.getSystemWindowInsetTop(); bottom=i.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT>=30) {
                Insets safe=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                top=safe.top; bottom=safe.bottom;
            }
            layoutPage(); return i;
        });
        page.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if (r-l!=or-ol || b-t!=ob-ot) layoutPage();
        });
        setContentView(page);
        theme(); refresh();
        bound=bindService(new Intent(this,ReadingService.class),connection,BIND_AUTO_CREATE);
    }
    boolean dark(){return reading && inverse;}
    int ink(){return dark()?0xfff2e7d3:INK;}
    int soft(){return dark()?0xffc3b9a8:SOFT;}
    int accent(){return dark()?0xffefa580:RED;}
    private void theme() {
        boolean night=dark();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            |View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            |(night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        page.setBackgroundColor(night?0xff232420:0xfffaf6ec);
        paper.setImageAlpha(reading?(night?4:19):255);
        int rule=night?0x447f796e:0x3c796957;
        topRule.setBackgroundColor(rule); lowRule.setBackgroundColor(rule);
        title.setTextColor(ink());
        speed.setTextColor(accent());
        voice.setTextColor(accent());
        speed.setBackground(press(Color.TRANSPARENT,24));
        progress.setTextColor(soft());
        state.setTextColor(soft());
        seek.setProgressTintList(ColorStateList.valueOf(accent()));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(night?0x55d9c7b1:0x47574b3b));
        seek.setThumbTintList(ColorStateList.valueOf(accent()));
        pages.night(night);
        contrast.setContentDescription(night?L.t("切換淺色書頁"):L.t("切換反白書頁"));
        for (Symbol v:new Symbol[]{contrast,back,history,play,previous,next,settings,chapters}) v.invalidate();
    }
    int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    TextView text(float size,int color,boolean strong) {
        TextView v=new TextView(this);
        v.setTextSize(size); v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        v.setTypeface(strong?medium:serif);
        v.setIncludeFontPadding(false);
        return v;
    }
    private TextView label(float size,int color,boolean strong) {
        TextView v=text(size,color,strong); page.addView(v); return v;
    }
    private void place(View view,int x,int y,int width,int height) {
        FrameLayout.LayoutParams a=new FrameLayout.LayoutParams(Math.max(1,width),Math.max(1,height));
        a.leftMargin=x; a.topMargin=y;
        view.setLayoutParams(a);
    }
    private void centered(View view,int centerY,int width,int height) {
        place(view,(w-width)/2,centerY-height/2,width,height);
    }
    RippleDrawable press(int color,float corner) {
        GradientDrawable base=new GradientDrawable();
        base.setColor(color); base.setCornerRadius(dp(corner));
        GradientDrawable mask=new GradientDrawable();
        mask.setColor(Color.WHITE); mask.setCornerRadius(dp(corner));
        return new RippleDrawable(ColorStateList.valueOf(0x357d6752),base,mask);
    }
    private void layoutPage() {
        w=page.getWidth(); h=page.getHeight();
        if (w<=0 || h<=0) return;
        int margin=dp(20), end=h-bottom, available=end-top;
        boolean small=available<dp(640);
        for (View v:new View[]{title,back,history,topRule,pages,lowRule,speed,contrast,
                seek,progress,state,previous,play,next,voice,chapters}) v.setVisibility(reading?View.VISIBLE:View.GONE);
        place(settings,w-dp(52),top,dp(48),dp(small?48:55));
        for (View v:new View[]{logo,open,format,again,recents}) v.setVisibility(reading?View.GONE:View.VISIBLE);
        if (!reading) {
            int logoW=Math.min(Math.round(w*.765f),Math.min(dp(370),Math.round(available*.49f)));
            centered(logo,top+Math.round(available*.158f),logoW,logoW/3+dp(2));
            boolean hasBook=reader!=null && reader.book!=null;
            int y=top+Math.round(available*(hasBook?.656f:.707f));
            int width=Math.min(w-dp(64),dp(240));
            centered(open,y,width,dp(54));
            open.setBackground(press(INK,5)); open.setLetterSpacing(.11f);
            format.setVisibility(hasBook?View.GONE:View.VISIBLE);
            recents.setVisibility(hasBook || (reader!=null && !reader.history().isEmpty())?View.VISIBLE:View.GONE);
            again.setVisibility(hasBook?View.VISIBLE:View.GONE);
            if (hasBook) {
                centered(again,y,width,dp(54));
                again.setBackground(press(INK,5)); again.setTextColor(CREAM);
                again.setPadding(dp(12),0,dp(12),0);
                int actions=Math.min(end-dp(28),y+dp(70));
                place(open,w/2-width/2,actions-dp(25),width/2,dp(50));
                place(recents,w/2,actions-dp(25),width/2,dp(50));
                open.setBackground(press(Color.TRANSPARENT,7));
                open.setTextSize(16); open.setTextColor(RED); open.setLetterSpacing(.01f);
                recents.setBackground(press(Color.TRANSPARENT,7));
            } else {
                open.setTextSize(18); open.setTextColor(CREAM);
                centered(format,y+dp(50),w-dp(50),dp(29));
                centered(recents,Math.min(end-dp(23),y+dp(96)),dp(150),dp(46));
            }
            return;
        }
        int headH=dp(small?48:55), headEnd=top+headH;
        place(back,dp(2),top,dp(46),headH);
        place(chapters,dp(48),top,dp(46),headH);
        place(history,w-dp(98),top,dp(46),headH);
        centered(title,top+headH/2,w-dp(198),headH);
        centered(topRule,headEnd,w-margin*2,dp(.65f));
        int playSize=dp(small?51:60);
        int center=end-playSize/2-dp(small?7:15);
        int rail=center-playSize/2-dp(small?16:21);
        int caption=rail-dp(25), line=caption-dp(23);
        centered(lowRule,line,w-margin*2,dp(.65f));
        place(pages,0,headEnd+dp(1),w,line-headEnd-dp(2));
        int mid=Math.min(dp(118),w/3),side=(w-mid)/2-margin-dp(3);
        place(state,margin,caption-dp(18),side,dp(36));
        place(progress,w-margin-side,caption-dp(18),side,dp(36));
        centered(voice,caption,mid,dp(39));
        centered(seek,rail,w-margin*2+dp(18),dp(36));
        int unit=Math.min(dp(82),(w-dp(65))/4);
        centered(play,center,playSize,playSize);
        place(previous,w/2-unit-dp(24),center-dp(24),dp(48),dp(48));
        place(next,w/2+unit-dp(24),center-dp(24),dp(48),dp(48));
        place(contrast,w/2-2*unit-dp(24),center-dp(24),dp(48),dp(48));
        place(speed,w/2+2*unit-dp(30),center-dp(24),dp(60),dp(48));
        speed.setAutoSizeTextTypeUniformWithConfiguration(12,17,1,TypedValue.COMPLEX_UNIT_SP);
    }
    private String pageNo(int pos,int count) { return (pos+1)+"  /  "+count; }
    private String rateLabel(float rate) {
        for (int i=0;i<RATES.length;i++) if (rate==RATES[i]) return LABELS[i];
        return LABELS[0];
    }
    void jump(int at) {
        if (reader==null || reader.busy || reader.book==null) return;
        following=true; reader.jump(at);
    }
    private void toCover() { cover=true; refresh(); }
    @Override public void onBackPressed() {
        if (reading) toCover();
        else super.onBackPressed();
    }
    private void updateState() {
        if (!reading || reader==null || reader.book==null || dragging) return;
        boolean manual=pages.browsing();
        state.setEnabled(manual);
        state.setTextColor(manual?accent():soft());
        state.setText(reader.exporting()?"MP3  "+reader.exportPercent()+"%":reader.busy?L.t("開書中…"):manual?L.t("回到朗讀"):reader.finished?L.t("全書完"):
            reader.sleepRemainingMs()>0?L.t("定時  ")+clock((int)reader.sleepRemainingMs()+999):
            reader.preparing()?L.t("準備朗讀…"):reader.playing?L.t("朗讀中"):
            reader.elapsedMs()>0?L.t("已暫停  ·  ")+clock(reader.elapsedMs()):reader.position==0?L.t("待播放"):L.t("已暫停"));
    }
    private static String clock(int ms) {
        return String.format(Locale.ROOT,"%02d:%02d",ms/60000,(ms/1000)%60);
    }
    private void refresh() {
        if (reader!=null && !reader.busy && awaiting!=null) {
            IncomingBook source=awaiting; awaiting=null;
            opening=true; reader.load(source); return;
        }
        boolean loaded=reader!=null && reader.book!=null;
        boolean wait=reader==null || reader.busy;
        if (opening && !wait) {
            opening=false;
            if (loaded) { cover=false; following=true; }
        }
        boolean changed=reading!=(loaded && !cover);
        reading=loaded && !cover;
        page.removeCallbacks(countdown);
        if(visible && reading && reader.sleepRemainingMs()>0)page.postDelayed(countdown,1000);
        if (changed) theme();
        if (changed || !reading) layoutPage();
        enable(open,!wait); enable(recents,!wait); enable(again,!wait);
        enable(settings,!wait || (reader!=null && reader.exporting()));
        if(reopenSettings && reader!=null && (!wait || reader.exporting())){
            reopenSettings=false;panels.settings();
        }
        if(panels!=null) panels.changed();
        if (!reading) {
            format.setText(wait?L.t("讀取中…"):"TXT   ·   MD   ·   EPUB   ·   PDF");
            if (loaded) again.setText(L.t("繼續閱讀  ·  ")+reader.book.title);
            return;
        }
        title.setText(reader.book.title);
        enable(chapters,!wait); enable(voice,!wait);
        String name=reader.voiceId();
        voice.setText(VoiceNames.builtIn(name)+"  ﹀");
        int n=reader.book.parts.size();
        enable(play,!wait);
        play.setContentDescription(reader.playing?L.t("暫停"):(reader.finished?L.t("重新播放"):L.t("播放")));
        play.invalidate();
        enable(previous,!wait && reader.position>0);
        enable(next,!wait && reader.position+1<n);
        enable(history,!wait); enable(speed,!wait);
        speed.setText(rateLabel(reader.speed()));
        speed.setContentDescription(L.t("播放速度 ")+speed.getText());
        seek.setEnabled(!wait && n>1);
        if (!dragging) {
            seek.setMax(Math.max(1,n-1));
            seek.setProgress(reader.position);
            progress.setText(pageNo(reader.position,n));
            pages.show(reader.book,reader.position,following || changed);
            following=false;
            updateState();
        }
    }
    private void enable(View v,boolean on) { v.setEnabled(on); v.setAlpha(on?1f:.32f); }

    private LinearLayout sheet(String caption) {
        if (popup!=null) popup.dismiss();
        popup=new Dialog(this,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        popup.requestWindowFeature(Window.FEATURE_NO_TITLE);
        popup.setCanceledOnTouchOutside(true);
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(8),dp(20),dp(12));
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(dark()?0xff2b2d28:0xfffbf6ec);
        bg.setCornerRadius(dp(14));
        box.setBackground(bg);
        FrameLayout heading=new FrameLayout(this);
        TextView title=text(19,ink(),true);
        title.setTypeface(black);
        title.setText(caption); title.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        title.setAccessibilityHeading(true);
        heading.addView(title,new FrameLayout.LayoutParams(-1,-1));
        Symbol close=new Symbol("close",L.t("關閉"),v->popup.dismiss());
        heading.addView(close,new FrameLayout.LayoutParams(dp(45),-1,Gravity.END));
        box.addView(heading,new LinearLayout.LayoutParams(-1,dp(54)));
        View rule=new View(this);
        rule.setBackgroundColor(dark()?0x445c6255:0x3072695b);
        box.addView(rule,new LinearLayout.LayoutParams(-1,dp(.6f)));
        popup.setContentView(box);
        return box;
    }
    private void displaySheet() {
        Window window=popup.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.32f);
        popup.show();
        window.setLayout(Math.min(w-dp(32),dp(440)),ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    private void speedDialog() {
        if (reader==null) return;
        LinearLayout box=sheet(L.t("播放速度"));
        for (int i=0;i<RATES.length;i++) {
            final float rate=RATES[i];
            boolean current=reader.speed()==rate;
            TextView item=text(18,current?accent():ink(),current);
            item.setText(LABELS[i]);
            item.setSelected(current);
            item.setBackground(press(current?(dark()?0x42efa580:0x17a35232):Color.TRANSPARENT,6));
            item.setOnClickListener(v->{ popup.dismiss(); if(reader!=null) reader.setSpeed(rate); });
            box.addView(item,new LinearLayout.LayoutParams(-1,dp(50)));
        }
        displaySheet();
    }
    private void historyDialog() {
        if (reader==null) return;
        List<ReadingService.Entry> items=reader.history();
        LinearLayout box=sheet(L.t("歷史紀錄"));
        ListView list=new ListView(this);
        list.setDivider(new ColorDrawable(dark()?0x28e5d2ae:0x20795d3c));
        list.setDividerHeight(dp(.6f));
        long currentId=reader.book!=null ? reader.book.id : -1;
        SimpleDateFormat when=new SimpleDateFormat("MM/dd HH:mm",Locale.TAIWAN);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){ return items.size(); }
            public ReadingService.Entry getItem(int i){ return items.get(i); }
            public long getItemId(int i){ return getItem(i).id; }
            public View getView(int i,View old,ViewGroup parent) {
                ReadingService.Entry item=getItem(i);
                boolean current=item.id==currentId;
                LinearLayout row,line;
                if (old instanceof LinearLayout) {
                    row=(LinearLayout)old; line=(LinearLayout)row.getChildAt(1);
                }
                else {
                    row=new LinearLayout(MainActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setLayoutParams(new AbsListView.LayoutParams(-1,dp(84)));
                    ImageView thumb=new ImageView(MainActivity.this);
                    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    LinearLayout.LayoutParams thumbSize=new LinearLayout.LayoutParams(dp(36),dp(52));
                    thumbSize.rightMargin=dp(10);
                    row.addView(thumb,thumbSize);
                    line=new LinearLayout(MainActivity.this);
                    line.setOrientation(LinearLayout.VERTICAL);
                    row.addView(line,new LinearLayout.LayoutParams(0,-1,1));
                    Symbol remove=new Symbol("remove",L.t("移除紀錄"),null);
                    row.addView(remove,new LinearLayout.LayoutParams(dp(44),dp(48)));
                    line.setGravity(Gravity.CENTER_VERTICAL);
                    for (int k=0;k<2;k++) {
                        TextView cell=text(k==0?18:13,soft(),k==0);
                        cell.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                        cell.setSingleLine();
                        cell.setEllipsize(TextUtils.TruncateAt.END);
                        line.addView(cell,new LinearLayout.LayoutParams(-1,dp(k==0?32:25)));
                    }
                }
                ImageView thumb=(ImageView)row.getChildAt(0);
                if(!Long.valueOf(item.id).equals(row.getTag())){
                    java.io.File f=Book.cover(MainActivity.this,item.id);
                    Bitmap cover=f.isFile()?BitmapFactory.decodeFile(f.getPath()):null;
                    thumb.setVisibility(cover==null?View.GONE:View.VISIBLE);
                    thumb.setImageBitmap(cover);
                    row.setTag(item.id);
                }
                row.getChildAt(2).setContentDescription(L.t("移除紀錄 ")+item.title);
                row.getChildAt(2).setOnClickListener(v->{
                    popup.dismiss();
                    panels.confirm(L.t("移除閱讀紀錄"),L.fmt("移除《%s》的進度和副本？原始檔案會保留。",item.title),L.t("移除"),()->{
                        if(reader!=null) reader.deleteHistory(item.id);
                        if(reader!=null && !reader.history().isEmpty()) historyDialog();
                    });
                });
                TextView heading=(TextView)line.getChildAt(0), detail=(TextView)line.getChildAt(1);
                heading.setTypeface(black);
                heading.setTextColor(current?accent():ink());
                heading.setText(item.title);
                int offset=current && reader!=null?reader.elapsedMs():item.offsetMs;
                String place=item.finished?L.t("全書完"):(item.position+1)+" / "+item.count+"  ·  "+clock(offset);
                detail.setText(place+"  ·  "+when.format(new Date(item.updatedAt)));
                detail.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,TypedValue.COMPLEX_UNIT_SP);
                row.setOnClickListener(v->openEntry(item.id));
                return row;
            }
        });
        list.setOnItemClickListener((parent,v,i,id)->openEntry(id));
        int rows=Math.min(Math.max(dp(90),h-top-bottom-dp(220)),items.size()*dp(85));
        box.addView(list,new LinearLayout.LayoutParams(-1,rows));
        TextView select=text(16,dark()?INK:CREAM,true);
        select.setText(L.t("開啟書本"));
        select.setBackground(press(dark()?CREAM:INK,6));
        select.setOnClickListener(v->{popup.dismiss();choose();});
        LinearLayout.LayoutParams button=new LinearLayout.LayoutParams(-1,dp(48));
        button.topMargin=dp(12); box.addView(select,button);
        displaySheet();
    }
    private void openEntry(long id) {
        popup.dismiss();
        if (reader==null || reader.busy) return;
        if (reader.book!=null && id==reader.book.id) {
            cover=false; following=true; refresh();
        } else { opening=true; reader.openHistory(id); }
    }
    private void acceptBook(Intent intent) {
        if (!Intent.ACTION_VIEW.equals(intent.getAction()) && !Intent.ACTION_SEND.equals(intent.getAction())) return;
        try {
            Uri uri=IncomingBook.from(intent);
            String text=uri==null?IncomingBook.text(intent):null;
            if (uri!=null || text!=null) {
                if (popup!=null) popup.dismiss();
                if (panels!=null) panels.close();
                awaiting=new IncomingBook(uri,text,intent.getType());
                return;
            }
        } catch (RuntimeException malformed) { /* An external app supplied unreadable data. */ }
        Toast.makeText(this,L.t("請分享 TXT、MD、EPUB、PDF 或純文字，或從「開啟書本」選檔"),Toast.LENGTH_LONG).show();
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        acceptBook(intent);
        refresh();
    }
    private void choose() {
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/*","application/markdown",
                    "application/octet-stream","application/x-markdown","application/epub+zip",
                    "application/epub","application/pdf","application/x-pdf"});
        try { startActivityForResult(pick,PICK); }
        catch (ActivityNotFoundException e) {
            Toast.makeText(this,L.t("請先啟用系統檔案選擇器"),Toast.LENGTH_LONG).show();
        }
    }
    void chooseExport(){
        if(reader==null||reader.busy||reader.book==null)return;
        String name=reader.book.title.replace('/','_').replace('\\','_')+".mp3";
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("audio/mpeg").putExtra(Intent.EXTRA_TITLE,name);
        exportPending=true;
        try{startActivityForResult(intent,78);}
        catch(ActivityNotFoundException e){exportPending=false;Toast.makeText(this,L.t("請先啟用系統檔案選擇器"),Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==78 && exportPending){
            exportPending=false;
            if(result==RESULT_OK && data!=null && data.getData()!=null && reader!=null && !reader.busy){
                reader.startExport(data.getData());panels.export();
            }
        }
        if (request==PICK && result==RESULT_OK && data!=null && data.getData()!=null) {
            awaiting=new IncomingBook(data.getData(),null,data.getType()); refresh();
        }
    }
    @Override public Object onRetainNonConfigurationInstance() {
        // A large text share must never be copied into the saved-state Binder parcel.
        return awaiting;
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("settings",panels!=null&&panels.inSettings());
        out.putBoolean("exportPending",exportPending);
        if (awaiting!=null) {
            out.putBoolean("waiting",true);
            out.putParcelable("pending",awaiting.uri);
            out.putString("mime",awaiting.mime);
        }
        out.putBoolean("cover",cover);
        super.onSaveInstanceState(out);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(request,permissions,grants);
        if(panels!=null) panels.permission(request,grants);
    }
    @Override protected void onResume(){
        super.onResume();
        visible=true;
        page.removeCallbacks(countdown);
        countdown.run();
        if(panels!=null)panels.resume();
    }
    @Override protected void onPause(){
        visible=false;
        page.removeCallbacks(countdown);
        if(panels!=null) panels.pause();
        super.onPause();
    }
    @Override protected void onDestroy() {
        if(panels!=null) panels.close();
        if (popup!=null) popup.dismiss();
        if (reader!=null) reader.listener=null;
        if (bound) unbindService(connection);
        super.onDestroy();
    }
    final class Symbol extends View {
        private final String kind;
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        Symbol(String kind,String label,OnClickListener click) {
            super(MainActivity.this);
            this.kind=kind;
            setContentDescription(label);
            setOnClickListener(click);
            setFocusable(true);
            setBackground(press(Color.TRANSPARENT,42));
            if (!"close".equals(kind) && !"remove".equals(kind) && !"return".equals(kind)) page.addView(this);
        }
        @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float half=Math.min(getHeight(),getWidth())/2f;
            canvas.translate(getWidth()/2f,getHeight()/2f);
            canvas.scale(half/24f,half/24f);
            ink.setColor(ink());
            ink.setStrokeWidth(1.65f);
            ink.setStyle(Paint.Style.STROKE);
            ink.setStrokeCap(Paint.Cap.ROUND);
            ink.setStrokeJoin(Paint.Join.ROUND);
            Path p=new Path();
            if (kind.equals("back") || kind.equals("return")) {
                p.moveTo(3.5f,-8); p.lineTo(-4.5f,0); p.lineTo(3.5f,8);
                canvas.drawPath(p,ink);
            } else if (kind.equals("close")) {
                canvas.drawLine(-6,-6,6,6,ink); canvas.drawLine(6,-6,-6,6,ink);
            } else if (kind.equals("settings")) {
                for(int i=0;i<8;i++) {
                    double a=i*Math.PI/4;
                    for(int j=0;j<4;j++){
                        double angle=a+(j<2?j*.25-.125:.20+(j-2)*.3854);
                        float radius=j<2?10.3f:8.1f;
                        float x=(float)Math.cos(angle)*radius,y=(float)Math.sin(angle)*radius;
                        if(i+j==0)p.moveTo(x,y); else p.lineTo(x,y);
                    }
                }
                p.close(); canvas.drawPath(p,ink); canvas.drawCircle(0,0,3.35f,ink);
            } else if (kind.equals("remove")) {
                ink.setColor(soft());
                canvas.drawLine(-8,-6,8,-6,ink); canvas.drawLine(-3,-9,3,-9,ink);
                p.moveTo(-6,-3);p.lineTo(-5,8);p.lineTo(5,8);p.lineTo(6,-3);canvas.drawPath(p,ink);
                canvas.drawLine(-2,-2,-2,4,ink);canvas.drawLine(2,-2,2,4,ink);
            } else if (kind.equals("chapters")) {
                for(int i=-6;i<=6;i+=6){
                    canvas.drawLine(-9,i,-8,i,ink);canvas.drawLine(-4,i,9,i,ink);
                }
            } else if (kind.equals("history")) {
                canvas.drawArc(-9,-9,10,10,150,-314,false,ink);
                p.moveTo(-10,-8); p.lineTo(-10,-2); p.lineTo(-4,-2); canvas.drawPath(p,ink);
                canvas.drawLine(1,-5,1,1,ink); canvas.drawLine(1,1,5,4,ink);
            } else if (kind.equals("contrast")) {
                canvas.drawCircle(0,0,9.2f,ink);
                ink.setStyle(Paint.Style.FILL);
                canvas.drawArc(-9.2f,-9.2f,9.2f,9.2f,dark()?90:270,180,true,ink);
            } else if (kind.equals("play")) {
                ink.setStyle(Paint.Style.FILL);
                ink.setColor(isPressed()?0xff71301f:accent());
                canvas.drawCircle(0,0,23,ink);
                ink.setColor(dark()?INK:CREAM);
                if (reader!=null && reader.playing) {
                    canvas.drawRoundRect(-6.7f,-7.5f,-2.4f,7.5f,1,1,ink);
                    canvas.drawRoundRect(2.4f,-7.5f,6.7f,7.5f,1,1,ink);
                } else {
                    p.moveTo(-4.8f,-8); p.lineTo(8.2f,0); p.lineTo(-4.8f,8); p.close();
                    ink.setStyle(Paint.Style.FILL_AND_STROKE);
                    ink.setStrokeWidth(1.4f);
                    canvas.drawPath(p,ink);
                }
            } else {
                if (kind.equals("next")) canvas.scale(-1,1);
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(2);
                canvas.drawLine(-8,-8,-8,8,ink);
                p.moveTo(7,-8); p.lineTo(-4,0); p.lineTo(7,8);
                canvas.drawPath(p,ink);
            }
        }
    }
}

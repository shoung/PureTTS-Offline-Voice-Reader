package tw.listen.pocket;

import android.content.Context;
import android.graphics.Typeface;
import android.text.*;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;
import java.util.Arrays;

/** Virtualized continuous pages. Only visible paragraphs become Android text layouts. */
final class PageText extends ListView {
    interface Actions {
        void seek(int index);
        void browsing(boolean manual);
    }
    private final Typeface serif;
    private final Actions actions;
    private final Paragraphs paragraphs=new Paragraphs();
    private Book book;
    private int[] starts=new int[0];
    private boolean dark,manual;
    private int active=-1;
    private final int slop;

    PageText(Context context,Typeface font,Actions a) {
        super(context);
        actions=a;
        serif=font;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setDivider(null);
        setSelector(android.R.color.transparent);
        setPadding(0,dp(10),0,dp(14));
        setClipToPadding(true);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        setAdapter(paragraphs);
        setOnScrollListener(new OnScrollListener() {
            public void onScrollStateChanged(AbsListView list,int state) {
                if (state==SCROLL_STATE_TOUCH_SCROLL) detach();
            }
            public void onScroll(AbsListView list,int first,int visible,int count) {}
        });
    }

    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private void detach() {
        if (!manual) { manual=true; actions.browsing(true); }
    }
    void resumeFollowing() {
        manual=false;
        actions.browsing(false);
        post(reveal);
    }
    boolean browsing() { return manual; }
    void night(boolean value) {
        if (dark==value) return;
        dark=value;
        paragraphs.notifyDataSetChanged();
    }
    void show(Book next,int position,boolean force) {
        if (book!=next) {
            book=next;
            // Keep a paragraph together but split very long paragraphs into manageable blocks.
            int count=book.parts.size();
            int[] index=new int[count+1];
            int n=0,chars=0;
            for (int i=0;i<count;i++) {
                int length=book.parts.get(i).length();
                if (i==0 || BookText.startsParagraph(book.parts,i) || chars+length>156) {
                    index[n++]=i;
                    chars=0;
                }
                chars+=length;
            }
            index[n]=count;
            starts=Arrays.copyOf(index,n+1);
            active=position;
            paragraphs.notifyDataSetChanged();
            manual=false;
            actions.browsing(false);
            setSelectionFromTop(rowFor(active),position==0?0:dp(36));
            post(reveal);
            return;
        }
        if (position==active && !force) return;
        int old=rowFor(active);
        active=position;
        int row=rowFor(position);
        updateVisible(old);
        if (old!=row) updateVisible(row);
        if (force) {
            manual=false;
            actions.browsing(false);
        }
        if (!manual) {
            removeCallbacks(reveal);
            post(reveal);
        }
    }
    private int rowFor(int index) {
        int at=Arrays.binarySearch(starts,index);
        return at>=0?at:-at-2;
    }
    private void updateVisible(int row) {
        View cell=getChildAt(row-getFirstVisiblePosition());
        if (cell instanceof Line && ((Line)cell).row==row) ((Line)cell).highlight();
    }
    private final Runnable reveal=new Runnable() {
        @Override public void run() {
            if (manual || book==null || active<0 || getHeight()==0 || !isShown()) return;
            int row=rowFor(active);
            Line line=(Line)getChildAt(row-getFirstVisiblePosition());
            if (line==null || line.row!=row || line.owner!=book.id) {
                setSelectionFromTop(row,dp(32));
                postDelayed(this,65);
                return;
            }
            Layout layout=line.getLayout();
            if (layout==null) return;
            int relative=active-starts[row];
            int first=layout.getLineForOffset(line.offsets[relative]);
            int last=layout.getLineForOffset(Math.max(0,line.offsets[relative+1]-1));
            int top=line.getTop()+line.getTotalPaddingTop()+layout.getLineTop(first);
            int bottom=line.getTop()+line.getTotalPaddingTop()+layout.getLineBottom(last);
            if (top<getPaddingTop()-1 || bottom>getHeight()-getPaddingBottom()+1) {
                int target=Math.max(getPaddingTop(), Math.min(getHeight()/5,
                    getHeight()-getPaddingBottom()-(bottom-top)));
                smoothScrollBy(top-target,220);
            }
        }
    };
    private final class Paragraphs extends BaseAdapter {
        public int getCount() { return Math.max(0,starts.length-1); }
        public Object getItem(int i) { return starts[i]; }
        public long getItemId(int i) { return starts[i]; }
        public View getView(int i,View recycled,ViewGroup parent) {
            Line line=recycled instanceof Line ? (Line)recycled : new Line();
            line.bind(i);
            return line;
        }
    }
    private final class Line extends TextView {
        long owner;
        int row;
        int[] offsets;
        float downX,downY;
        boolean moved;
        int tapped=-1;
        BackgroundColorSpan shade;
        ForegroundColorSpan accent;

        Line() {
            super(PageText.this.getContext());
            setLayoutParams(new AbsListView.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
            setTypeface(serif);
            setTextSize(19);
            setLineSpacing(dp(5),1.10f);
            setIncludeFontPadding(false);
            setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
            setTextIsSelectable(true);
            setFocusable(true);
            setOnLongClickListener(v->{ detach(); return false; });
        }
        void bind(int i) {
            owner=book.id;
            row=i;
            int start=starts[row],end=starts[row+1];
            boolean paragraph=BookText.startsParagraph(book.parts,start);
            int margin=Math.max(dp(20),(PageText.this.getWidth()-dp(570))/2);
            setPadding(margin,paragraph?dp(6):0,margin,dp(4));
            setTextColor(dark?0xffe5dfd1:0xff312d26);
            setHighlightColor(dark?0xaa967250:0x889ac4bb);
            offsets=new int[end-start+1];
            StringBuilder text=new StringBuilder();
            for (int p=start;p<end;p++) {
                String part=book.parts.get(p);
                if (text.length()>0 && text.charAt(text.length()-1)<128 && part.charAt(0)<128) text.append(' ');
                offsets[p-start]=text.length();
                text.append(part);
            }
            offsets[end-start]=text.length();
            setText(text,BufferType.SPANNABLE);
            shade=null; accent=null;
            highlight();
        }
        void highlight() {
            if (owner!=book.id) return;
            Spannable value=(Spannable)getText();
            if (shade!=null) { value.removeSpan(shade); value.removeSpan(accent); }
            int rel=active-starts[row];
            if (rel<0 || rel>=offsets.length-1) return;
            shade=new BackgroundColorSpan(dark?0xff6d4c37:0xffeed2a9);
            accent=new ForegroundColorSpan(dark?0xfffff0ce:0xff642f1d);
            value.setSpan(shade,offsets[rel],offsets[rel+1],Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            value.setSpan(accent,offsets[rel],offsets[rel+1],Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            invalidate();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int action=e.getActionMasked();
            if (action==MotionEvent.ACTION_DOWN) {
                downX=e.getX(); downY=e.getY(); moved=hasSelection(); tapped=-1;
            }
            if (Math.abs(e.getX()-downX)>slop || Math.abs(e.getY()-downY)>slop) moved=true;
            boolean tap=action==MotionEvent.ACTION_UP && !moved && !hasSelection()
                    && e.getEventTime()-e.getDownTime()<ViewConfiguration.getLongPressTimeout();
            if (tap && owner==book.id) {
                int offset=getOffsetForPosition(e.getX(),e.getY());
                int idx=0;
                while (idx+2<offsets.length && offset>=offsets[idx+1]) idx++;
                tapped=starts[row]+idx;
            }
            boolean used=super.onTouchEvent(e);
            if (tap && tapped>=0) {
                int at=tapped; tapped=-1;
                actions.seek(at);
            }
            return used || tap;
        }
    }
}

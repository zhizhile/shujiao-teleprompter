package studio.shujiao.cue;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** A local sample of the floating reader. It needs no system overlay permission. */
final class PromptPreview extends FrameLayout {
    private final ScrollView reader;
    interface OnResize {void change(int percent,int heightDp);}
    private final FrameLayout window;
    private final TextView words;
    private final TextView toggle;
    private final SharedPreferences prefs;
    private boolean playing = true;
    private boolean active;
    private long last;
    private float fraction;
    private String script = "";

    PromptPreview(Context context, Typeface font, SharedPreferences prefs, OnResize onResize) {
        super(context);
        this.prefs = prefs;
        setBackgroundColor(0xfffff9ea);
        LinearLayout heading = new LinearLayout(context);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        ImageView avatar = new ImageView(context);
        avatar.setImageResource(R.drawable.shujiao);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xffffe0e0);
        mask.setCornerRadius(dp(9));
        avatar.setBackground(mask);
        avatar.setClipToOutline(true);
        heading.addView(avatar,new LinearLayout.LayoutParams(dp(36),dp(36)));
        TextView brand = new TextView(context);
        brand.setText("薯角提词器");brand.setTypeface(font);brand.setTextSize(24);
        brand.setTextColor(0xff56342d);brand.setPadding(dp(9),0,0,0);
        heading.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        LayoutParams headingArea = new LayoutParams(-1,dp(52));
        headingArea.setMargins(dp(18),0,dp(18),0);
        addView(heading,headingArea);
        reader = new ScrollView(context);
        reader.setVerticalScrollBarEnabled(false);
        words = new TextView(context);
        words.setTypeface(font);
        words.setTextColor(0xff382c28);
        words.setPadding(dp(10),dp(4),dp(8),dp(4));
        reader.addView(words);
        window=new FrameLayout(context);
        GradientDrawable paper=new GradientDrawable();
        paper.setColor(0xffdac6a8);paper.setCornerRadius(dp(12));
        window.setBackground(paper);window.setClipToOutline(true);
        window.addView(reader,new LayoutParams(-1,-1));
        ResizeGrip grip=new ResizeGrip(context,new ResizeGrip.Drag(){
            int startWidth,startHeight;
            public void begin(){startWidth=window.getWidth();startHeight=window.getHeight();}
            public void move(float dx,float dy){
                int w=Math.round((startWidth+dx)*100f/availableWidth());
                int h=Math.round((startHeight+dy)*380f/previewHeightLimit());
                onResize.change(ResizeGrip.limit(w,48,96),ResizeGrip.limit(h,100,380));
            }
            public void end(){}
        });
        window.addView(grip,new LayoutParams(dp(42),dp(42),Gravity.RIGHT|Gravity.BOTTOM));
        LayoutParams area=new LayoutParams(-1,dp(100),Gravity.LEFT|Gravity.TOP);
        area.leftMargin=dp(18);area.topMargin=dp(52);addView(window,area);
        toggle = new TextView(context);
        toggle.setTypeface(font);
        toggle.setTextSize(16);
        toggle.setTextColor(0xff49332c);
        toggle.setGravity(Gravity.CENTER);
        toggle.setText("暂停预览");
        GradientDrawable toggleBg=new GradientDrawable();
        toggleBg.setColor(0xfff5e7d5);toggleBg.setCornerRadius(dp(12));
        toggle.setBackground(toggleBg);
        toggle.setPadding(dp(12),0,dp(12),0);
        toggle.setOnClickListener(v -> setPlaying(!playing));
        heading.addView(toggle,new LinearLayout.LayoutParams(-2,dp(34)));
        applySettings();
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void applySettings(){
        words.setTextSize(prefs.getInt("size",30));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1),0xffb99473);
        bg.setColor(((255*prefs.getInt("opacity",87)/100)<<24)|0xfff8e9);
        reader.setBackground(bg);
        requestLayout();
    }
    private int availableWidth(){return Math.max(1,getWidth()-dp(36));}
    private int previewHeightLimit(){
        return Math.max(dp(66),Math.min(dp(180),getResources().getDisplayMetrics().heightPixels/3-dp(60)));
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec);
        int available=Math.max(1,width-dp(36));
        LayoutParams lp=(LayoutParams)window.getLayoutParams();
        lp.width=Math.min(available,Math.max(dp(130),available*prefs.getInt("width",80)/100));
        lp.height=Math.max(1,Math.round(previewHeightLimit()*prefs.getInt("height",210)/380f));
        int measured=resolveSize(dp(58)+lp.height,heightSpec);
        super.onMeasure(widthSpec,MeasureSpec.makeMeasureSpec(measured,MeasureSpec.EXACTLY));
    }
    void setScript(String input){
        String next=input.trim();
        if(next.isEmpty())next="把稿子放在镜头旁，按自己的节奏说。";
        if(next.equals(script))return;
        script=next;
        // Short drafts repeat here so that even a one-line draft demonstrates speed.
        StringBuilder demo=new StringBuilder(next);
        while(demo.length()<180)demo.append("\n\n").append(next);
        words.setText(demo);
        reader.scrollTo(0,0);
    }
    void setPlaying(boolean enabled){
        playing=enabled;
        toggle.setText(enabled?"暂停预览":"继续预览");
        schedule();
    }
    void setActive(boolean enabled){active=enabled;schedule();}
    private void schedule(){
        removeCallbacks(tick);
        last=SystemClock.elapsedRealtime();fraction=0;
        if(active && playing)postOnAnimation(tick);
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!active || !playing)return;
            long now=SystemClock.elapsedRealtime();
            fraction+=dp(prefs.getInt("speed",28))*Math.min(now-last,100)/1000f;
            last=now;
            int step=(int)fraction;
            fraction-=step;
            if(reader.canScrollVertically(1))reader.scrollBy(0,step);
            else reader.scrollTo(0,0);
            postOnAnimation(this);
        }
    };
}

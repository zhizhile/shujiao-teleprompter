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
    private final TextView words;
    private final TextView toggle;
    private final SharedPreferences prefs;
    private boolean playing = true;
    private boolean active;
    private long last;
    private float fraction;
    private String script = "";

    PromptPreview(Context context, Typeface font, SharedPreferences prefs) {
        super(context);
        this.prefs = prefs;
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff9fc4ca, 0xffd8b992, 0xff8bb99f}));
        ImageView portrait = new ImageView(context);
        portrait.setImageResource(R.drawable.shujiao);
        portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(portrait, new LayoutParams(dp(130), -1, Gravity.RIGHT));
        reader = new ScrollView(context);
        reader.setVerticalScrollBarEnabled(false);
        words = new TextView(context);
        words.setTypeface(font);
        words.setTextColor(0xff382c28);
        words.setPadding(dp(10),dp(4),dp(8),dp(4));
        reader.addView(words);
        LayoutParams window = new LayoutParams(-1,-1,Gravity.CENTER_HORIZONTAL);
        window.topMargin = dp(32);
        window.bottomMargin = dp(6);
        addView(reader,window);
        toggle = new TextView(context);
        toggle.setTypeface(font);
        toggle.setTextSize(16);
        toggle.setTextColor(0xff49332c);
        toggle.setBackgroundColor(0xfffff9ed);
        toggle.setGravity(Gravity.CENTER);
        toggle.setText("实时预览 · 暂停");
        toggle.setOnClickListener(v -> setPlaying(!playing));
        addView(toggle,new LayoutParams(-1,dp(30),Gravity.TOP));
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
        resize(getWidth());
    }
    private void resize(int w){
        if(w<=0)return;
        LayoutParams lp=(LayoutParams)reader.getLayoutParams();
        int width=Math.min(w,Math.max(dp(190),w*prefs.getInt("width",80)/100));
        if(lp.width!=width){lp.width=width;reader.setLayoutParams(lp);}
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        resize(w);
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
        toggle.setText(enabled?"实时预览 · 暂停":"实时预览 · 继续");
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

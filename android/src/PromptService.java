package studio.shujiao.cue;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class PromptService extends Service {
    WindowManager wm;
    WindowManager.LayoutParams layout;
    LinearLayout panel,bar,speedBar;
    SeekBar speedSlider;
    TextView speedValue;
    final SharedPreferences.OnSharedPreferenceChangeListener speedChanged=(store,key)->{
        if ("speed".equals(key) && speedSlider!=null) syncSpeed();
    };
    ScrollView reader;
    FrameLayout readingArea;
    int widthPercent,heightDp;
    TextView words,title,play,fold,close;
    SharedPreferences prefs;
    Typeface font;
    boolean collapsed, running, attached;
    long last;
    float fraction;
    int expandedX, expandedY;
    final String channel="floating_prompt";
    int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    public IBinder onBind(Intent intent){return null;}
    public void onCreate(){
        super.onCreate(); wm=getSystemService(WindowManager.class);
        prefs=getSharedPreferences("cue",MODE_PRIVATE);font=Typeface.createFromAsset(getAssets(),"cue.ttf");
        prefs.registerOnSharedPreferenceChangeListener(speedChanged);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(channel,"悬浮提词",NotificationManager.IMPORTANCE_LOW));
    }
    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null && "close".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        PendingIntent settings=PendingIntent.getActivity(this,0,new Intent(this,CueActivity.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent end=PendingIntent.getService(this,1,new Intent(this,PromptService.class).setAction("close"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("薯角悬浮提词").setContentText("点此返回稿件设置").setContentIntent(settings)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"关闭提词",end).setOngoing(true).build());
        if(!Settings.canDrawOverlays(this)){stopSelf();return START_NOT_STICKY;}
        removePanel();
        try {showPanel();}catch(WindowManager.BadTokenException | SecurityException e){Toast.makeText(this,"系统未允许显示悬浮窗",Toast.LENGTH_LONG).show();stopSelf();}
        return START_NOT_STICKY;
    }
    TextView control(String label){
        TextView t=new TextView(this); t.setText(label); t.setTypeface(font); t.setTextSize(15);
        t.setGravity(Gravity.CENTER); t.setTextColor(0xff7b332c); return t;
    }
    void showPanel(){
        collapsed=false;
        widthPercent=prefs.getInt("width",80);heightDp=prefs.getInt("height",210);
        panel=new LinearLayout(this);panel.setOrientation(1);
        bar=new LinearLayout(this);panel.addView(bar,new LinearLayout.LayoutParams(-1,dp(44)));
        title=control("移动 ⠿");play=control("滚动");fold=control("收起");close=control("关闭");
        TextView speed=control("调速");
        for(TextView c:new TextView[]{title,play,speed,fold,close}){
            c.setSingleLine(true);c.setTextSize(14);
            bar.addView(c,new LinearLayout.LayoutParams(0,-1,1));
        }
        addSpeedBar();
        speed.setOnClickListener(v->showSpeedControls(true));
        readingArea=new FrameLayout(this); panel.addView(readingArea,new LinearLayout.LayoutParams(-1,0,1));
        reader=new ScrollView(this);readingArea.addView(reader,new FrameLayout.LayoutParams(-1,-1));
        ResizeGrip grip=new ResizeGrip(this,new ResizeGrip.Drag(){
            int initialWidth,initialHeight;
            public void begin(){initialWidth=layout.width;initialHeight=layout.height;}
            public void move(float dx,float dy){
                android.util.DisplayMetrics m=getResources().getDisplayMetrics();
                widthPercent=ResizeGrip.limit(Math.round((initialWidth+dx)*100f/m.widthPixels),48,96);
                heightDp=ResizeGrip.limit(Math.round((initialHeight+dy)/m.density),100,380);
                sizePanel();wm.updateViewLayout(panel,layout);
            }
            public void end(){prefs.edit().putInt("width",widthPercent).putInt("height",heightDp)
                .putInt("windowX",layout.x).putInt("windowY",layout.y).apply();}
        });
        readingArea.addView(grip,new FrameLayout.LayoutParams(dp(42),dp(42),Gravity.RIGHT|Gravity.BOTTOM));
        words=control(""); words.setGravity(Gravity.START);words.setTextColor(0xff382c28);
        words.setTextSize(prefs.getInt("size",30));words.setPadding(dp(10),0,dp(8),dp(30));words.setText(prefs.getString("draft",""));reader.addView(words);
        layout=new WindowManager.LayoutParams(1,1,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        layout.gravity=Gravity.TOP|Gravity.LEFT;layout.x=prefs.getInt("windowX",dp(10));layout.y=prefs.getInt("windowY",dp(22));
        sizePanel();wm.addView(panel,layout);attached=true;
        title.setContentDescription("拖动窗口，收起后轻点展开");
        title.setOnTouchListener(new View.OnTouchListener(){
            float sx,sy;int x,y;boolean dragged;
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:sx=e.getRawX();sy=e.getRawY();x=layout.x;y=layout.y;dragged=false;return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-sx,dy=e.getRawY()-sy;
                        if(Math.abs(dx)+Math.abs(dy)>dp(4))dragged=true;
                        if(dragged){layout.x=x+Math.round(dx);layout.y=y+Math.round(dy);clamp();wm.updateViewLayout(panel,layout);}return true;
                    case MotionEvent.ACTION_UP:
                        if(!dragged && collapsed)toggleFold();
                        else if(dragged && !collapsed)prefs.edit().putInt("windowX",layout.x).putInt("windowY",layout.y).apply();
                        return true;
                    default:return true;
                }
            }
        });
        fold.setOnClickListener(v->toggleFold());close.setOnClickListener(v->stopSelf());
        play.setOnClickListener(v->{if(running)pause();else {if(!reader.canScrollVertically(1))reader.scrollTo(0,0);last=SystemClock.elapsedRealtime();fraction=0;running=true;play.setText("暂停");panel.postOnAnimation(tick);}});
    }
    void addSpeedBar(){
        speedBar=new LinearLayout(this);speedBar.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(speedBar,new LinearLayout.LayoutParams(-1,dp(44)));
        speedBar.setVisibility(View.GONE);
        TextView slower=control("−"), faster=control("＋"), done=control("完成");
        slower.setContentDescription("减慢滚动");faster.setContentDescription("加快滚动");
        speedValue=control("");speedValue.setTextSize(13);
        speedBar.addView(slower,dp(27),-1);
        speedSlider=new SeekBar(this);speedSlider.setMax(94);speedSlider.setContentDescription("滚动速度");
        speedSlider.setPadding(dp(6),0,dp(6),0);
        speedBar.addView(speedSlider,new LinearLayout.LayoutParams(0,-1,1));
        speedBar.addView(faster,dp(27),-1);speedBar.addView(speedValue,dp(28),-1);
        speedBar.addView(done,dp(36),-1);
        speedSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean user){if(user)setSpeed(progress+6);}
            public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
        });
        slower.setOnClickListener(v->setSpeed(prefs.getInt("speed",28)-4));
        faster.setOnClickListener(v->setSpeed(prefs.getInt("speed",28)+4));
        done.setOnClickListener(v->showSpeedControls(false));
        syncSpeed();
    }
    void syncSpeed(){
        int value=prefs.getInt("speed",28);
        speedSlider.setProgress(value-6);
        speedValue.setText(String.valueOf(value));
    }
    void setSpeed(int value){prefs.edit().putInt("speed",ResizeGrip.limit(value,6,100)).apply();}
    void showSpeedControls(boolean show){
        bar.setVisibility(show?View.GONE:View.VISIBLE);
        speedBar.setVisibility(show?View.VISIBLE:View.GONE);
    }
    void toggleFold(){
        if(!collapsed){pause();expandedX=layout.x;expandedY=layout.y;}
        else {layout.x=expandedX;layout.y=expandedY;}
        collapsed=!collapsed;int vis=collapsed?View.GONE:View.VISIBLE;
        for(int i=1;i<bar.getChildCount();i++)bar.getChildAt(i).setVisibility(vis);
        readingArea.setVisibility(vis);
        title.setText(collapsed?"薯":"移动 ⠿");sizePanel();wm.updateViewLayout(panel,layout);
    }
    void sizePanel(){
        android.util.DisplayMetrics m=getResources().getDisplayMetrics();
        layout.width=collapsed?dp(48):Math.min(m.widthPixels,Math.max(dp(150),m.widthPixels*widthPercent/100));
        layout.height=collapsed?dp(46):Math.min(dp(heightDp),m.heightPixels-dp(50));
        GradientDrawable bg=new GradientDrawable();int alpha=collapsed?255:255*prefs.getInt("opacity",87)/100;
        bg.setColor((alpha<<24)|0xfff8e9);bg.setCornerRadius(dp(collapsed?24:14));bg.setStroke(dp(1),0xffb99473);panel.setBackground(bg);
        clamp();
    }
    void clamp(){android.util.DisplayMetrics m=getResources().getDisplayMetrics();
        layout.x=Math.max(0,Math.min(layout.x,m.widthPixels-layout.width));layout.y=Math.max(0,Math.min(layout.y,m.heightPixels-layout.height-dp(24)));}
    public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);if(attached){sizePanel();wm.updateViewLayout(panel,layout);}}
    final Runnable tick=new Runnable(){public void run(){
        if(!running)return;
        long now=SystemClock.elapsedRealtime();fraction+=dp(prefs.getInt("speed",28))*Math.min(now-last,100)/1000f;last=now;
        int step=(int)fraction;fraction-=step;reader.scrollBy(0,step);
        if(reader.canScrollVertically(1))panel.postOnAnimation(this);else{pause();play.setText("重读");}
    }};
    void pause(){running=false;if(panel!=null)panel.removeCallbacks(tick);if(play!=null)play.setText("滚动");}
    void removePanel(){pause();if(attached){wm.removeViewImmediate(panel);attached=false;}}
    public void onDestroy(){prefs.unregisterOnSharedPreferenceChangeListener(speedChanged);removePanel();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}

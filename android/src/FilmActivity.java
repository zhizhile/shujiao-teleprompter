package studio.shujiao.cue;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class FilmActivity extends Activity implements FilmCamera.Ui, TextureView.SurfaceTextureListener {
    private FilmCamera cam;
    private SharedPreferences prefs;
    private TextureView view;
    private Surface surface;
    private FrameLayout frame;
    private ScrollView reader;
    private LinearLayout controls;
    private TextView status;
    private Button record,flip,quality,zoom,pause,allow;
    private Typeface font;
    private boolean asked,waiting,wasRecording,scrolling;
    private long lastTick;
    private float fraction;

    private int dp(float n){ return Math.round(n*getResources().getDisplayMetrics().density); }
    private Button button(String label){
        Button b=new Button(this);
        b.setText(label);b.setTypeface(font);b.setTextSize(15);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(4),0,dp(4),0);
        b.setTextColor(0xff49332c);
        b.setBackgroundTintList(ColorStateList.valueOf(0xfffff4db));
        return b;
    }
    private void rowButton(LinearLayout row,Button b){
        row.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("cue",MODE_PRIVATE);
        cam=new FilmCamera(this,this);
        asked=state!=null && state.getBoolean("asked");
        font=Typeface.createFromAsset(getAssets(),"cue.ttf");
        frame=new FrameLayout(this);frame.setBackgroundColor(0xfff8efdf);
        view=new TextureView(this);frame.addView(view);
        view.setSurfaceTextureListener(this);
        ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){
                if(cam.ready)cam.setZoom(cam.zoom*d.getScaleFactor());
                return true;
            }
        });
        view.setOnTouchListener((v,e)->{pinch.onTouchEvent(e);return true;});
        reader=new ScrollView(this);
        reader.setBackgroundColor(((255*prefs.getInt("opacity",87)/100)<<24)|0xfff8e9);
        TextView words=new TextView(this);words.setTypeface(font);words.setTextColor(0xff382c28);
        words.setTextSize(prefs.getInt("size",30));words.setPadding(dp(10),dp(4),dp(10),dp(4));
        words.setText(prefs.getString("draft",""));reader.addView(words);
        FrameLayout.LayoutParams area=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        area.topMargin=dp(8);frame.addView(reader,area);
        controls=new LinearLayout(this);controls.setPadding(dp(8),0,dp(8),dp(6));
        controls.setOrientation(LinearLayout.VERTICAL);controls.setBackgroundColor(0xfffdf4e7);
        frame.addView(controls,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        status=new TextView(this);status.setGravity(Gravity.CENTER);status.setTextColor(0xff49332c);status.setTypeface(font);
        controls.addView(status);message("准备取景…");
        allow=button("允许相机和麦克风");controls.addView(allow);
        allow.setOnClickListener(v->{
            if(asked && !canAskMissingPermissions()){
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
            }else requestAccess();
        });
        LinearLayout choices=new LinearLayout(this);controls.addView(choices);
        flip=button("换镜头");quality=button("画质");zoom=button("1×");pause=button("暂停提词");
        for(Button b:new Button[]{flip,quality,zoom,pause})rowButton(choices,b);
        flip.setOnClickListener(v->reconfigure(true,0));
        quality.setOnClickListener(v->{
            PopupMenu menu=new PopupMenu(this,quality);
            for(int i=0;i<cam.formats.size();i++)menu.getMenu().add(0,i,0,cam.formats.get(i).label());
            menu.setOnMenuItemClickListener(item->{reconfigure(false,item.getItemId());return true;});menu.show();
        });
        zoom.setOnClickListener(v->{
            PopupMenu menu=new PopupMenu(this,zoom);
            menu.getMenu().add(0,1,0,"1×");if(cam.maxZoom>=2)menu.getMenu().add(0,2,0,"2×");
            menu.setOnMenuItemClickListener(item->{cam.setZoom(item.getItemId());return true;});menu.show();
        });
        pause.setOnClickListener(v->{scrolling=!scrolling;refresh();});
        LinearLayout actions=new LinearLayout(this);controls.addView(actions);
        Button back=button("返回备稿");rowButton(actions,back);back.setOnClickListener(v->finish());
        record=button("开始录制");rowButton(actions,record);record.setTextColor(-1);
        record.setBackgroundTintList(ColorStateList.valueOf(0xffa84338));
        record.setOnClickListener(v->{if(cam.recording)cam.finish(true);else cam.record();});
        frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or_,ob)->{
            area.width=(r-l)*prefs.getInt("width",80)/100;
            area.height=Math.max(1,Math.min(dp(prefs.getInt("height",210)),(b-t-controls.getMeasuredHeight())/2));
            reader.setLayoutParams(area);transform();
        });
        controls.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or_,ob)->transform());
        setContentView(frame);refresh();
    }
    private void reconfigure(boolean changeLens,int index){
        if(cam.recording || !cam.ready)return;
        cam.close();
        try{
            if(changeLens)cam.select((cam.lens+1)%cam.lenses.size());
            else{cam.quality=index;cam.choosePreview();}
            startPreview();
        }catch(Exception e){message("当前镜头暂时无法使用。");}
        refresh();
    }
    private boolean granted(String permission){return checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;}
    private static final String[] PERMS={Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO};
    private boolean permitted(){return granted(PERMS[0]) && granted(PERMS[1]);}
    private boolean canAskMissingPermissions(){
        for(String p:PERMS)if(!granted(p) && !shouldShowRequestPermissionRationale(p))return false;
        return true;
    }
    private void requestAccess(){
        if(waiting)return;
        ArrayList<String> missing=new ArrayList<>();
        for(String p:PERMS)if(!granted(p))missing.add(p);
        if(missing.isEmpty()){startPreview();return;}
        asked=true;waiting=true;requestPermissions(missing.toArray(new String[0]),1);
    }
    public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code!=1)return;
        waiting=false;
        if(permitted())startPreview();else message("拍口播需要相机和麦克风权限。");
        refresh();
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("asked",asked);}
    protected void onResume(){
        super.onResume();cam.active=true;
        if(permitted())startPreview();else if(!asked)requestAccess();
        refresh();
    }
    protected void onPause(){cam.active=false;cam.close();frame.removeCallbacks(tick);super.onPause();}
    private void startPreview(){
        if(!cam.active || !permitted() || !view.isAvailable() || cam.opening || cam.camera!=null)return;
        try{
            cam.discover();
            SurfaceTexture texture=view.getSurfaceTexture();
            texture.setDefaultBufferSize(cam.previewSize.getWidth(),cam.previewSize.getHeight());
            if(surface==null)surface=new Surface(texture);
            transform();cam.open(surface);
        }catch(Exception e){message("当前没有可用的录像镜头。可以返回备稿，使用悬浮提词。");}
    }
    private void transform(){
        if(cam.previewSize==null || controls==null)return;
        int availableWidth=frame.getWidth();
        int availableHeight=frame.getHeight()-controls.getHeight();
        if(availableWidth<=0 || availableHeight<=0)return;
        boolean swap=cam.angle()%180!=0;
        int w=swap?cam.previewSize.getHeight():cam.previewSize.getWidth();
        int h=swap?cam.previewSize.getWidth():cam.previewSize.getHeight();
        float scale=Math.min((float)availableWidth/w,(float)availableHeight/h);
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)view.getLayoutParams();
        int newWidth=Math.round(w*scale),newHeight=Math.round(h*scale);
        int top=(availableHeight-newHeight)/2;
        if(lp.width!=newWidth || lp.height!=newHeight || lp.topMargin!=top){
            lp.width=newWidth;lp.height=newHeight;lp.topMargin=top;
            lp.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;view.setLayoutParams(lp);
        }
    }
    public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){startPreview();}
    public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){transform();}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture t){cam.close();if(surface!=null){surface.release();surface=null;}return true;}
    public void onSurfaceTextureUpdated(SurfaceTexture t){}
    public void message(String s){status.setText(s);}
    public void refresh(){
        boolean filming=cam.recording;
        if(filming!=wasRecording){
            wasRecording=filming;scrolling=filming;
            frame.removeCallbacks(tick);
            if(filming){reader.scrollTo(0,0);fraction=0;lastTick=SystemClock.elapsedRealtime();frame.postOnAnimation(tick);}
        }
        if(cam.ready && !filming && ("准备取景…".contentEquals(status.getText()) || "拍口播需要相机和麦克风权限。".contentEquals(status.getText())))message("取景区可双指缩放，准备好后点「开始录制」。");
        allow.setVisibility(permitted()?View.GONE:View.VISIBLE);
        allow.setText(asked && !canAskMissingPermissions()?"打开应用设置":"允许相机和麦克风");
        flip.setEnabled(cam.ready && !filming && cam.lenses.size()>1);
        quality.setEnabled(cam.ready && !filming && cam.formats.size()>1);
        if(!cam.formats.isEmpty())quality.setText(cam.formats.get(cam.quality).label()+" ▾");
        zoom.setEnabled(cam.ready && cam.maxZoom>1);
        zoom.setText(String.format(Locale.ROOT,"%.1f×",cam.zoom));
        pause.setEnabled(filming);pause.setText(!filming || scrolling?"暂停提词":"继续提词");
        record.setEnabled(cam.ready);record.setText(filming?"结束并保存":"开始录制");
        if(filming)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!cam.recording || !cam.active)return;
            long now=SystemClock.elapsedRealtime();
            if(scrolling){
                fraction+=dp(prefs.getInt("speed",28))*Math.min(now-lastTick,100)/1000f;
                int step=(int)fraction;fraction-=step;reader.scrollBy(0,step);
            }
            lastTick=now;frame.postOnAnimation(this);
        }
    };
}

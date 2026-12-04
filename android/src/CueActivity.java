package studio.shujiao.cue;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.util.List;

@SuppressWarnings("deprecation")
public class CueActivity extends Activity implements TextureView.SurfaceTextureListener {
    final int cream=0xfffffaee, ink=0xff49332c, red=0xffa84338;
    final String sample="大家好，今天想跟你分享一件小事。\n\n把手机放在眼睛的高度，看看镜头，我们就开始吧。";
    FrameLayout frame;
    TextureView preview;
    ScrollView reader;
    TextView words,status;
    LinearLayout dock;
    Button record,edit,scrollButton;
    SharedPreferences prefs;
    Camera camera;
    Camera.CameraInfo info;
    MediaRecorder recorder;
    Uri pending;
    android.os.ParcelFileDescriptor output;
    int camId,orientation,videoW=1280,videoH=720,top;
    long started,last;
    float fraction;
    boolean rolling,foreground;
    Typeface font;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable paper(int color){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(15));return g;}
    TextView label(String s,int sp){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(ink);t.setTypeface(font);return t;}
    Button button(String s){Button b=new Button(this);b.setText(s);b.setTypeface(font);b.setTextColor(ink);b.setTextSize(16);b.setAllCaps(false);return b;}
    FrameLayout.LayoutParams overlay(int height,int gravity){FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(-1,height,gravity);p.setMargins(dp(12),dp(12),dp(12),dp(12));return p;}
    public void onCreate(Bundle state){
        super.onCreate(state);prefs=getSharedPreferences("cue",MODE_PRIVATE);
        font=Typeface.createFromAsset(getAssets(),"cue.ttf");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xff62463d);
        frame=new FrameLayout(this);frame.setBackgroundColor(0xfff5eacb);setContentView(frame);
        preview=new TextureView(this);frame.addView(preview);preview.setSurfaceTextureListener(this);
        reader=new ScrollView(this);reader.setFillViewport(false);reader.setBackground(paper(0xebfffaf0));
        words=label("",32);words.setPadding(dp(14),dp(8),dp(14),dp(12));reader.addView(words);
        frame.addView(reader,overlay(dp(200),Gravity.TOP));
        dock=new LinearLayout(this);dock.setOrientation(1);dock.setPadding(dp(8),dp(4),dp(8),dp(6));dock.setBackground(paper(0xf5fffaf0));
        frame.addView(dock,overlay(-2,Gravity.BOTTOM));
        status=label("薯角提词器 · 正在准备镜头",16);status.setGravity(Gravity.CENTER);dock.addView(status);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);dock.addView(row);
        edit=button("改稿");record=button("开始录制");scrollButton=button("试读");
        record.setTextColor(-1);record.setBackgroundTintList(ColorStateList.valueOf(red));
        for(Button b:new Button[]{edit,record,scrollButton})row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        edit.setOnClickListener(v->editor());record.setOnClickListener(v->{if(recorder!=null)finishTake();else if(permissions())startTake();else ask();});
        scrollButton.setOnClickListener(v->{if(rolling)stopText();else startText();});
        frame.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot){reader.setLayoutParams(overlay(Math.max(dp(90),(b-t)/3),Gravity.TOP));words.setPadding(dp(14),dp(8),dp(14),Math.max(dp(12),(b-t)/3-dp(55)));}});
        loadText();if(!permissions())ask();
    }
    boolean permissions(){return checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED && checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
    void ask(){requestPermissions(new String[]{Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO},1);}
    public void onRequestPermissionsResult(int code,String[] names,int[] grants){super.onRequestPermissionsResult(code,names,grants);if(permissions())openCamera();else status.setText("请在应用权限中允许相机和麦克风");}
    protected void onResume(){super.onResume();foreground=true;openCamera();}
    protected void onPause(){foreground=false;if(recorder!=null)finishTake();stopText();closeCamera();super.onPause();}
    void loadText(){words.setText(prefs.getString("draft",sample));words.setTextSize(prefs.getInt("size",32));reader.scrollTo(0,0);}
    void editor(){
        stopText();LinearLayout box=new LinearLayout(this);box.setPadding(dp(20),dp(10),dp(20),0);box.setOrientation(1);
        EditText field=new EditText(this);field.setMinLines(3);field.setMaxLines(6);field.setText(words.getText());box.addView(field);
        SeekBar size=slider(box,"字号",20,60,prefs.getInt("size",32));
        SeekBar speed=slider(box,"速度",6,100,prefs.getInt("speed",28));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("我的口播稿").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.show();dialog.getButton(-1).setOnClickListener(v->{String text=field.getText().toString().trim();if(text.isEmpty()){field.setError("请输入口播稿");return;}prefs.edit().putString("draft",text).putInt("size",size.getProgress()+20).putInt("speed",speed.getProgress()+6).apply();loadText();dialog.dismiss();});
    }
    SeekBar slider(LinearLayout box,String name,int min,int max,int value){TextView text=label(name+"  "+value,16);box.addView(text);SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(value-min);box.addView(bar);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean u){text.setText(name+"  "+(min+p));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});return bar;}
    boolean atEnd(){return reader.getScrollY()>=Math.max(0,words.getHeight()-reader.getHeight()-1);}
    final Runnable tick=new Runnable(){public void run(){if(!rolling)return;long now=SystemClock.elapsedRealtime();fraction+=dp(prefs.getInt("speed",28))*Math.min(now-last,100)/1000f;last=now;int n=(int)fraction;fraction-=n;reader.scrollBy(0,n);if(atEnd())stopText();else reader.postOnAnimation(this);}};
    void startText(){if(atEnd())reader.scrollTo(0,0);last=SystemClock.elapsedRealtime();fraction=0;rolling=true;scrollButton.setText("暂停滚动");reader.postOnAnimation(tick);}
    void stopText(){rolling=false;reader.removeCallbacks(tick);scrollButton.setText(recorder==null?"试读":"继续滚动");}
    void openCamera(){
        if(!foreground||!permissions()||!preview.isAvailable()||camera!=null)return;
        try{info=new Camera.CameraInfo();camId=-1;
            for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT){camId=i;break;}}
            if(camId<0)throw new Exception();camera=Camera.open(camId);
            Camera.Parameters p=camera.getParameters();List<Camera.Size> videos=p.getSupportedVideoSizes();
            Camera.Size vid=choose(videos==null?p.getSupportedPreviewSizes():videos,1280,720);videoW=vid.width;videoH=vid.height;
            Camera.Size display=choose(p.getSupportedPreviewSizes(),videoW,videoH);p.setPreviewSize(display.width,display.height);p.setRecordingHint(true);camera.setParameters(p);
            orientation=info.orientation;camera.setDisplayOrientation((360-orientation)%360);camera.setPreviewTexture(preview.getSurfaceTexture());
            int w=preview.getWidth(),h=preview.getHeight();float ratio=orientation%180==0?(float)display.width/display.height:(float)display.height/display.width;
            if(w>0&&h>0){float scale=ratio*h/w;Matrix m=new Matrix();m.setScale(Math.max(1,scale),Math.max(1,1/scale),w/2f,h/2f);preview.setTransform(m);}
            camera.startPreview();status.setText("薯角提词器 · 镜头已就绪");
        }catch(Exception e){closeCamera();status.setText("镜头暂时无法打开，点开始录制重试");}
    }
    Camera.Size choose(List<Camera.Size> sizes,int w,int h){Camera.Size best=sizes.get(0);double score=Double.MAX_VALUE;for(Camera.Size s:sizes){double d=Math.abs((double)s.width/s.height-(double)w/h)*50000+Math.abs(s.width-w)+Math.abs(s.height-h);if(d<score){score=d;best=s;}}return best;}
    void closeCamera(){if(camera!=null){try{camera.release();}catch(Exception ignored){}camera=null;}}
    void startTake(){
        openCamera();if(camera==null)return;
        stopText();reader.scrollTo(0,0);
        try{ContentValues cv=new ContentValues();cv.put(MediaStore.Video.Media.DISPLAY_NAME,"薯角口播-"+System.currentTimeMillis()+".mp4");cv.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");cv.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/薯角提词器");cv.put(MediaStore.Video.Media.IS_PENDING,1);
            pending=getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,cv);output=getContentResolver().openFileDescriptor(pending,"rw");
            camera.unlock();recorder=new MediaRecorder();recorder.setCamera(camera);recorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);recorder.setVideoSource(MediaRecorder.VideoSource.CAMERA);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setVideoSize(videoW,videoH);recorder.setVideoEncodingBitRate(6500000);recorder.setOrientationHint(orientation);recorder.setOutputFile(output.getFileDescriptor());
            recorder.setOnErrorListener((mr,a,b)->{if(mr==recorder)finishTake();});recorder.prepare();recorder.start();
            started=SystemClock.elapsedRealtime();edit.setEnabled(false);record.setText("结束录制");clock.run();startText();
        }catch(Exception e){releaseTake(false);status.setText("未能开始录制，请检查权限并重试");}
    }
    final Runnable clock=new Runnable(){public void run(){if(recorder==null)return;long seconds=(SystemClock.elapsedRealtime()-started)/1000;status.setText(String.format(java.util.Locale.CHINA,"● 录制中  %02d:%02d",seconds/60,seconds%60));status.postDelayed(this,500);}};
    void finishTake(){boolean ok=false;try{recorder.stop();ok=true;}catch(RuntimeException ignored){}ok=releaseTake(ok);status.setText(ok?"已保存到相册 · 薯角提词器":"本次视频未保存，请重新录制");}
    boolean releaseTake(boolean ok){status.removeCallbacks(clock);if(recorder!=null){try{recorder.release();}catch(Exception ignored){}recorder=null;}if(output!=null){try{output.close();}catch(Exception ignored){}output=null;}
        if(pending!=null){try{if(ok){ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.IS_PENDING,0);ok=getContentResolver().update(pending,v,null,null)>0;}if(!ok)getContentResolver().delete(pending,null,null);}catch(Exception e){ok=false;}pending=null;}
        stopText();closeCamera();openCamera();edit.setEnabled(true);record.setText("开始录制");return ok;}
    public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){openCamera();}
    public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(recorder!=null)finishTake();closeCamera();return true;}
    public void onSurfaceTextureUpdated(SurfaceTexture t){}
}

package studio.shujiao.cue;

import android.content.*;
import android.graphics.Rect;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Surface;
import java.util.*;

/** All camera and session callbacks run on the activity's main looper. */
final class FilmCamera {
    interface Ui { void refresh(); void message(String text); }
    static final class Format {
        final int width,height,bitrate,fps;
        Format(int w,int h,int rate,int frames){width=w;height=h;bitrate=rate;fps=frames;}
        String label(){return height==2160?"4K":height+"p";}
    }
    final List<Format> formats=new ArrayList<>();
    final List<String> lenses=new ArrayList<>();
    final Context ctx;
    final Ui ui;
    final CameraManager manager;
    CameraCharacteristics characteristics;
    CameraDevice camera;
    CameraCaptureSession session;
    CaptureRequest.Builder request;
    MediaRecorder recorder;
    ParcelFileDescriptor output;
    Uri pending;
    Surface preview;
    Size previewSize;
    int lens,quality,generation,sessionToken;
    boolean opening,ready,recording,active;
    float zoom=1,maxZoom=1;
    FilmCamera(Context ctx,Ui ui){this.ctx=ctx;this.ui=ui;manager=ctx.getSystemService(CameraManager.class);}
    boolean front(){return characteristics!=null && Objects.equals(characteristics.get(CameraCharacteristics.LENS_FACING),CameraCharacteristics.LENS_FACING_FRONT);}
    int angle(){Integer a=characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION);return a==null?0:a;}
    void discover() throws CameraAccessException {
        if(!lenses.isEmpty())return;
        List<String> ids=Arrays.asList(manager.getCameraIdList());
        for(int facing:new int[]{CameraCharacteristics.LENS_FACING_FRONT,CameraCharacteristics.LENS_FACING_BACK,CameraCharacteristics.LENS_FACING_EXTERNAL}){
            for(String id:ids){
                CameraCharacteristics c=manager.getCameraCharacteristics(id);
                if(Objects.equals(c.get(CameraCharacteristics.LENS_FACING),facing) && !options(id,c).isEmpty()){lenses.add(id);break;}
            }
        }
        if(lenses.isEmpty())throw new IllegalStateException("没有可用于录像的镜头");
        select(0);
    }
    private List<Format> options(String id,CameraCharacteristics c){
        ArrayList<Format> result=new ArrayList<>();
        StreamConfigurationMap map=c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        if(map==null || map.getOutputSizes(MediaRecorder.class)==null)return result;
        List<Size> sizes=Arrays.asList(map.getOutputSizes(MediaRecorder.class));
        for(int q:new int[]{CamcorderProfile.QUALITY_2160P,CamcorderProfile.QUALITY_1080P,CamcorderProfile.QUALITY_720P,CamcorderProfile.QUALITY_480P}){
            Format f=null;
            try{
                if(Build.VERSION.SDK_INT>=31){
                    EncoderProfiles profiles=CamcorderProfile.getAll(id,q);
                    if(profiles!=null)for(EncoderProfiles.VideoProfile v:profiles.getVideoProfiles()){
                        if(v.getCodec()==MediaRecorder.VideoEncoder.H264){f=new Format(v.getWidth(),v.getHeight(),v.getBitrate(),v.getFrameRate());break;}
                    }
                }
                if(f==null){
                    int number=Integer.parseInt(id);
                    if(CamcorderProfile.hasProfile(number,q)){
                        CamcorderProfile p=CamcorderProfile.get(number,q);
                        if(p.videoCodec==MediaRecorder.VideoEncoder.H264)f=new Format(p.videoFrameWidth,p.videoFrameHeight,p.videoBitRate,p.videoFrameRate);
                    }
                }
            }catch(RuntimeException ignored){}
            if(f!=null && sizes.contains(new Size(f.width,f.height)))result.add(f);
        }
        return result;
    }
    void select(int n) throws CameraAccessException {
        lens=n;characteristics=manager.getCameraCharacteristics(lenses.get(n));
        formats.clear();formats.addAll(options(lenses.get(n),characteristics));
        quality=0;
        for(int i=0;i<formats.size();i++)if(formats.get(i).height<=1080){quality=i;break;}
        Float limit=characteristics.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
        maxZoom=limit==null?1:Math.max(1,limit);zoom=1;
        choosePreview();
    }
    void choosePreview(){
        Format f=formats.get(quality);
        Size[] sizes=characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(android.graphics.SurfaceTexture.class);
        double best=Double.MAX_VALUE;
        for(Size s:sizes){
            double penalty=Math.abs((double)s.getWidth()/s.getHeight()-(double)f.width/f.height)*100000;
            penalty+=Math.abs(s.getWidth()-Math.min(1280,f.width));
            if(penalty<best){best=penalty;previewSize=s;}
        }
    }
    void open(Surface surface){
        preview=surface;
        if(!active || opening || camera!=null || !surface.isValid())return;
        int token=++generation;opening=true;
        try{
            manager.openCamera(lenses.get(lens),new CameraDevice.StateCallback(){
                public void onOpened(CameraDevice d){
                    if(token!=generation||!active){d.close();return;}
                    camera=d;opening=false;configure(false);
                }
                public void onDisconnected(CameraDevice d){lost(d);}
                public void onError(CameraDevice d,int code){lost(d);}
                private void lost(CameraDevice d){
                    if(token!=generation){d.close();return;}
                    close();d.close();ui.message("镜头已断开，请返回后重试。");ui.refresh();
                }
            },null);
        }catch(Exception e){opening=false;ui.message("相机暂时无法打开，请检查权限后重试。");ui.refresh();}
    }
    private void endSession(){
        ++sessionToken;ready=false;request=null;
        if(session!=null){session.close();session=null;}
    }
    private void configure(boolean film){
        endSession();
        final int token=sessionToken;
        try{
            ArrayList<Surface> surfaces=new ArrayList<>();surfaces.add(preview);
            if(film)surfaces.add(recorder.getSurface());
            CaptureRequest.Builder builder=camera.createCaptureRequest(film?CameraDevice.TEMPLATE_RECORD:CameraDevice.TEMPLATE_PREVIEW);
            for(Surface surface:surfaces)builder.addTarget(surface);
            int[] modes=characteristics.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
            if(modes!=null)for(int mode:modes)if(mode==CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)builder.set(CaptureRequest.CONTROL_AF_MODE,mode);
            camera.createCaptureSession(surfaces,new CameraCaptureSession.StateCallback(){
                public void onConfigured(CameraCaptureSession s){
                    if(token!=sessionToken){s.close();return;}
                    session=s;request=builder;
                    try{applyZoom();if(film){recorder.start();recording=true;ui.message("录制中");}
                        ready=true;ui.refresh();
                    }catch(Exception e){failed();}
                }
                public void onConfigureFailed(CameraCaptureSession s){s.close();if(token==sessionToken)failed();}
                private void failed(){configurationFailed(film);}
            },null);
        }catch(Exception e){configurationFailed(film);}
        ui.refresh();
    }
    private void configurationFailed(boolean film){
        endSession();discardRecorder();
        ui.message(film?"未能开始录制，可换一个画质重试。":"预览未就绪，请返回后重试。");
        if(film && camera!=null && active)configure(false);
        ui.refresh();
    }
    void setZoom(float ratio){
        zoom=Math.max(1,Math.min(maxZoom,ratio));
        try{if(session!=null && request!=null)applyZoom();}
        catch(Exception e){ui.message("当前镜头暂时无法调节变焦。");}
        ui.refresh();
    }
    private void applyZoom() throws CameraAccessException {
        Rect full=characteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
        if(full!=null){
            int dx=(int)((full.width()-full.width()/zoom)/2);
            int dy=(int)((full.height()-full.height()/zoom)/2);
            request.set(CaptureRequest.SCALER_CROP_REGION,new Rect(full.left+dx,full.top+dy,full.right-dx,full.bottom-dy));
        }
        session.setRepeatingRequest(request.build(),null,null);
    }
    void record(){
        if(!ready||camera==null||recorder!=null)return;
        try{
            Format f=formats.get(quality);
            ContentValues values=new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME,"薯角口播-"+System.currentTimeMillis()+".mp4");
            values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
            values.put(MediaStore.Video.Media.RELATIVE_PATH,"Movies/薯角提词器");
            values.put(MediaStore.Video.Media.IS_PENDING,1);
            pending=ctx.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values);
            output=ctx.getContentResolver().openFileDescriptor(pending,"rw");
            recorder=new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioSamplingRate(44100);recorder.setAudioEncodingBitRate(128000);
            recorder.setVideoSize(f.width,f.height);recorder.setVideoFrameRate(Math.min(30,f.fps));recorder.setVideoEncodingBitRate(f.bitrate);
            recorder.setOrientationHint(angle());recorder.setOutputFile(output.getFileDescriptor());
            recorder.setOnErrorListener((r,a,b)->{if(recorder==r){if(recording)finish(true);else configurationFailed(true);}});
            recorder.prepare();ui.message("正在准备录制…");configure(true);
        }catch(Exception e){discardRecorder();ui.message("无法录制，请检查相机、麦克风和可用存储空间。");ui.refresh();}
    }
    void finish(boolean resume){
        if(!recording)return;
        boolean saved=false;
        try{
            recorder.stop();
            ContentValues values=new ContentValues();values.put(MediaStore.Video.Media.IS_PENDING,0);
            saved=ctx.getContentResolver().update(pending,values,null,null)>0;
            if(saved)pending=null;
        }catch(RuntimeException ignored){}
        endSession();discardRecorder();
        ui.message(saved?"视频已存到相册 · 薯角提词器":"本段未保存，录制时间可能太短。");
        if(resume && active && camera!=null)configure(false);
        ui.refresh();
    }
    private void discardRecorder(){
        recording=false;
        if(recorder!=null){recorder.release();recorder=null;}
        if(output!=null){try{output.close();}catch(Exception ignored){}output=null;}
        if(pending!=null){try{ctx.getContentResolver().delete(pending,null,null);}catch(RuntimeException ignored){}pending=null;}
    }
    void close(){
        ++generation;opening=false;
        if(recording)finish(false);
        endSession();discardRecorder();
        if(camera!=null){camera.close();camera=null;}
    }
}

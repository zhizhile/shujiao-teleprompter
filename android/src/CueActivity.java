package studio.shujiao.cue;

import android.app.Activity;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.widget.*;

public class CueActivity extends Activity {
    SharedPreferences prefs;
    EditText draft;
    TextView note;
    PromptPreview preview;
    SeekBar widthBar,heightBar,speedBar;
    final SharedPreferences.OnSharedPreferenceChangeListener speedChanged=(store,key)->{
        if("speed".equals(key))speedBar.setProgress(store.getInt("speed",28)-6);
    };
    Button launch;
    Typeface type;
    boolean awaitingPermission;

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    TextView text(String title, int size) {
        TextView t = new TextView(this);
        t.setText(title); t.setTextSize(size); t.setTextColor(0xff49332c); t.setTypeface(type);
        return t;
    }
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("cue", MODE_PRIVATE);
        type = Typeface.createFromAsset(getAssets(),"cue.ttf");
        awaitingPermission = state != null && state.getBoolean("permission");
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xfffff9ea);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(1); body.setPadding(dp(20),dp(20),dp(20),dp(18));
        scroll.addView(body);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(1);
        preview = new PromptPreview(this,type,prefs,(width,height)->{
            widthBar.setProgress(width-48);heightBar.setProgress(height-100);
        });
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        page.addView(preview,new LinearLayout.LayoutParams(-1,Math.min(dp(240),screenHeight/3)));
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(page);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ImageView avatar = new ImageView(this); avatar.setImageResource(R.drawable.shujiao);
        header.addView(avatar,new LinearLayout.LayoutParams(dp(62),dp(62)));
        header.addView(text("  薯角提词器",32)); body.addView(header);
        body.addView(text("我的口播稿",20));
        draft = new EditText(this); draft.setTypeface(type); draft.setMinLines(4); draft.setMaxLines(8);
        draft.setText(prefs.getString("draft","大家好，今天想跟你分享一件小事。"));
        body.addView(draft);
        preview.setScript(draft.getText().toString());
        draft.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){preview.setScript(s.toString());}
            public void afterTextChanged(android.text.Editable e){}
        });
        slider(body,"文字大小","size",18,56,30);
        speedBar=slider(body,"滚动速度","speed",6,100,28);
        slider(body,"底板不透明度","opacity",35,100,87);
        widthBar=slider(body,"窗口宽度（屏宽百分比）","width",48,96,80);
        heightBar=slider(body,"窗口高度（dp）","height",100,380,210);
        Button film=new Button(this);film.setText("直接拍口播");film.setTypeface(type);
        film.setTextColor(-1);film.setBackgroundTintList(ColorStateList.valueOf(0xffa84338));
        body.addView(film,3);film.setOnClickListener(v->{
            if(!saveScript())return;
            stopService(new Intent(this,PromptService.class));
            startActivity(new Intent(this,FilmActivity.class));
        });
        launch = new Button(this); launch.setText("开启悬浮提词"); launch.setTypeface(type);
        body.addView(launch); launch.setOnClickListener(v -> activate());
        Button camera = new Button(this); camera.setText("打开系统相机"); camera.setTypeface(type);
        camera.setOnClickListener(v -> {
            try { startActivity(new Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)); }
            catch (ActivityNotFoundException e) { note.setText("请回到桌面，点开手机自带的相机。"); }
        }); body.addView(camera);
        note = text("用自带相机拍摄时，先开启悬浮提词，再打开系统相机。",16);
        body.addView(note); body.setFocusableInTouchMode(true); body.requestFocus();
    }
    SeekBar slider(LinearLayout body,String title,String key,int min,int max,int initial) {
        int value = Math.max(min,Math.min(max,prefs.getInt(key,initial)));
        TextView label = text(title+"  "+value,17); body.addView(label);
        SeekBar bar = new SeekBar(this); bar.setMax(max-min); bar.setProgress(value-min); body.addView(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){
                label.setText(title+"  "+(min+p)); prefs.edit().putInt(key,min+p).apply();
                if("speed".equals(key)){if(user)preview.setPlaying(true);}
                else preview.applySettings();
            }
            public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
        });
        return bar;
    }
    boolean saveScript() {
        String script = draft.getText().toString().trim();
        if(script.isEmpty()){ draft.setError("请先写下口播稿"); return false; }
        prefs.edit().putString("draft",script).apply();
        return true;
    }
    void activate() {
        if(!saveScript())return;
        if(!Settings.canDrawOverlays(this)) {
            awaitingPermission=true;
            try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()))); }
            catch(ActivityNotFoundException e){awaitingPermission=false;note.setText("请在系统设置的悬浮窗权限中允许「薯角提词器」。");}
            return;
        }
        startForegroundService(new Intent(this,PromptService.class));
        note.setText("可切换到系统相机。稿窗上点「收起」可腾出画面调参数。");
    }
    protected void onResume(){
        super.onResume();
        speedBar.setProgress(prefs.getInt("speed",28)-6);
        prefs.registerOnSharedPreferenceChangeListener(speedChanged);
        widthBar.setProgress(prefs.getInt("width",80)-48);
        heightBar.setProgress(prefs.getInt("height",210)-100);
        preview.setActive(true);
        if(awaitingPermission){awaitingPermission=false;if(Settings.canDrawOverlays(this))activate();
            else note.setText("请为「薯角提词器」允许悬浮窗权限，再点开启。");}
    }
    protected void onPause(){prefs.unregisterOnSharedPreferenceChangeListener(speedChanged);preview.setActive(false);super.onPause();prefs.edit().putString("draft",draft.getText().toString()).apply();}
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("permission",awaitingPermission);}
}

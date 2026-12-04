package studio.shujiao.cue;

import android.content.Context;
import android.graphics.*;
import android.view.*;

final class ResizeGrip extends View {
    interface Drag { void begin(); void move(float dx,float dy); void end(); }
    private final Drag drag;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x,y;
    ResizeGrip(Context context,Drag drag){
        super(context); this.drag=drag;
        setContentDescription("拖动右下角调整宽高");
    }
    static int limit(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    @Override protected void onDraw(Canvas canvas){
        float d=getResources().getDisplayMetrics().density;
        canvas.save(); canvas.translate(getWidth()-28*d,getHeight()-28*d);canvas.scale(d,d);
        paint.setColor(0xffab4239);canvas.drawRoundRect(1,1,27,27,7,7,paint);
        paint.setColor(0xfffff7e3);paint.setStrokeWidth(2);
        canvas.drawLine(8,19,19,8,paint);canvas.drawLine(15,20,20,15,paint);canvas.restore();
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:
            x=e.getRawX();y=e.getRawY();getParent().requestDisallowInterceptTouchEvent(true);
            drag.begin();return true;
        case MotionEvent.ACTION_MOVE:
            drag.move(e.getRawX()-x,e.getRawY()-y);return true;
        case MotionEvent.ACTION_UP:
            drag.move(e.getRawX()-x,e.getRawY()-y);
        case MotionEvent.ACTION_CANCEL:
            drag.end();getParent().requestDisallowInterceptTouchEvent(false);return true;
        default:return true;
        }
    }
}

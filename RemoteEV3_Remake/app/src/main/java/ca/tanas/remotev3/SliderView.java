package ca.tanas.remotev3;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Material Design 3 styled Slider View
 */
public class SliderView extends View implements View.OnTouchListener {
    
    private Paint trackPaint;
    private Paint thumbPaint;
    private Paint indicatorPaint;
    private float position = 0f; // -1 to 1
    private boolean sticky = false;
    private boolean pressed = false;
    
    private SliderChangeListener changeListener;
    
    public interface SliderChangeListener {
        void onSliderPositionChanged(SliderView slider);
    }
    
    public SliderView(Context context) {
        this(context, null);
    }
    
    public SliderView(Context context, AttributeSet attrs) {
        super(context, attrs);
        
        trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setColor(Color.parseColor("#444444"));
        trackPaint.setStyle(Paint.Style.FILL);
        
        thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        thumbPaint.setColor(Color.parseColor("#FFB74D"));
        thumbPaint.setStyle(Paint.Style.FILL);
        thumbPaint.setShadowLayer(4f, 0f, 2f, Color.argb(80, 0, 0, 0));
        
        indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        indicatorPaint.setColor(Color.parseColor("#666666"));
        indicatorPaint.setStyle(Paint.Style.STROKE);
        indicatorPaint.setStrokeWidth(2f);
        
        setOnTouchListener(this);
    }
    
    public void setChangeListener(SliderChangeListener listener) {
        changeListener = listener;
    }
    
    public void setSticky(boolean sticky) {
        this.sticky = sticky;
    }
    
    public float getPosition() {
        return position;
    }
    
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        
        int h = getHeight();
        int w = getWidth();
        float centerY = h / 2f;
        
        // Draw track (rounded rectangle)
        RectF trackRect = new RectF(10f, centerY - 8f, w - 10f, centerY + 8f);
        canvas.drawRoundRect(trackRect, 8f, 8f, trackPaint);
        
        // Draw center marker
        canvas.drawLine(w / 2f, centerY - 12f, w / 2f, centerY + 12f, indicatorPaint);
        
        // Calculate thumb position
        float thumbX = w / 2f + position * (w / 2f - 30f);
        
        // Draw thumb (circle with Material Design style)
        canvas.drawCircle(thumbX, centerY, 14f, thumbPaint);
        
        // Draw inner circle for depth
        Paint innerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerPaint.setColor(Color.parseColor("#FFDAB8"));
        canvas.drawCircle(thumbX, centerY, 8f, innerPaint);
    }
    
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        int w = getWidth();
        
        if (event.getAction() == MotionEvent.ACTION_UP) {
            pressed = false;
            if (!sticky) {
                // Return to center when released if not sticky
                position = 0f;
                if (changeListener != null) {
                    changeListener.onSliderPositionChanged(this);
                }
                invalidate();
            }
        } else {
            pressed = true;
            float x = event.getX();
            
            // Calculate position (-1 to 1)
            position = (x - w / 2f) / (w / 2f - 30f);
            position = Math.max(-1f, Math.min(1f, position));
            
            if (changeListener != null) {
                changeListener.onSliderPositionChanged(this);
            }
            invalidate();
        }
        
        return true;
    }
}

package ca.tanas.remotev3;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Custom Controller View with Material Design 3 styling
 * Supports multiple control modes: Tank, Car, Joystick, Gyroscope
 */
public class ControllerView extends View implements View.OnTouchListener {
    
    public enum ControlMode {
        TANK,      // Independent left/right control
        CAR,       // Steering + throttle
        JOYSTICK,  // Single point control
        GYRO       // Gyroscope-based (handled by parent)
    }
    
    private int width;
    private int height;
    private Paint axisPaint;
    private Paint pointerPaint;
    private Paint centerPaint;
    private float currentX;
    private float currentY;
    private float targetX;
    private float targetY;
    private boolean pressed;
    private ControlMode mode = ControlMode.TANK;
    
    private float leftPower;
    private float rightPower;
    private PowerChangeListener powerChangeListener;
    
    public interface PowerChangeListener {
        void onPowerChanged(float leftPower, float rightPower);
    }
    
    public ControllerView(Context context) {
        this(context, null);
    }
    
    public ControllerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        
        // Material Design 3 styled paints
        axisPaint = new Paint();
        axisPaint.setColor(Color.parseColor("#666666"));
        axisPaint.setStrokeWidth(2f);
        axisPaint.setAlpha(100);
        
        pointerPaint = new Paint();
        pointerPaint.setColor(Color.parseColor("#FFB74D"));
        pointerPaint.setFlags(Paint.ANTI_ALIAS_FLAG);
        pointerPaint.setShadowLayer(8f, 0f, 4f, Color.argb(100, 0, 0, 0));
        
        centerPaint = new Paint();
        centerPaint.setColor(Color.parseColor("#444444"));
        centerPaint.setFlags(Paint.ANTI_ALIAS_FLAG);
        centerPaint.setStyle(Paint.Style.STROKE);
        centerPaint.setStrokeWidth(2f);
        centerPaint.setAlpha(80);
        
        setOnTouchListener(this);
        
        currentX = 0;
        currentY = 0;
        targetX = 0;
        targetY = 0;
    }
    
    public void setControlMode(ControlMode mode) {
        this.mode = mode;
        resetPosition();
    }
    
    public void setPowerChangeListener(PowerChangeListener listener) {
        powerChangeListener = listener;
    }
    
    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        width = w;
        height = h;
        resetPosition();
    }
    
    private void resetPosition() {
        currentX = width / 2f;
        currentY = height / 2f;
        targetX = currentX;
        targetY = currentY;
        calculatePower();
        invalidate();
    }
    
    @Override
    public void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        
        // Draw background circle
        float radius = Math.min(width, height) / 2f - 20f;
        canvas.drawCircle(width / 2f, height / 2f, radius, centerPaint);
        
        // Draw crosshair axes
        canvas.drawLine(0, height / 2f, width, height / 2f, axisPaint);
        canvas.drawLine(width / 2f, 0, width / 2f, height, axisPaint);
        
        // Draw outer boundary
        canvas.drawCircle(width / 2f, height / 2f, radius, axisPaint);
        
        // Draw pointer based on mode
        float pointerRadius = (width + height) / 50f;
        
        if (mode == ControlMode.JOYSTICK) {
            // Single joystick style
            canvas.drawCircle(currentX, currentY, pointerRadius * 1.5f, pointerPaint);
        } else {
            // Dual control visualization
            // Left side indicator
            float leftX = width / 4f;
            float leftY = height / 2f + (currentY - height / 2f);
            canvas.drawCircle(leftX, leftY, pointerRadius, pointerPaint);
            
            // Right side indicator
            float rightX = width * 3f / 4f;
            float rightY = height / 2f + (currentY - height / 2f);
            canvas.drawCircle(rightX, rightY, pointerRadius, pointerPaint);
        }
    }
    
    @Override
    public boolean onTouch(View v, MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        
        if (event.getAction() == MotionEvent.ACTION_UP) {
            pressed = false;
            resetPosition();
        } else {
            pressed = true;
            
            // Clamp to circular boundary
            float dx = x - width / 2f;
            float dy = y - height / 2f;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            float maxRadius = Math.min(width, height) / 2f - 30f;
            
            if (distance > maxRadius) {
                float scale = maxRadius / distance;
                x = width / 2f + dx * scale;
                y = height / 2f + dy * scale;
            }
            
            targetX = x;
            targetY = y;
            
            // Smooth animation
            animateToTarget();
        }
        
        return true;
    }
    
    private void animateToTarget() {
        // Simple lerp for smooth movement
        currentX = currentX + (targetX - currentX) * 0.3f;
        currentY = currentY + (targetY - currentY) * 0.3f;
        
        calculatePower();
        invalidate();
        
        // Continue animation if not at target
        if (Math.abs(targetX - currentX) > 1f || Math.abs(targetY - currentY) > 1f) {
            postDelayed(this::animateToTarget, 16);
        }
    }
    
    private void calculatePower() {
        float normalizedX = (currentX - width / 2f) / (width / 2f);
        float normalizedY = (currentY - height / 2f) / (height / 2f);
        
        switch (mode) {
            case TANK:
                // Tank mode: X controls turn, Y controls speed
                leftPower = -normalizedY - normalizedX * 0.5f;
                rightPower = -normalizedY + normalizedX * 0.5f;
                break;
                
            case CAR:
                // Car mode: Y is throttle, X is steering differential
                float throttle = -normalizedY;
                float steer = normalizedX;
                leftPower = throttle - steer * 0.3f;
                rightPower = throttle + steer * 0.3f;
                break;
                
            case JOYSTICK:
                // Joystick mode: Direct mapping
                leftPower = -normalizedY - normalizedX * 0.5f;
                rightPower = -normalizedY + normalizedX * 0.5f;
                break;
                
            default:
                leftPower = 0;
                rightPower = 0;
        }
        
        // Clamp values to [-1, 1]
        leftPower = Math.max(-1f, Math.min(1f, leftPower));
        rightPower = Math.max(-1f, Math.min(1f, rightPower));
        
        if (powerChangeListener != null) {
            powerChangeListener.onPowerChanged(leftPower, rightPower);
        }
    }
    
    public void setPowerFromGyro(float rx, float ry) {
        if (mode == ControlMode.GYRO) {
            targetX = width / 2f * (1f + rx);
            targetY = height / 2f * (1f - ry);
            animateToTarget();
        }
    }
}

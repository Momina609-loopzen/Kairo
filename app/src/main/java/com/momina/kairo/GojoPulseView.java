package com.momina.kairo;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class GojoPulseView extends View {
    private float phase = 0f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator animator;

    public GojoPulseView(Context context) {
        super(context);
        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(3600);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.parseColor("#0D0B1E"), Color.parseColor("#1B1035"), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float cx = w * 0.76f;
        float cy = h * 0.50f;
        float pulse = (float) Math.sin(phase * 2) * 10f;

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.parseColor("#44BB86FC"));
        canvas.drawCircle(cx, cy, 115f + pulse, paint);
        paint.setColor(Color.parseColor("#3300E5FF"));
        canvas.drawCircle(cx, cy, 85f - pulse * 0.6f, paint);

        float orbitR = 54f;
        float bx = cx + (float) Math.cos(phase) * orbitR;
        float by = cy + (float) Math.sin(phase) * orbitR;
        float rx = cx - (float) Math.cos(phase) * orbitR;
        float ry = cy - (float) Math.sin(phase) * orbitR;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#6600B0FF"));
        canvas.drawCircle(bx, by, 26f, paint);
        paint.setColor(Color.parseColor("#FF40C4FF"));
        canvas.drawCircle(bx, by, 12f, paint);

        paint.setColor(Color.parseColor("#66FF1744"));
        canvas.drawCircle(rx, ry, 26f, paint);
        paint.setColor(Color.parseColor("#FFFF5252"));
        canvas.drawCircle(rx, ry, 12f, paint);

        paint.setShader(new RadialGradient(cx, cy, 48f + pulse * 0.5f,
                new int[]{Color.WHITE, Color.parseColor("#D500F9"), Color.parseColor("#4A00E0"), Color.TRANSPARENT},
                new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, 48f + pulse * 0.5f, paint);
        paint.setShader(null);

        for (int i = 0; i < 14; i++) {
            float angle = phase + i * 0.45f;
            float dist = 40f + (i * 17f) % 140f;
            float px = cx + (float) Math.cos(angle) * dist;
            float py = cy + (float) Math.sin(angle * 1.3f) * (dist * 0.65f);
            paint.setColor(i % 2 == 0 ? Color.parseColor("#99BB86FC") : Color.parseColor("#8840C4FF"));
            canvas.drawCircle(px, py, (i % 3) + 2.5f, paint);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        animator.cancel();
    }
}

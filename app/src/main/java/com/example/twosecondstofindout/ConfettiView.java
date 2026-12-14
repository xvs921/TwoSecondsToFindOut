package com.example.twosecondstofindout;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/**
 * Confetti falling over the whole screen for a few seconds, for the winner at the end of a game.
 * It does not take the touches, the buttons below it can be pressed.
 */
final class ConfettiView extends View {

    private static final int COUNT = 90;
    private static final long DURATION_MS = 3500;
    private static final int[] COLORS = {0xFFD32F2F, 0xFFF8BBD0, 0xFFFFC107, 0xFF2E7D32, 0xFF1976D2, 0xFFFF7043};

    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // per piece: start position, speed (screen heights / s), sideways sway, spin, size and color
    private final float[] x = new float[COUNT];
    private final float[] y = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private final float[] sway = new float[COUNT];
    private final float[] spin = new float[COUNT];
    private final float[] size = new float[COUNT];
    private final int[] color = new int[COUNT];
    private float seconds;

    private ConfettiView(Context context) {
        super(context);
    }

    // over the content of the screen, removed when the pieces have fallen
    static void celebrate(Activity activity) {
        ConfettiView confetti = new ConfettiView(activity);
        activity.addContentView(confetti, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        confetti.start();
    }

    private void start() {
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < COUNT; i++) {
            x[i] = random.nextFloat();
            // they come in waves, not all at once
            y[i] = -random.nextFloat() * 0.8f;
            speed[i] = 0.35f + random.nextFloat() * 0.35f;
            sway[i] = random.nextFloat() * 6.3f;
            spin[i] = 180 + random.nextFloat() * 360;
            size[i] = (6 + random.nextFloat() * 6) * density;
            color[i] = COLORS[random.nextInt(COLORS.length)];
        }
        ValueAnimator animator = ValueAnimator.ofFloat(0, DURATION_MS / 1000f);
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(animation -> {
            seconds = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (getParent() instanceof ViewGroup) {
                    ((ViewGroup) getParent()).removeView(ConfettiView.this);
                }
            }
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        // the last half second they fade out
        float fade = Math.min(1f, (DURATION_MS / 1000f - seconds) / 0.5f);
        for (int i = 0; i < COUNT; i++) {
            float top = (y[i] + speed[i] * seconds) * height;
            float left = x[i] * width + (float) Math.sin(sway[i] + seconds * 3) * size[i] * 2;
            paint.setColor(color[i]);
            paint.setAlpha(Math.round(255 * fade));
            canvas.save();
            canvas.rotate(spin[i] * seconds, left, top);
            canvas.drawRect(left - size[i] / 2, top - size[i] / 4, left + size[i] / 2, top + size[i] / 4, paint);
            canvas.restore();
        }
    }
}

package com.biblepromiseshine.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;

public class ShineView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] px = new float[26], py = new float[26], pr = new float[26],
                          ps = new float[26], ph = new float[26];
    private final int[] pa = new int[26];
    private float t = 0f;
    private ValueAnimator anim;

    public ShineView(Context c, AttributeSet a) {
        super(c, a);
        Random r = new Random(7);
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < 26; i++) {
            px[i] = r.nextFloat(); py[i] = r.nextFloat();
            pr[i] = (2 + r.nextInt(5)) * d; ps[i] = 0.4f + r.nextFloat();
            ph[i] = r.nextFloat() * 6.28f; pa[i] = 50 + r.nextInt(110);
        }
        paint.setColor(0xFFFFFFFF);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(18000);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(an -> { t = (float) an.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        for (int i = 0; i < 26; i++) {
            float y = (((py[i] - t * ps[i]) % 1f) + 1f) % 1f * h;
            float x = (px[i] + 0.02f * (float) Math.sin(6.28 * t + ph[i])) * w;
            int alpha = (int) (pa[i] * (0.6 + 0.4 * Math.sin(6.28 * t * 2 + ph[i])));
            paint.setAlpha(Math.max(10, Math.min(255, alpha)));
            c.drawCircle(x, y, pr[i], paint);
        }
    }

    @Override protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }
}

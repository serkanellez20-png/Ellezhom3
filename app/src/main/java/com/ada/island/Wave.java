package com.ada.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Müzik çalarken hareket eden ses çubukları (süs amaçlı, sesi okumaz). */
final class Wave extends View {
    private final boolean moving;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    Wave(Context c, int color, boolean moving) {
        super(c);
        this.moving = moving;
        paint.setColor(color);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onDraw(Canvas c) {
        float step = getWidth() / 5f;
        paint.setStrokeWidth(step * 0.55f);
        double t = SystemClock.uptimeMillis() / 140.0;
        for (int i = 0; i < 5; i++) {
            float level = moving ? (float) (0.25 + 0.6 * Math.abs(Math.sin(t * (1 + i * 0.17) + i * 1.3))) : 0.15f;
            float half = getHeight() * level / 2f;
            float x = step * i + step / 2f;
            c.drawLine(x, getHeight() / 2f - half, x, getHeight() / 2f + half, paint);
        }
        if (moving) postInvalidateDelayed(60);
    }
}

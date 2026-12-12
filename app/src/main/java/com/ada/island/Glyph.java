package com.ada.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Küçük simgeler: oynat, duraklat, ileri, geri, ahize. */
final class Glyph extends View {
    private final String kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float scale;

    Glyph(Context c, String kind, int color, float scale) {
        super(c);
        this.kind = kind;
        this.scale = scale;
        paint.setColor(color);
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) * scale / 24f;
        c.translate((getWidth() - 24 * s) / 2f, (getHeight() - 24 * s) / 2f);
        c.scale(s, s);
        switch (kind) {
            case "play":
                triangle(c, 6, 3, 21, 12, 6, 21);
                break;
            case "pause":
                c.drawRoundRect(5, 3, 10, 21, 1.5f, 1.5f, paint);
                c.drawRoundRect(14, 3, 19, 21, 1.5f, 1.5f, paint);
                break;
            case "next":
                triangle(c, 1, 5, 12, 12, 1, 19);
                triangle(c, 12, 5, 23, 12, 12, 19);
                break;
            case "prev":
                triangle(c, 23, 5, 12, 12, 23, 19);
                triangle(c, 12, 5, 1, 12, 12, 19);
                break;
            default:
                if (kind.equals("end")) c.rotate(135, 12, 12);
                Path p = new Path();
                p.moveTo(6.6f, 10.8f);
                p.cubicTo(8, 13.6f, 10.4f, 16, 13.2f, 17.4f);
                p.lineTo(15.4f, 15.2f);
                p.quadTo(16, 14.6f, 16.8f, 15);
                p.quadTo(18.5f, 15.6f, 20, 15.6f);
                p.quadTo(21, 15.6f, 21, 16.6f);
                p.lineTo(21, 20);
                p.quadTo(21, 21, 20, 21);
                p.cubicTo(10.6f, 21, 3, 13.4f, 3, 4);
                p.quadTo(3, 3, 4, 3);
                p.lineTo(7.5f, 3);
                p.quadTo(8.5f, 3, 8.5f, 4);
                p.quadTo(8.5f, 5.8f, 9.1f, 7.5f);
                p.quadTo(9.4f, 8.2f, 8.8f, 8.9f);
                p.close();
                c.drawPath(p, paint);
        }
    }

    private void triangle(Canvas c, float x1, float y1, float x2, float y2, float x3, float y3) {
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        p.lineTo(x3, y3);
        p.close();
        c.drawPath(p, paint);
    }
}

package io.github.seemooner.kaiassistlocal;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Lightweight stroke-based Canvas icons (no R.java generation required by build.ps1). */
final class UiIcons {
    enum Kind { BRIDGE, CIRCLE, TOOLS, SETTINGS, CHEVRON, BACK, SPARK, CHAT, BATTERY, BELL, GLOBE, SHIELD, PULSE, PROXY, SUN }

    private UiIcons() {}

    static Drawable create(Kind kind, int color, int sizePx) {
        LinearIcon icon = new LinearIcon(kind, color, sizePx);
        icon.setBounds(0, 0, sizePx, sizePx);
        return icon;
    }

    private static final class LinearIcon extends Drawable {
        private final Kind kind;
        private final int size;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        LinearIcon(Kind kind, int color, int size) {
            this.kind = kind;
            this.size = size;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(Math.max(1.5f, size * 0.08f));
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            float w = b.width();
            float h = b.height();
            float sx = w / 24f;
            float sy = h / 24f;
            canvas.save();
            canvas.translate(b.left, b.top);
            switch (kind) {
                case BRIDGE:
                    canvas.drawLine(4 * sx, 10 * sy, 4 * sx, 14 * sy, paint);
                    canvas.drawLine(9 * sx, 5 * sy, 9 * sx, 19 * sy, paint);
                    canvas.drawLine(14 * sx, 8 * sy, 14 * sx, 16 * sy, paint);
                    canvas.drawLine(19 * sx, 10 * sy, 19 * sx, 14 * sy, paint);
                    break;
                case CIRCLE:
                    canvas.drawCircle(11 * sx, 11 * sy, 6.2f * Math.min(sx, sy), paint);
                    canvas.drawLine(15.6f * sx, 15.6f * sy, 20 * sx, 20 * sy, paint);
                    break;
                case TOOLS:
                    canvas.drawRoundRect(4 * sx, 4 * sy, 10.5f * sx, 10.5f * sy, 2 * sx, 2 * sy, paint);
                    canvas.drawRoundRect(13.5f * sx, 4 * sy, 20 * sx, 10.5f * sy, 2 * sx, 2 * sy, paint);
                    canvas.drawRoundRect(4 * sx, 13.5f * sx, 10.5f * sx, 20 * sy, 2 * sx, 2 * sy, paint);
                    canvas.drawRoundRect(13.5f * sx, 13.5f * sy, 20 * sx, 20 * sy, 2 * sx, 2 * sy, paint);
                    break;
                case SETTINGS:
                    canvas.drawLine(4 * sx, 7 * sy, 20 * sx, 7 * sy, paint);
                    canvas.drawCircle(9 * sx, 7 * sy, 2.1f * Math.min(sx, sy), paint);
                    canvas.drawLine(4 * sx, 17 * sy, 20 * sx, 17 * sy, paint);
                    canvas.drawCircle(15 * sx, 17 * sy, 2.1f * Math.min(sx, sy), paint);
                    break;
                case CHEVRON:
                    Path ch = new Path();
                    ch.moveTo(9 * sx, 6 * sy);
                    ch.lineTo(15 * sx, 12 * sy);
                    ch.lineTo(9 * sx, 18 * sy);
                    canvas.drawPath(ch, paint);
                    break;
                case BACK:
                    Path bk = new Path();
                    bk.moveTo(15 * sx, 5.5f * sy);
                    bk.lineTo(8.5f * sx, 12 * sy);
                    bk.lineTo(15 * sx, 18.5f * sy);
                    canvas.drawPath(bk, paint);
                    break;
                case SPARK:
                    Path sp = new Path();
                    sp.moveTo(12 * sx, 3.5f * sy);
                    sp.lineTo(14.3f * sx, 9.7f * sy);
                    sp.lineTo(20.5f * sx, 12 * sy);
                    sp.lineTo(14.3f * sx, 14.3f * sy);
                    sp.lineTo(12 * sx, 20.5f * sy);
                    sp.lineTo(9.7f * sx, 14.3f * sy);
                    sp.lineTo(3.5f * sx, 12 * sy);
                    sp.lineTo(9.7f * sx, 9.7f * sy);
                    sp.close();
                    canvas.drawPath(sp, paint);
                    break;
                case CHAT:
                    Path bubble = new Path();
                    bubble.moveTo(5 * sx, 5.5f * sy);
                    bubble.lineTo(19 * sx, 5.5f * sy);
                    bubble.quadTo(20.5f * sx, 5.5f * sy, 20.5f * sx, 7 * sy);
                    bubble.lineTo(20.5f * sx, 15 * sy);
                    bubble.quadTo(20.5f * sx, 16.5f * sy, 19 * sx, 16.5f * sy);
                    bubble.lineTo(10.5f * sx, 16.5f * sy);
                    bubble.lineTo(6.5f * sx, 20 * sy);
                    bubble.lineTo(6.5f * sx, 16.5f * sy);
                    bubble.lineTo(5 * sx, 16.5f * sy);
                    bubble.quadTo(3.5f * sx, 16.5f * sy, 3.5f * sx, 15 * sy);
                    bubble.lineTo(3.5f * sx, 7 * sy);
                    bubble.quadTo(3.5f * sx, 5.5f * sy, 5 * sx, 5.5f * sy);
                    canvas.drawPath(bubble, paint);
                    break;
                case BATTERY:
                    canvas.drawRoundRect(3.5f * sx, 7.5f * sy, 18.5f * sx, 16.5f * sy, 2 * sx, 2 * sy, paint);
                    canvas.drawLine(20.5f * sx, 10.3f * sy, 20.5f * sx, 13.7f * sy, paint);
                    canvas.drawLine(7.5f * sx, 10.5f * sy, 7.5f * sx, 13.5f * sy, paint);
                    canvas.drawLine(11 * sx, 10.5f * sy, 11 * sx, 13.5f * sy, paint);
                    break;
                case BELL:
                    Path bl = new Path();
                    bl.moveTo(6.5f * sx, 15.5f * sy);
                    bl.lineTo(6.5f * sx, 10.5f * sy);
                    bl.cubicTo(6.5f * sx, 6.8f * sy, 9 * sx, 4.5f * sy, 12 * sx, 4.5f * sy);
                    bl.cubicTo(15 * sx, 4.5f * sy, 17.5f * sx, 6.8f * sy, 17.5f * sx, 10.5f * sy);
                    bl.lineTo(17.5f * sx, 15.5f * sy);
                    bl.lineTo(19.5f * sx, 17.5f * sy);
                    bl.lineTo(4.5f * sx, 17.5f * sy);
                    bl.close();
                    canvas.drawPath(bl, paint);
                    canvas.drawLine(10.2f * sx, 20 * sy, 13.8f * sx, 20 * sy, paint);
                    break;
                case GLOBE:
                    canvas.drawCircle(12 * sx, 12 * sy, 8.2f * Math.min(sx, sy), paint);
                    canvas.drawLine(3.8f * sx, 12 * sy, 20.2f * sx, 12 * sy, paint);
                    canvas.drawOval(8.4f * sx, 3.8f * sy, 15.6f * sx, 20.2f * sy, paint);
                    break;
                case SHIELD:
                    Path sh = new Path();
                    sh.moveTo(12 * sx, 3.5f * sy);
                    sh.lineTo(19 * sx, 6.5f * sy);
                    sh.lineTo(19 * sx, 12 * sy);
                    sh.cubicTo(19 * sx, 16.5f * sy, 15.7f * sx, 19.6f * sy, 12 * sx, 21 * sy);
                    sh.cubicTo(8.3f * sx, 19.6f * sy, 5 * sx, 16.5f * sy, 5 * sx, 12 * sy);
                    sh.lineTo(5 * sx, 6.5f * sy);
                    sh.close();
                    canvas.drawPath(sh, paint);
                    break;
                case PULSE:
                    Path pl = new Path();
                    pl.moveTo(3.5f * sx, 12.5f * sy);
                    pl.lineTo(7.5f * sx, 12.5f * sy);
                    pl.lineTo(10 * sx, 6.5f * sy);
                    pl.lineTo(13.8f * sx, 17.5f * sy);
                    pl.lineTo(16.5f * sx, 12.5f * sy);
                    pl.lineTo(20.5f * sx, 12.5f * sy);
                    canvas.drawPath(pl, paint);
                    break;
                case PROXY:
                    canvas.drawCircle(6.5f * sx, 7 * sy, 2.2f * Math.min(sx, sy), paint);
                    canvas.drawCircle(17.5f * sx, 7 * sy, 2.2f * Math.min(sx, sy), paint);
                    canvas.drawCircle(12 * sx, 17.5f * sy, 2.2f * Math.min(sx, sy), paint);
                    canvas.drawLine(8.7f * sx, 7 * sy, 15.3f * sx, 7 * sy, paint);
                    canvas.drawLine(7.6f * sx, 8.9f * sy, 10.9f * sx, 15.6f * sy, paint);
                    canvas.drawLine(16.4f * sx, 8.9f * sy, 13.1f * sx, 15.6f * sy, paint);
                    break;
                case SUN:
                    canvas.drawCircle(12 * sx, 12 * sy, 4 * Math.min(sx, sy), paint);
                    canvas.drawLine(12 * sx, 3.5f * sy, 12 * sx, 6 * sy, paint);
                    canvas.drawLine(12 * sx, 18 * sy, 12 * sx, 20.5f * sy, paint);
                    canvas.drawLine(3.5f * sx, 12 * sy, 6 * sy, 12 * sy, paint);
                    canvas.drawLine(18 * sx, 12 * sy, 20.5f * sx, 12 * sy, paint);
                    break;
            }
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { paint.setColorFilter(colorFilter); }
        @SuppressWarnings("deprecation")
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}

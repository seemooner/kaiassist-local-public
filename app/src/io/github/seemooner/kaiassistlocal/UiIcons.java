package io.github.seemooner.kaiassistlocal;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Lightweight stroke-based Canvas icons (no R.java generation required by build.ps1). */
final class UiIcons {
    enum Kind { BRIDGE, CIRCLE, PHOTO, TOOLS, SETTINGS, CHEVRON }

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
                case PHOTO:
                    canvas.drawRoundRect(3.5f * sx, 5 * sy, 20.5f * sx, 19 * sy, 2.5f * sx, 2.5f * sy, paint);
                    canvas.drawCircle(9 * sx, 10 * sy, 1.5f * Math.min(sx, sy), paint);
                    Path mountain = new Path();
                    mountain.moveTo(5.5f * sx, 17 * sy);
                    mountain.lineTo(10.5f * sx, 12.5f * sy);
                    mountain.lineTo(14 * sx, 15.5f * sy);
                    mountain.lineTo(16.5f * sx, 13.5f * sy);
                    mountain.lineTo(19 * sx, 17 * sy);
                    canvas.drawPath(mountain, paint);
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
            }
            canvas.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { paint.setColorFilter(colorFilter); }
        @SuppressWarnings("deprecation")
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}

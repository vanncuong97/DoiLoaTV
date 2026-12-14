package vn.cuong.doiloa;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** The card supplies the background. All scene coordinates use a 386 × 163 artboard. */
final class SoundScene extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path path = new Path();
    private int output = -1;

    SoundScene(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    void select(int target) {
        if (target != output) {
            output = target;
            invalidate();
        }
    }

    private Paint fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(color);
        return paint;
    }

    private Paint stroke(int color, float thickness) {
        fill(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(thickness);
        return paint;
    }

    private Paint gradient(float x, float y, float endX, float endY, int... colors) {
        fill(0xffffffff);
        paint.setShader(new LinearGradient(x, y, endX, endY, colors, null, Shader.TileMode.CLAMP));
        return paint;
    }

    private Paint radial(float x, float y, float radius, int... colors) {
        fill(0xffffffff);
        paint.setShader(new RadialGradient(x, y, radius, colors, null, Shader.TileMode.CLAMP));
        return paint;
    }

    private void glow(Canvas canvas, float x, float y, float rx, float ry, int color) {
        int saved = canvas.save();
        canvas.translate(x, y);
        canvas.scale(rx, ry);
        canvas.drawCircle(0, 0, 1, radial(0, 0, 1, color, color & 0xffffff));
        canvas.restoreToCount(saved);
    }

    @Override protected void onDraw(Canvas canvas) {
        int saved = canvas.save();
        float scale = Math.min(getWidth() / 386f, getHeight() / 163f);
        canvas.translate((getWidth() - 386 * scale) / 2, (getHeight() - 163 * scale) / 2);
        canvas.scale(scale, scale);

        boolean tv = output == Protocol.TV;
        boolean optical = output == Protocol.OPTICAL;
        glow(canvas, 193, 132, 193, 31, 0xb2071020);
        glow(canvas, 193, 76, 182, 82, tv ? 0x703bdccb : 0x3125658e);
        glow(canvas, 193, 144, 149, 11, 0xc6030915);
        television(canvas, tv);
        loudspeaker(canvas, optical);
        canvas.translate(386, 0);
        canvas.scale(-1, 1);
        loudspeaker(canvas, optical);
        canvas.restoreToCount(saved);
    }

    private void television(Canvas canvas, boolean active) {
        for (int direction = -1; direction <= 1; direction += 2) {
            float hinge = 193 + direction * 68;
            float foot = hinge + direction * 14;
            canvas.drawLine(hinge, 134, foot, 144, stroke(0xff06101b, 3.5f));
            canvas.drawLine(hinge, 133, foot, 143, stroke(0xff8299ad, 1.3f));
        }
        canvas.drawRoundRect(82, 9, 304, 137, 4, 4,
                gradient(82, 9, 300, 137, 0xff9babb7, 0xff223044, 0xff597489, 0xff17243a));
        canvas.drawRoundRect(83, 10, 303, 136, 3, 3, fill(0xff050d18));
        landscape(canvas);
        if (active) {
            glow(canvas, 193, 137, 112, 19, 0x7d3deaca);
            canvas.drawRoundRect(145, 134, 241, 135.6f, 1, 1,
                    gradient(145, 134, 241, 134, 0x004aecd3, 0xffb5ffea, 0x004aecd3));
            canvas.drawArc(163, 127, 223, 146, 48, 84, false, stroke(Glyph.MINT, 1.8f));
            canvas.drawArc(151, 124, 235, 153, 44, 92, false, stroke(0x9154e5db, 1.6f));
        } else {
            canvas.drawRoundRect(188, 134, 198, 135, .5f, .5f, fill(0xff72849a));
        }
    }

    private void landscape(Canvas canvas) {
        int saved = canvas.save();
        path.reset();
        path.addRoundRect(85, 12, 301, 133, 2, 2, Path.Direction.CW);
        canvas.clipPath(path);

        // Alpine sunset, with a warm band of light just above the lake.
        canvas.drawRect(85, 12, 301, 88,
                gradient(0, 12, 0, 88, 0xff467fb6, 0xff87cfdb, 0xffffdaae));
        glow(canvas, 222, 71, 82, 57, 0xf3ffc19a);
        canvas.drawCircle(222, 59, 15.5f, fill(0xfffff2cd));
        path.reset();
        path.moveTo(85, 81);
        path.lineTo(118, 61);
        path.lineTo(159, 72);
        path.lineTo(181, 60);
        path.lineTo(193, 68);
        path.lineTo(201, 65);
        path.lineTo(222, 76);
        path.lineTo(251, 60);
        path.lineTo(264, 64);
        path.lineTo(301, 47);
        path.lineTo(301, 91);
        path.lineTo(85, 91);
        canvas.drawPath(path, gradient(0, 55, 0, 86, 0xff71699b, 0xffae9db3));

        // The lit ridgeline and its shaded face meet at the left summit.
        path.reset();
        path.moveTo(85, 46);
        path.lineTo(106, 59);
        path.lineTo(122, 49);
        path.lineTo(129, 51);
        path.lineTo(149, 31);
        path.lineTo(164, 49);
        path.lineTo(172, 51);
        path.lineTo(190, 70);
        path.lineTo(219, 88);
        path.lineTo(85, 88);
        canvas.drawPath(path, gradient(149, 31, 135, 92, 0xff243b70, 0xff4f7998));
        path.reset();
        path.moveTo(149, 31);
        path.lineTo(164, 49);
        path.lineTo(172, 51);
        path.lineTo(190, 70);
        path.lineTo(168, 58);
        path.lineTo(160, 48);
        path.lineTo(161, 53);
        path.lineTo(149, 41);
        path.lineTo(140, 47);
        path.lineTo(143, 41);
        path.lineTo(132, 48);
        canvas.drawPath(path, gradient(149, 31, 170, 66, 0xfffff4db, 0xffe6b1a4, 0xff8c82a7));

        canvas.drawRect(85, 87, 301, 133,
                gradient(0, 87, 0, 133, 0xffb6dfe2, 0xff57abbf, 0xff286585));
        glow(canvas, 222, 87, 38, 55, 0xe1ffc8a4);
        for (int i = 0; i < 11; i++) {
            float y = 89 + i * 2.5f;
            float center = 220 + i * 7 % 5;
            float half = 3 + i * 5 % 9;
            canvas.drawLine(center - half, y, center + half, y,
                    stroke(i < 5 ? 0xd8fff2c6 : 0x88ffe6ca, .9f));
        }

        path.reset();
        path.moveTo(301, 50);
        path.lineTo(285, 59);
        path.lineTo(271, 61);
        path.lineTo(257, 75);
        path.lineTo(231, 87);
        path.lineTo(301, 87);
        canvas.drawPath(path, gradient(301, 55, 240, 91, 0xff1d3d60, 0xff526b8a));
        path.reset();
        path.moveTo(85, 56);
        path.cubicTo(124, 59, 139, 78, 173, 82);
        path.lineTo(198, 88);
        path.lineTo(85, 88);
        canvas.drawPath(path, gradient(95, 60, 180, 88, 0xff123254, 0xff2c6177));
        path.reset();
        path.moveTo(301, 73);
        path.cubicTo(277, 75, 270, 85, 248, 91);
        path.lineTo(301, 93);
        canvas.drawPath(path, fill(0xff183b56));

        // Close shoreline and a small stand of evergreens frame the reflection.
        path.reset();
        path.moveTo(85, 79);
        path.cubicTo(105, 92, 140, 86, 158, 99);
        path.lineTo(102, 101);
        path.lineTo(85, 106);
        canvas.drawPath(path, fill(0xff10384d));
        path.reset();
        path.moveTo(85, 109);
        path.cubicTo(111, 114, 125, 131, 176, 134);
        path.lineTo(85, 134);
        path.moveTo(301, 101);
        path.cubicTo(272, 116, 245, 114, 214, 134);
        path.lineTo(301, 134);
        canvas.drawPath(path, fill(0xff0c283e));
        pine(canvas, 91, 119, 40);
        pine(canvas, 99, 120, 25);
        pine(canvas, 108, 127, 30);
        pine(canvas, 270, 123, 23);
        pine(canvas, 280, 119, 37);
        pine(canvas, 291, 116, 47);
        pine(canvas, 300, 114, 30);
        canvas.restoreToCount(saved);
    }

    private void pine(Canvas canvas, float x, float base, float height) {
        path.reset();
        for (int i = 0; i < 4; i++) {
            float y = base - height + height * i * .21f;
            float halfWidth = height * (.065f + i * .025f);
            path.moveTo(x, y);
            path.lineTo(x - halfWidth, y + height * .39f);
            path.lineTo(x + halfWidth, y + height * .39f);
        }
        canvas.drawPath(path, fill(0xff092438));
    }

    private void loudspeaker(Canvas canvas, boolean active) {
        glow(canvas, 51, 146, 37, 7, 0xe3040715);
        if (active) glow(canvas, 51, 91, 51, 70, 0x97845eff);
        canvas.drawRoundRect(28, 51, 75, 146, 5, 5,
                gradient(28, 51, 39, 55, 0xff556784, 0xff151f33));
        canvas.drawRoundRect(32, 51, 75, 146, 4, 4,
                gradient(32, 51, 72, 142, active ? 0xffc2adff : 0xff74889b, 0xff24344a, 0xff425169));
        canvas.drawRoundRect(33, 52, 74, 145, 3.5f, 3.5f,
                gradient(32, 51, 70, 146, 0xff2b3950, 0xff101b2e, 0xff19273c));
        driver(canvas, 72, 10, active);
        driver(canvas, 110, 18, active);
        canvas.drawCircle(53.5f, 137, 1.4f, fill(active ? 0xffedddff : 0xff445470));
        if (active) {
            glow(canvas, 53, 138, 14, 7, 0x829a72ff);
            glow(canvas, 52, 146, 34, 9, 0x898e72ff);
            canvas.drawArc(17, 81, 53, 119, 142, 76, false, stroke(Glyph.PURPLE, 2));
            canvas.drawArc(9, 73, 61, 127, 140, 80, false, stroke(0xb9a090ff, 1.8f));
        }
    }

    private void driver(Canvas canvas, float y, float radius, boolean active) {
        float x = 53.5f;
        int rim = active ? 0xffc7b7ff : 0xff52617b;
        if (active) glow(canvas, x, y, radius * 1.6f, radius * 1.6f, 0x906e57ec);
        canvas.drawCircle(x, y, radius, gradient(x, y - radius, x, y + radius, rim, 0xff101527, rim));
        canvas.drawCircle(x, y, radius - 1, fill(0xff090f1d));
        canvas.drawCircle(x, y, radius * .86f,
                radial(x, y, radius * .87f, 0xff121827, 0xff19233a,
                        active ? 0xff614d9a : 0xff303e56, 0xff13182a));
        canvas.drawCircle(x, y, radius * .77f, stroke(active ? Glyph.PURPLE : 0xff405269, .9f));
        canvas.drawCircle(x, y, radius * .38f,
                gradient(x - radius * .2f, y - radius * .4f, x, y + radius * .35f,
                        active ? 0xffad9ceb : 0xff6b7c91, 0xff202a3e, 0xff090f1b));
    }
}

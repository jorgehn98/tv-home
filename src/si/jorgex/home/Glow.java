package si.jorgex.home;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import java.nio.ByteBuffer;
import java.util.Random;

/** A dark room lit by the colour of the selected app. The light is worked out once, as a mask; changing its colour is
 *  painting that one picture again, which is all this television can do on every frame. */
final class Glow extends View {
    private static final int WIDE = 960, HIGH = 540;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Bitmap light = light();
    private final Rect area = new Rect();
    private ValueAnimator change;

    Glow(Context context) {
        super(context);
        paint.setColor(0xFF46506E);
    }

    void to(int next) {
        if (change != null) change.cancel();
        change = ValueAnimator.ofObject(new ArgbEvaluator(), paint.getColor(), next).setDuration(1600);
        change.setInterpolator(Home.EASE);
        change.addUpdateListener(step -> { paint.setColor((int) step.getAnimatedValue()); invalidate(); });
        change.start();
    }

    @Override public boolean isOpaque() {
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(Home.ROOM);
        area.set(0, 0, getWidth(), getHeight());
        canvas.drawBitmap(light, null, area, paint);
    }

    /** Two lamps: the main one above on the right, a faint one below on the left. A little noise hides the steps between tones. */
    private static Bitmap light() {
        byte[] mask = new byte[WIDE * HIGH];
        Random random = new Random(7);
        for (int y = 0, i = 0; y < HIGH; y++) for (int x = 0; x < WIDE; x++, i++) {
            float value = 118 * lamp(x - WIDE * 0.80f, y + HIGH * 0.10f, WIDE * 0.80f)
                    + 44 * lamp(x - WIDE * 0.05f, y - HIGH * 1.15f, WIDE * 0.55f);
            mask[i] = (byte) Math.max(0, Math.round(value + (random.nextFloat() - 0.5f) * 4f));
        }
        Bitmap bitmap = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ALPHA_8);
        bitmap.copyPixelsFromBuffer(ByteBuffer.wrap(mask));
        return bitmap;
    }

    private static float lamp(float x, float y, float radius) {
        float left = 1f - (x * x + y * y) / (radius * radius);
        return left <= 0 ? 0 : left * left * left;
    }
}

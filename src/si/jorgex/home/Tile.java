package si.jorgex.home;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;

/** An app or an input: its picture, its name and a bar that fills with its colour when it is selected. */
final class Tile extends View {
    static final int EDGE = 24;
    private static final ArgbEvaluator MIX = new ArgbEvaluator();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), words = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint picture;
    private final Bitmap art;
    private final Drawable symbol;
    private final String label;
    private final float unit;
    final int color;
    private float grown;
    private ValueAnimator growth;

    Tile(Context context, float unit, String label, Bitmap art, Drawable symbol, Typeface font) {
        super(context);
        this.unit = unit;
        this.symbol = symbol;
        this.art = art;
        words.setTypeface(font);
        words.setTextSize(30 * unit);
        words.setTextAlign(Paint.Align.CENTER);
        this.label = android.text.TextUtils.ellipsize(label, new android.text.TextPaint(words), (art == null ? 264 : art.getWidth() / unit) * unit,
                android.text.TextUtils.TruncateAt.END).toString();
        color = art == null ? 0xFF46A3AE : strongest(art);
        picture = art == null ? null : new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (art != null) picture.setShader(new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        setContentDescription(label);
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false); // the bar and the pill already say it
    }

    void select(boolean on) {
        if (growth != null) growth.cancel();
        growth = ValueAnimator.ofFloat(grown, on ? 1f : 0f).setDuration(on ? 520 : 260);
        growth.setInterpolator(Home.EASE);
        growth.addUpdateListener(step -> { grown = (float) step.getAnimatedValue(); invalidate(); });
        growth.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        float width = getWidth(), height = getHeight(), left = EDGE * unit, wide = width - left * 2;
        fill.setColor(Home.PILL);
        fill.setAlpha(Math.round(Color.alpha(Home.PILL) * grown));
        canvas.drawRoundRect(0, 0, width, height, 28 * unit, 28 * unit, fill);

        if (picture != null) {
            picture.setAlpha(Math.round(255 * (0.78f + 0.22f * grown)));
            canvas.save();
            canvas.translate(left, left);
            canvas.drawRoundRect(0, 0, art.getWidth(), art.getHeight(), 14 * unit, 14 * unit, picture);
            canvas.restore();
        }
        int ink = (int) MIX.evaluate(grown, Home.SOFT, Home.TEXT);
        if (symbol != null) {
            float side = 54 * unit, middle = (height - 86 * unit) / 2 + 6 * unit;
            symbol.setBounds(Math.round((width - side) / 2), Math.round(middle - side / 2), Math.round((width + side) / 2), Math.round(middle + side / 2));
            symbol.setTint(ink);
            symbol.draw(canvas);
        }
        words.setColor(ink);
        canvas.drawText(label, width / 2, height - 54 * unit, words);

        float bar = height - 30 * unit, thick = 8 * unit;
        fill.setColor(Home.PILL);
        canvas.drawRoundRect(left, bar, left + wide, bar + thick, thick / 2, thick / 2, fill);
        if (grown > 0.02f) {
            fill.setColor(color);
            canvas.drawRoundRect(left, bar, left + Math.max(thick, wide * grown), bar + thick, thick / 2, thick / 2, fill);
        }
    }

    /** The strongest colour of a picture, bright enough to be seen on the panel. */
    private static int strongest(Bitmap art) {
        Bitmap small = Bitmap.createScaledBitmap(art, 32, 18, true);
        float[] hsv = new float[3];
        float red = 0, green = 0, blue = 0, total = 0;
        for (int y = 0; y < 18; y++) for (int x = 0; x < 32; x++) {
            int pixel = small.getPixel(x, y);
            Color.colorToHSV(pixel, hsv);
            float weight = hsv[1] * hsv[1] * hsv[2];
            red += Color.red(pixel) * weight;
            green += Color.green(pixel) * weight;
            blue += Color.blue(pixel) * weight;
            total += weight;
        }
        if (total < 4f) return Home.TEXT;
        Color.colorToHSV(Color.rgb((int) (red / total), (int) (green / total), (int) (blue / total)), hsv);
        hsv[1] = Math.min(0.78f, hsv[1]);
        hsv[2] = 0.92f;
        return Color.HSVToColor(hsv);
    }
}

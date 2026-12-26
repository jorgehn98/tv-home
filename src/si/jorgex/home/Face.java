package si.jorgex.home;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextClock;
import android.widget.TextView;
import java.util.Locale;

/** The time, the date and the weather. The home screen and the screen saver both show this one, so that when the screen
 *  saver comes in they stay where they were and only the rest goes dark. Sizes are pixels at 1080p. */
final class Face extends FrameLayout {
    static final int TEXT = 0xFFF5F5F7, SOFT = 0xB8EBEBF5, FAINT = 0x66EBEBF5;
    private static final int LEFT = 144;

    private final float unit;
    private final TextView degrees, sky, credit;
    private final Weather.Listener weather = this::weather;

    Face(Context context) {
        super(context);
        unit = getResources().getDisplayMetrics().widthPixels / 1920f;
        Typeface medium = inter(context, 500), semibold = inter(context, 600);
        TextClock time = add(new TextClock(context), 168, semibold, TEXT, Gravity.LEFT, LEFT + 14, 92);
        time.setLetterSpacing(-0.04f);
        time.setFormat24Hour("H:mm");
        time.setFormat12Hour("h:mm");
        TextClock date = add(new TextClock(context), 36, medium, SOFT, Gravity.LEFT, LEFT + 24, 292);
        String pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM");
        date.setFormat24Hour(pattern);
        date.setFormat12Hour(pattern);
        degrees = add(new TextView(context), 96, semibold, TEXT, Gravity.RIGHT, LEFT + 24, 150);
        sky = add(new TextView(context), 36, medium, SOFT, Gravity.RIGHT, LEFT + 24, 292);
        credit = add(new TextView(context), 20, medium, FAINT, Gravity.RIGHT, LEFT + 24, 346);
    }

    static Typeface inter(Context context, int weight) {
        return new Typeface.Builder(context.getAssets(), "inter.ttf").setFontVariationSettings("'wght' " + weight).build();
    }

    /** The weather is only asked for between these two. */
    void start() {
        Weather.watch(getContext(), weather);
    }

    void stop() {
        Weather.unwatch(weather);
    }

    private void weather(Weather now) {
        degrees.setText(now == null ? "" : now.degrees + "°");
        sky.setText(now == null ? "" : getContext().getString(now.label));
        credit.setText(now == null ? "" : getContext().getString(R.string.weather_credit)); // their licence asks for it
        Drawable symbol = now == null ? null : getContext().getDrawable(now.symbol);
        if (symbol != null) symbol.setBounds(0, 0, px(92), px(92));
        degrees.setCompoundDrawables(symbol, null, null, null);
        degrees.setCompoundDrawablePadding(px(24));
    }

    private <T extends TextView> T add(T view, int size, Typeface font, int color, int side, int margin, int top) {
        view.setTextSize(0, px(size));
        view.setTypeface(font);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        LayoutParams at = new LayoutParams(-2, -2, side | Gravity.TOP);
        at.leftMargin = at.rightMargin = px(margin);
        at.topMargin = px(top);
        addView(view, at);
        return view;
    }

    private int px(int value) {
        return Math.round(value * unit);
    }
}

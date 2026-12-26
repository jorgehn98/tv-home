package si.jorgex.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The home screen: the four main apps and, one step below, the rest and the inputs.
 *  Sizes are pixels at 1080p. */
public final class Home extends Activity {
    static final int ROOM = 0xFF0D0E12, LINE = 0x1CFFFFFF;
    static final int TEXT = Face.TEXT, SOFT = Face.SOFT, PILL = 0x26FFFFFF;
    static final Interpolator EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);

    /** The app that shows the HDMI inputs on televisions with a MediaTek chip. Elsewhere, whichever Android picks. */
    private static final String MEDIATEK_TV = "com.mediatek.wwtv.tvcenter";
    private static final String STORE = "com.android.vending";

    private static final int MAIN = 4;
    private static final int LEFT = 144, WIDTH = 1632, PAGE = 1080;
    private static final int WIDE = 390, WIDE_GAP = 24, HIGH = 326;
    private static final int TILE = 312, TILE_GAP = 18, TALL = 282, SHORT = 172, PER_ROW = 5;

    private float unit;
    private Typeface medium, semibold;
    private FrameLayout stage;
    private Glow glow;
    private View first, second;
    private Face face;
    private String shown = "";
    /** The app opened last: the only one that may stay in memory. */
    private String kept = "";
    private boolean away;
    private final List<String> closable = new ArrayList<>();
    private final Runnable settle = this::settle;
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refresh(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        unit = getResources().getDisplayMetrics().widthPixels / 1920f;
        medium = Face.inter(this, 500);
        semibold = Face.inter(this, 600);
        FrameLayout root = new FrameLayout(this);
        glow = new Glow(this);
        root.addView(glow);
        stage = new FrameLayout(this);
        face = new Face(this);
        root.addView(stage, new FrameLayout.LayoutParams(-1, px(PAGE * 4)));
        setContentView(root);
        IntentFilter filter = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        registerReceiver(changes, filter);
        settle();
    }

    @Override protected void onStart() {
        super.onStart();
        refresh();
        face.start();
    }

    @Override protected void onResume() {
        super.onResume();
        away = false;
    }

    @Override protected void onStop() {
        away = true;
        face.stop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        stage.removeCallbacks(settle);
        unregisterReceiver(changes);
        super.onDestroy();
    }

    /** Builds the screen again if there are apps that come or go. */
    private void refresh() {
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
        StringBuilder now = new StringBuilder();
        for (ResolveInfo app : apps) now.append(app.activityInfo.packageName).append(' ');
        if (now.toString().equals(shown)) return;
        shown = now.toString();
        build(apps);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Coming back from an app leaves it selected, one press away; from here, the button goes to the first one.
        if (!away && first != null) first.requestFocus();
    }

    @Override public void onBackPressed() {
        if (first != null) first.requestFocus();
    }

    private void build(List<ResolveInfo> apps) {
        stage.removeAllViews();
        first = second = null;
        closable.clear();
        List<ResolveInfo> order = inOrder(apps);
        int main = Math.min(MAIN, order.size());
        below(order.subList(main, order.size()));
        front(order.subList(0, main));
        if (first != null) first.requestFocus();
    }

    /** The apps of config/apps.txt and then the ones somebody installed. Without that file, all of them. */
    private List<ResolveInfo> inOrder(List<ResolveInfo> apps) {
        List<ResolveInfo> order = new ArrayList<>(), rest = new ArrayList<>(apps);
        List<String> chosen = Config.lines(this, "apps.txt");
        for (String name : chosen) {
            ResolveInfo app = find(rest, name);
            if (app != null) { order.add(app); rest.remove(app); }
        }
        // What came with the television stays out: right after starting, some show for a while apps meant for other countries.
        if (!chosen.isEmpty()) rest.removeIf(app -> (app.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
        rest.sort(new ResolveInfo.DisplayNameComparator(getPackageManager()));
        order.addAll(rest);
        return order;
    }

    private void front(List<ResolveInfo> apps) {
        stage.addView(face, new FrameLayout.LayoutParams(-1, px(PAGE)));
        for (int i = 0; i < apps.size(); i++) {
            View tile = tile(apps.get(i), WIDE);
            add(tile, i * (WIDE + WIDE_GAP), 590, WIDE, HIGH, 0);
            if (first == null) first = tile;
        }
        line(940);
        if (second != null) place(link(R.string.more_apps, view -> second.requestFocus()), LEFT, 962, -2, -2);
        LinearLayout right = new LinearLayout(this);
        Intent store = getPackageManager().getLeanbackLaunchIntentForPackage(STORE);
        if (store != null) right.addView(link(R.string.store, view -> open(store)));
        right.addView(link(R.string.settings, view -> open(new Intent(Settings.ACTION_SETTINGS))));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT | Gravity.TOP);
        at.topMargin = px(962);
        at.rightMargin = px(LEFT);
        stage.addView(right, at);
    }

    private void below(List<ResolveInfo> apps) {
        List<TvInputInfo> inputs = hdmi();
        int rows = (apps.size() + PER_ROW - 1) / PER_ROW;
        int appsHeight = rows == 0 ? 0 : 124 + rows * (TALL + TILE_GAP) + 18;
        int height = appsHeight + (inputs.isEmpty() ? 0 : 124 + SHORT + 36);
        int top = PAGE + Math.max(60, (PAGE - height) / 2);
        if (rows > 0) place(text(getString(R.string.more_apps), 44, semibold, TEXT), LEFT + 24, top + 44, -2, -2);
        for (int i = 0; i < apps.size(); i++) {
            View tile = tile(apps.get(i), TILE);
            int row = i / PER_ROW;
            add(tile, i % PER_ROW * (TILE + TILE_GAP), top + 124 + row * (TALL + TILE_GAP), TILE, TALL, PAGE + Math.max(0, row - 1) * (TALL + TILE_GAP));
            if (second == null) second = tile;
        }
        if (inputs.isEmpty()) return;
        if (rows > 0) line(top + appsHeight);
        place(text(getString(R.string.inputs), 44, semibold, TEXT), LEFT + 24, top + appsHeight + 44, -2, -2);
        for (int i = 0; i < inputs.size(); i++) {
            Intent open = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(inputs.get(i).getId()));
            Intent mediatek = new Intent(open).setPackage(MEDIATEK_TV);
            if (mediatek.resolveActivity(getPackageManager()) != null) open = mediatek;
            View tile = tile("HDMI " + (i + 1), null, R.drawable.hdmi, MEDIATEK_TV, open);
            add(tile, i * (TILE + TILE_GAP), top + appsHeight + 124, TILE, SHORT, PAGE + Math.max(0, top - PAGE + height + 60 - PAGE));
            if (second == null) second = tile;
        }
    }

    private List<TvInputInfo> hdmi() {
        List<TvInputInfo> inputs = new ArrayList<>();
        TvInputManager manager = getSystemService(TvInputManager.class);
        if (manager == null) return inputs; // a box, which has none
        for (TvInputInfo input : manager.getTvInputList()) // the ones with a parent are devices behind a socket, not sockets
            if (input.getType() == TvInputInfo.TYPE_HDMI && input.getParentId() == null) inputs.add(input);
        inputs.sort(Comparator.comparing(TvInputInfo::getId)); // the list comes in no order; the names follow the sockets
        return inputs.subList(0, Math.min(PER_ROW, inputs.size()));
    }

    // Pieces

    private Tile tile(ResolveInfo app, int width) {
        PackageManager pm = getPackageManager();
        Drawable banner = app.activityInfo.loadBanner(pm);
        Bitmap art = Bitmap.createBitmap(px(width - Tile.EDGE * 2), px((width - Tile.EDGE * 2) * 9 / 16), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(art);
        Drawable picture = banner != null ? banner : app.loadIcon(pm);
        int side = px(96), x = (art.getWidth() - side) / 2, y = (art.getHeight() - side) / 2;
        if (banner != null) picture.setBounds(0, 0, art.getWidth(), art.getHeight());
        else { canvas.drawColor(0xFF33353C); picture.setBounds(x, y, x + side, y + side); }
        picture.draw(canvas);
        closable.add(app.activityInfo.packageName);
        return tile(app.loadLabel(pm).toString(), art, 0, app.activityInfo.packageName, launch(app));
    }

    private Tile tile(String label, Bitmap art, int symbol, String name, Intent open) {
        Tile tile = new Tile(this, unit, label, art, symbol == 0 ? null : getDrawable(symbol), medium);
        tile.setOnClickListener(view -> switchTo(name, open));
        return tile;
    }

    /** Puts a tile `x` to the right of the margin; when it is selected, the page moves so that `scroll` is at the top of the screen. */
    private void add(View tile, int x, int y, int width, int height, int scroll) {
        tile.setOnFocusChangeListener((view, focused) -> { ((Tile) view).select(focused); if (focused) { show(scroll); glow.to(((Tile) view).color); } });
        place(tile, LEFT + x, y, width, height);
    }

    private TextView link(int label, View.OnClickListener action) {
        TextView link = text(getString(label), 32, medium, SOFT);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(px(20));
        pill.setColor(0);
        link.setBackground(pill);
        link.setPadding(px(24), px(14), px(24), px(14));
        link.setFocusable(true);
        link.setDefaultFocusHighlightEnabled(false);
        link.setOnClickListener(action);
        link.setOnFocusChangeListener((view, focused) -> {
            pill.setColor(focused ? PILL : 0);
            link.setTextColor(focused ? TEXT : SOFT);
            if (focused) show(0);
        });
        return link;
    }

    private void line(int y) {
        View line = new View(this);
        line.setBackgroundColor(LINE);
        place(line, LEFT, y, WIDTH, 2);
    }

    private void show(int y) {
        stage.animate().translationY(-px(y)).setDuration(800).setInterpolator(EASE);
    }

    // One app at a time

    /** Opens an app or an input and closes the other apps, so that it has the memory for itself. */
    private void switchTo(String name, Intent intent) {
        kept = name;
        closeOthers();
        open(intent);
        stage.postDelayed(this::closeOthers, 20_000); // some take a while to let go
    }

    /** Android only lets go of what is not in use: an app on the screen, or one playing music, stays. */
    private void closeOthers() {
        ActivityManager running = getSystemService(ActivityManager.class);
        for (String name : closable) if (!name.equals(kept)) running.killBackgroundProcesses(name);
    }

    /** Many apps start themselves with the television, some of them minutes later; until then, they are closed as they come. */
    private void settle() {
        closeOthers();
        if (SystemClock.elapsedRealtime() < 5 * 60_000) stage.postDelayed(settle, 20_000);
    }

    // Small helpers

    private void open(Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (RuntimeException error) {
            Toast.makeText(this, R.string.cannot_open, Toast.LENGTH_LONG).show();
        }
    }

    private static Intent launch(ResolveInfo app) {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setClassName(app.activityInfo.packageName, app.activityInfo.name);
    }

    private static ResolveInfo find(List<ResolveInfo> apps, String name) {
        for (ResolveInfo app : apps) if (app.activityInfo.packageName.equals(name)) return app;
        return null;
    }

    private TextView text(String value, int size, Typeface font, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(0, px(size));
        view.setTypeface(font);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    private void place(View view, int x, int y, int width, int height) {
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(width > 0 ? px(width) : width, height > 0 ? px(height) : height);
        at.leftMargin = px(x);
        at.topMargin = px(y);
        stage.addView(view, at);
    }

    private int px(int value) {
        return Math.round(value * unit);
    }
}

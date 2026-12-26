package si.jorgex.home;

import android.graphics.Color;
import android.service.dreams.DreamService;

/** Screen saver: the lights go out and the time, the date and the weather stay where they were on the home screen. */
public final class Dream extends DreamService {
    private Face face;

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        face = new Face(this);
        face.setBackgroundColor(Color.BLACK);
        setContentView(face);
        face.start();
    }

    @Override public void onDetachedFromWindow() {
        face.stop();
        super.onDetachedFromWindow();
    }
}

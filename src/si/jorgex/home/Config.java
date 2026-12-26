package si.jorgex.home;

import android.content.Context;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/** The files of config/ that build.sh put inside the app. All of them are optional. */
final class Config {
    private Config() {}

    /** The lines of a file, without blanks or comments; none if the file is not there. */
    static List<String> lines(Context context, String name) {
        List<String> lines = new ArrayList<>();
        try (Scanner file = new Scanner(context.getAssets().open(name), "UTF-8")) {
            while (file.hasNextLine()) {
                String line = file.nextLine().replaceFirst("#.*", "").trim();
                if (!line.isEmpty()) lines.add(line);
            }
        } catch (IOException missing) {
            // Built without it.
        }
        return lines;
    }
}

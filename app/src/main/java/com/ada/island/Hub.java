package com.ada.island;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.session.MediaController;
import android.os.Handler;
import android.os.Looper;

/** İki servis arasındaki ortak durum. Yalnızca ana iş parçacığında kullanılır. */
final class Hub {
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    static Item call, message, nav;
    static MediaController media;
    static Runnable ui;

    private static final Runnable CLEAR_MESSAGE = () -> {
        message = null;
        changed();
    };

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ada", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c, String source) {
        return prefs(c).getBoolean(source, true);
    }

    static void showMessage(Item item) {
        message = item;
        MAIN.removeCallbacks(CLEAR_MESSAGE);
        MAIN.postDelayed(CLEAR_MESSAGE, 7000);
        changed();
    }

    static void remove(String key) {
        if (call != null && call.key.equals(key)) call = null;
        if (message != null && message.key.equals(key)) message = null;
        if (nav != null && nav.key.equals(key)) nav = null;
        changed();
    }

    static void changed() {
        if (ui != null) ui.run();
    }
}

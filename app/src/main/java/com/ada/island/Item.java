package com.ada.island;

import android.app.PendingIntent;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.List;

/** Adada gösterilen tek bir kayıt. */
final class Item {
    static final class Button {
        final String label;
        int color;
        String icon;
        final Runnable run;
        Button(String label, String icon, Runnable run) {
            this.label = label;
            this.icon = icon;
            this.run = run;
        }

        Button(String label, int color, Runnable run) {
            this.label = label;
            this.color = color;
            this.run = run;
        }
    }

    String key = "", source = "", pkg = "", app = "", title = "", sub = "", tail = "";
    int color = 0xFF6FB1FF;
    long position = 0, duration = 0;
    PendingIntent open;
    Drawable art;
    boolean playing;
    final List<Button> buttons = new ArrayList<>();
}

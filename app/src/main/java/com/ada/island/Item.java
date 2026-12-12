package com.ada.island;

import android.app.PendingIntent;
import java.util.ArrayList;
import java.util.List;

/** Adada gösterilen tek bir kayıt. */
final class Item {
    static final class Button {
        final String label;
        final int color;
        final Runnable run;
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
    final List<Button> buttons = new ArrayList<>();
}

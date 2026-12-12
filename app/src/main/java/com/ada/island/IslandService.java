package com.ada.island;

import android.accessibilityservice.AccessibilityService;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public class IslandService extends AccessibilityService {
    private WindowManager windows;
    private FrameLayout root;
    private WindowManager.LayoutParams params;
    private boolean expanded;
    private String lastKey = "";
    private ProgressBar bar;
    private TextView tail;

    private final Runnable collapse = () -> {
        expanded = false;
        render();
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Item item = current();
            if (item != null && item.duration > 0) {
                if (bar != null) bar.setProgress((int) (1000 * item.position / item.duration));
                if (tail != null) tail.setText(clock(item.position));
            }
            Hub.MAIN.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onServiceConnected() {
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        root = new FrameLayout(this);
        params = new WindowManager.LayoutParams(
                dp(220), ViewGroup.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        root.setVisibility(View.GONE);
        windows.addView(root, params);
        Hub.ui = this::render;
        Hub.MAIN.post(tick);
        render();
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        Hub.ui = null;
        Hub.MAIN.removeCallbacks(tick);
        Hub.MAIN.removeCallbacks(collapse);
        if (root != null) windows.removeView(root);
        root = null;
        return false;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        render();
    }

    private Item current() {
        if (Hub.call != null) return Hub.call;
        if (Hub.message != null) return Hub.message;
        if (Hub.nav != null && Hub.enabled(this, "harita")) return Hub.nav;
        return mediaItem();
    }

    private Item mediaItem() {
        MediaController c = Hub.media;
        if (c == null) return null;
        String pkg = c.getPackageName();
        String source = pkg.equals("com.google.android.youtube") ? "yt"
                : pkg.equals("com.google.android.apps.youtube.music") ? "ytm" : "muzik";
        if (!Hub.enabled(this, source)) return null;
        MediaMetadata m = c.getMetadata();
        PlaybackState s = c.getPlaybackState();
        if (m == null || s == null) return null;
        boolean playing = s.getState() == PlaybackState.STATE_PLAYING;

        Item item = new Item();
        item.source = source;
        item.pkg = pkg;
        item.color = NotifyService.colorOf(source);
        item.title = string(m, MediaMetadata.METADATA_KEY_TITLE);
        item.sub = string(m, MediaMetadata.METADATA_KEY_ARTIST);
        item.key = "media:" + pkg + ":" + item.title + ":" + playing;
        item.app = source.equals("yt") ? "YouTube"
                : source.equals("ytm") ? "YouTube Music" : "Çalan müzik";
        item.duration = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
        long position = s.getPosition();
        if (playing) {
            position += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                    * s.getPlaybackSpeed());
        }
        item.position = Math.max(0, Math.min(position, item.duration));
        item.tail = clock(item.position);
        item.open = c.getSessionActivity();
        item.buttons.add(new Item.Button("Önceki", 0xFF262B35,
                () -> c.getTransportControls().skipToPrevious()));
        item.buttons.add(new Item.Button(playing ? "Duraklat" : "Oynat", item.color, () -> {
            if (playing) c.getTransportControls().pause();
            else c.getTransportControls().play();
        }));
        item.buttons.add(new Item.Button("Sonraki", 0xFF262B35,
                () -> c.getTransportControls().skipToNext()));
        return item;
    }

    private static String string(MediaMetadata m, String key) {
        CharSequence v = m.getText(key);
        return v == null ? "" : v.toString();
    }

    private void render() {
        if (root == null) return;
        Item item = current();
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        root.removeAllViews();
        bar = null;
        tail = null;
        if (item == null || landscape) {
            root.setVisibility(View.GONE);
            lastKey = "";
            return;
        }
        if (!item.key.equals(lastKey)) {
            lastKey = item.key;
            if (item == Hub.call || item == Hub.message) {
                expanded = true;
                scheduleCollapse();
            }
        }
        root.addView(expanded ? big(item) : small(item));
        int screen = getResources().getDisplayMetrics().widthPixels;
        params.width = expanded ? screen - dp(16) : dp(Hub.prefs(this).getInt("width", 220));
        params.y = dp(Hub.prefs(this).getInt("top", 4));
        root.setVisibility(View.VISIBLE);
        windows.updateViewLayout(root, params);
    }

    private void scheduleCollapse() {
        Hub.MAIN.removeCallbacks(collapse);
        if (Hub.call == null) Hub.MAIN.postDelayed(collapse, 6000);
    }

    private View small(Item item) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        row.setBackground(round(0xFF000000, 17));
        row.addView(icon(item), new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView left = label(item.title, 12, 0xFFFFFFFF, true);
        left.setPadding(dp(6), 0, 0, 0);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(new View(this), new LinearLayout.LayoutParams(dp(30), 1));
        tail = label(item.tail, 12, item.color, true);
        tail.setGravity(Gravity.END);
        row.addView(tail, new LinearLayout.LayoutParams(0, -2, 1));
        row.setMinimumHeight(dp(34));
        row.setContentDescription(item.app + ": " + item.title);
        row.setOnClickListener(v -> {
            expanded = true;
            scheduleCollapse();
            render();
        });
        return row;
    }

    private View big(Item item) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(38), dp(16), dp(16));
        card.setBackground(round(0xFF000000, 30));
        card.setOnClickListener(v -> collapse.run());

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(icon(item), new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, 0, 0);
        words.addView(label(item.app, 12, item.color, true));
        words.addView(label(item.title, 16, 0xFFFFFFFF, true));
        words.addView(label(item.sub, 13, 0xFFB8BFCC, false));
        head.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(head);

        if (item.duration > 0) {
            bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            bar.setProgress((int) (1000 * item.position / item.duration));
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(item.color));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(6));
            p.topMargin = dp(14);
            card.addView(bar, p);
        }

        LinearLayout buttons = new LinearLayout(this);
        for (Item.Button b : item.buttons) {
            TextView t = label(b.label, 13, b.color == 0xFF262B35 ? 0xFFFFFFFF : 0xFF000000, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(round(b.color, 22));
            t.setClickable(true);
            t.setFocusable(true);
            t.setOnClickListener(v -> {
                scheduleCollapse();
                b.run.run();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1);
            p.setMargins(dp(4), 0, dp(4), 0);
            buttons.addView(t, p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(14);
        card.addView(buttons, p);
        return card;
    }

    private ImageView icon(Item item) {
        ImageView v = new ImageView(this);
        try {
            v.setImageDrawable(getPackageManager().getApplicationIcon(item.pkg));
        } catch (PackageManager.NameNotFoundException e) {
            v.setImageDrawable(round(item.color, 10));
        }
        return v;
    }

    private TextView label(String text, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static String clock(long ms) {
        long s = ms / 1000;
        return String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}

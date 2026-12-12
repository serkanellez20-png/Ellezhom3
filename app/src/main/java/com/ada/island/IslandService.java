package com.ada.island;

import android.accessibilityservice.AccessibilityService;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

public class IslandService extends AccessibilityService {
    private static final int BLACK = 0xFF000000;
    private static final int GRAY = 0xFF2C2C2E;
    private static final int SOFT = 0xFF98989F;

    private WindowManager windows;
    private FrameLayout root, bubble;
    private WindowManager.LayoutParams params, bubbleParams;
    private GradientDrawable shape;
    private ValueAnimator morph;
    private boolean expanded;
    private String focus, alerted = "", shown = "";
    private int width, height;
    private ProgressBar bar;
    private TextView elapsed, remaining;

    private final Runnable collapse = this::close;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (bar != null) {
                Item item = mediaItem();
                if (item != null && item.duration > 0) {
                    bar.setProgress((int) (1000 * item.position / item.duration));
                    elapsed.setText(clock(item.position));
                    remaining.setText("-" + clock(item.duration - item.position));
                }
            }
            Hub.MAIN.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onServiceConnected() {
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        shape = round(BLACK, 18);
        root = new FrameLayout(this);
        root.setBackground(shape);
        root.setClipToOutline(true);
        root.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_OUTSIDE && expanded) close();
            return false;
        });
        params = window();
        params.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        bubble = new FrameLayout(this);
        bubble.setBackground(round(BLACK, 18));
        bubbleParams = window();
        root.setVisibility(View.GONE);
        bubble.setVisibility(View.GONE);
        windows.addView(root, params);
        windows.addView(bubble, bubbleParams);
        Hub.ui = this::render;
        Hub.MAIN.post(tick);
        render();
    }

    private WindowManager.LayoutParams window() {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                dp(36), dp(36),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        p.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        return p;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        Hub.ui = null;
        Hub.MAIN.removeCallbacks(tick);
        Hub.MAIN.removeCallbacks(collapse);
        if (morph != null) morph.cancel();
        if (root != null) {
            windows.removeView(root);
            windows.removeView(bubble);
        }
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

    private void close() {
        expanded = false;
        focus = null;
        render();
    }

    private void open(String kind) {
        focus = kind;
        expanded = true;
        render();
        scheduleCollapse();
    }

    private void scheduleCollapse() {
        Hub.MAIN.removeCallbacks(collapse);
        Item item = current();
        if (item != null && item != Hub.call) Hub.MAIN.postDelayed(collapse, 6000);
    }

    private static String kindOf(Item item) {
        if (item == Hub.call) return "call";
        if (item == Hub.message) return "message";
        if (item == Hub.nav) return "nav";
        return "media";
    }

    private List<Item> activities() {
        List<Item> list = new ArrayList<>();
        if (Hub.call != null) list.add(Hub.call);
        if (Hub.message != null) list.add(Hub.message);
        if (Hub.nav != null && Hub.enabled(this, "harita")) list.add(Hub.nav);
        Item media = mediaItem();
        if (media != null) list.add(media);
        return list;
    }

    private Item current() {
        List<Item> list = activities();
        for (Item item : list) {
            if (kindOf(item).equals(focus)) return item;
        }
        return list.isEmpty() ? null : list.get(0);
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
        item.playing = playing;
        Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (art != null) item.art = new BitmapDrawable(getResources(), art);
        item.duration = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
        long position = s.getPosition();
        if (playing) {
            position += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                    * s.getPlaybackSpeed());
        }
        item.position = Math.max(0, Math.min(position, item.duration));
        item.open = c.getSessionActivity();
        item.buttons.add(new Item.Button("Önceki", "prev",
                () -> c.getTransportControls().skipToPrevious()));
        item.buttons.add(new Item.Button(playing ? "Duraklat" : "Oynat",
                playing ? "pause" : "play", () -> {
            if (playing) c.getTransportControls().pause();
            else c.getTransportControls().play();
        }));
        item.buttons.add(new Item.Button("Sonraki", "next",
                () -> c.getTransportControls().skipToNext()));
        return item;
    }

    private static String string(MediaMetadata m, String key) {
        CharSequence v = m.getText(key);
        return v == null ? "" : v.toString();
    }

    private void render() {
        if (root == null) return;
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        Item alert = Hub.call != null ? Hub.call : Hub.message;
        if (alert != null && !alert.key.equals(alerted)) {
            alerted = alert.key;
            focus = null;
            expanded = true;
            Hub.MAIN.removeCallbacks(collapse);
            if (alert != Hub.call) Hub.MAIN.postDelayed(collapse, 6000);
        }
        Item item = current();
        if (item == null) {
            expanded = false;
            focus = null;
        }
        bar = null;
        root.removeAllViews();
        bubble.removeAllViews();
        bubble.setVisibility(View.GONE);
        if (landscape || (item == null && !Hub.enabled(this, "idle"))) {
            root.setVisibility(View.GONE);
            width = 0;
            shown = "";
            return;
        }

        int compact = dp(Hub.prefs(this).getInt("width", 200));
        int targetWidth, targetHeight;
        View content;
        if (item == null) {
            targetWidth = dp(100);
            targetHeight = dp(34);
            content = new View(this);
        } else if (!expanded) {
            targetWidth = compact;
            targetHeight = dp(36);
            content = small(item);
        } else {
            targetWidth = getResources().getDisplayMetrics().widthPixels - dp(16);
            content = big(item);
            content.measure(
                    View.MeasureSpec.makeMeasureSpec(targetWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            targetHeight = content.getMeasuredHeight();
        }
        root.addView(content, new FrameLayout.LayoutParams(
                targetWidth, targetHeight, Gravity.TOP | Gravity.CENTER_HORIZONTAL));

        String state = (item == null ? "idle" : item.key) + expanded;
        if (!state.equals(shown)) {
            shown = state;
            content.setAlpha(0f);
            content.animate().alpha(1f).setStartDelay(90).setDuration(220).start();
        }

        params.y = dp(Hub.prefs(this).getInt("top", 4));
        root.setVisibility(View.VISIBLE);
        morphTo(targetWidth, targetHeight, expanded ? dp(36) : targetHeight / 2);

        if (!expanded && item != null) {
            for (Item other : activities()) {
                if (other.key.equals(item.key) || kindOf(other).equals(kindOf(item))) continue;
                String kind = kindOf(other);
                bubble.addView(picture(other, 18), new FrameLayout.LayoutParams(
                        dp(24), dp(24), Gravity.CENTER));
                bubble.setOnClickListener(v -> open(kind));
                bubble.setContentDescription(other.title);
                bubbleParams.x = compact / 2 + dp(6) + dp(18);
                bubbleParams.y = params.y;
                bubble.setVisibility(View.VISIBLE);
                windows.updateViewLayout(bubble, bubbleParams);
                break;
            }
        }
    }

    private void morphTo(int toWidth, int toHeight, int radius) {
        if (morph != null) morph.cancel();
        int fromWidth = width == 0 ? dp(100) : width;
        int fromHeight = width == 0 ? dp(34) : height;
        shape.setCornerRadius(radius);
        morph = ValueAnimator.ofFloat(0f, 1f);
        morph.setDuration(fromWidth == toWidth && fromHeight == toHeight ? 0 : 420);
        morph.setInterpolator(new OvershootInterpolator(0.9f));
        morph.addUpdateListener(a -> {
            if (root == null) return;
            float f = (float) a.getAnimatedValue();
            width = Math.round(fromWidth + (toWidth - fromWidth) * f);
            height = Math.round(fromHeight + (toHeight - fromHeight) * f);
            params.width = width;
            params.height = height;
            windows.updateViewLayout(root, params);
        });
        morph.start();
    }

    /** Kapalı ada: solda resim, sağda durum; ortası kameraya boş kalır. */
    private View small(Item item) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), 0, dp(12), 0);
        String kind = kindOf(item);
        if (kind.equals("call")) {
            row.addView(new Glyph(this, "call", 0xFF30D158, 0.85f), size(24, 24));
        } else {
            row.addView(picture(item, 7), size(24, 24));
        }
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        if (kind.equals("media")) {
            row.addView(new Wave(this, item.color, item.playing), size(22, 18));
        } else {
            TextView t = text(item.tail, 13, item.color, true);
            t.setMaxWidth(dp(70));
            row.addView(t);
        }
        row.setContentDescription(item.title);
        row.setOnClickListener(v -> open(kind));
        row.setOnLongClickListener(v -> {
            NotifyService.send(this, item.open);
            return true;
        });
        return row;
    }

    private View big(Item item) {
        String kind = kindOf(item);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(36), dp(20), dp(18));
        float[] down = new float[1];
        card.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) down[0] = e.getRawY();
            if (e.getAction() == MotionEvent.ACTION_UP) {
                if (down[0] - e.getRawY() < dp(20)) NotifyService.send(this, item.open);
                close();
            }
            return true;
        });

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(picture(item, kind.equals("call") || kind.equals("message") ? 26 : 12),
                size(52, 52));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, dp(8), 0);
        if (kind.equals("media")) {
            words.addView(text(item.title, 16, 0xFFFFFFFF, true));
            words.addView(text(item.sub, 14, SOFT, false));
        } else {
            words.addView(text(item.app, 12, SOFT, false));
            words.addView(text(item.title, kind.equals("nav") ? 20 : 17, 0xFFFFFFFF, true));
            if (!kind.equals("call")) {
                TextView body = text(item.sub, 14, SOFT, false);
                body.setSingleLine(false);
                body.setMaxLines(2);
                words.addView(body);
            }
        }
        head.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(head);

        if (kind.equals("media")) {
            head.addView(new Wave(this, item.color, item.playing), size(26, 24));
            addMedia(card, item);
        } else if (kind.equals("call")) {
            boolean any = false;
            for (Item.Button b : item.buttons) {
                if (b.icon == null) continue;
                FrameLayout circle = new FrameLayout(this);
                circle.setBackground(round(b.icon.equals("end") ? 0xFFFF453A : 0xFF30D158, 24));
                circle.addView(new Glyph(this, b.icon.equals("end") ? "end" : "call", 0xFFFFFFFF, 0.55f));
                press(circle, b);
                LinearLayout.LayoutParams p = size(48, 48);
                p.leftMargin = dp(10);
                head.addView(circle, p);
                any = true;
            }
            if (!any) addPills(card, item);
        } else {
            addPills(card, item);
        }
        return card;
    }

    private void addMedia(LinearLayout card, Item item) {
        if (item.duration > 0) {
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            elapsed = text(clock(item.position), 12, SOFT, false);
            remaining = text("-" + clock(item.duration - item.position), 12, SOFT, false);
            bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(1000);
            bar.setProgress((int) (1000 * item.position / item.duration));
            bar.setProgressTintList(ColorStateList.valueOf(0xFFFFFFFF));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(SOFT));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(6), 1);
            p.setMargins(dp(10), 0, dp(10), 0);
            line.addView(elapsed);
            line.addView(bar, p);
            line.addView(remaining);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(14);
            card.addView(line, lp);
        }
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        for (Item.Button b : item.buttons) {
            Glyph g = new Glyph(this, b.icon, 0xFFFFFFFF, b.icon.equals("play") || b.icon.equals("pause") ? 0.62f : 0.56f);
            press(g, b);
            LinearLayout.LayoutParams p = size(56, 48);
            p.setMargins(dp(14), 0, dp(14), 0);
            controls.addView(g, p);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        card.addView(controls, lp);
    }

    private void addPills(LinearLayout card, Item item) {
        LinearLayout row = new LinearLayout(this);
        for (Item.Button b : item.buttons) {
            TextView t = text(b.label, 14, 0xFFFFFFFF, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(round(GRAY, 22));
            press(t, b);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1);
            p.setMargins(dp(4), 0, dp(4), 0);
            row.addView(t, p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(14);
        card.addView(row, p);
    }

    private void press(View v, Item.Button b) {
        v.setContentDescription(b.label);
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(x -> {
            x.animate().scaleX(0.85f).scaleY(0.85f).setDuration(80)
                    .withEndAction(() -> x.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                    .start();
            scheduleCollapse();
            b.run.run();
        });
    }

    private ImageView picture(Item item, int radius) {
        ImageView v = new ImageView(this);
        Drawable d = item.art;
        if (d == null) {
            try {
                d = getPackageManager().getApplicationIcon(item.pkg);
            } catch (PackageManager.NameNotFoundException e) {
                d = round(item.color, radius);
            }
        }
        v.setImageDrawable(d);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radius));
            }
        });
        v.setClipToOutline(true);
        return v;
    }

    private LinearLayout.LayoutParams size(int w, int h) {
        return new LinearLayout.LayoutParams(dp(w), dp(h));
    }

    private TextView text(String value, int sp, int color, boolean medium) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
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

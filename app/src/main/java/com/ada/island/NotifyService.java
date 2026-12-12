package com.ada.island;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class NotifyService extends NotificationListenerService {
    private final Map<String, String> seen = new HashMap<>();
    private final Map<MediaSession.Token, MediaController.Callback> callbacks = new HashMap<>();
    private final List<MediaController> controllers = new ArrayList<>();
    private MediaSessionManager sessions;

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionListener = this::watch;

    private final Runnable dropPaused = () -> {
        if (Hub.media != null && !playing(Hub.media)) {
            Hub.media = null;
            Hub.changed();
        }
    };

    @Override
    public void onListenerConnected() {
        sessions = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
        ComponentName me = new ComponentName(this, NotifyService.class);
        sessions.addOnActiveSessionsChangedListener(sessionListener, me, Hub.MAIN);
        watch(sessions.getActiveSessions(me));
        StatusBarNotification[] active = getActiveNotifications();
        if (active == null) return;
        for (StatusBarNotification s : active) {
            if (s.isOngoing()) onNotificationPosted(s);
        }
    }

    @Override
    public void onListenerDisconnected() {
        if (sessions != null) sessions.removeOnActiveSessionsChangedListener(sessionListener);
        watch(null);
    }

    private void watch(List<MediaController> list) {
        for (MediaController c : controllers) {
            MediaController.Callback cb = callbacks.remove(c.getSessionToken());
            if (cb != null) c.unregisterCallback(cb);
        }
        controllers.clear();
        if (list != null) {
            for (MediaController c : list) {
                MediaController.Callback cb = new MediaController.Callback() {
                    @Override
                    public void onPlaybackStateChanged(PlaybackState state) {
                        pickMedia();
                    }

                    @Override
                    public void onMetadataChanged(android.media.MediaMetadata metadata) {
                        pickMedia();
                    }
                };
                c.registerCallback(cb, Hub.MAIN);
                callbacks.put(c.getSessionToken(), cb);
                controllers.add(c);
            }
        }
        pickMedia();
    }

    private static boolean playing(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    private void pickMedia() {
        MediaController found = null;
        for (MediaController c : controllers) {
            if (playing(c)) {
                found = c;
                break;
            }
        }
        Hub.MAIN.removeCallbacks(dropPaused);
        if (found != null) {
            Hub.media = found;
        } else if (Hub.media != null) {
            MediaController kept = null;
            for (MediaController c : controllers) {
                if (c.getSessionToken().equals(Hub.media.getSessionToken())) kept = c;
            }
            Hub.media = kept;
            if (kept != null) Hub.MAIN.postDelayed(dropPaused, 60000);
        }
        Hub.changed();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification s) {
        seen.remove(s.getKey());
        Hub.remove(s.getKey());
    }

    @Override
    public void onNotificationPosted(StatusBarNotification s) {
        String pkg = s.getPackageName();
        if (pkg.equals(getPackageName())) return;
        Notification n = s.getNotification();
        Bundle extras = n.extras;
        if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return;

        String title = text(extras, Notification.EXTRA_TITLE);
        String body = text(extras, Notification.EXTRA_TEXT);
        boolean isCall = Notification.CATEGORY_CALL.equals(n.category);
        boolean isMissed = Notification.CATEGORY_MISSED_CALL.equals(n.category);
        boolean isNav = (pkg.equals("com.google.android.apps.maps") || pkg.equals("com.waze"))
                && s.isOngoing();
        String source = isCall || isMissed ? "arama" : isNav ? "harita" : sourceOf(pkg);
        if (source == null || title.isEmpty() || !Hub.enabled(this, source)) return;
        if (!isCall && !isNav) {
            if (s.isOngoing() || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            String signature = title + "|" + body;
            if (signature.equals(seen.put(s.getKey(), signature))) return;
        }

        Item item = new Item();
        item.key = s.getKey();
        item.source = source;
        item.pkg = pkg;
        item.app = appName(pkg);
        item.title = title;
        item.sub = body;
        item.color = colorOf(source);
        item.open = n.contentIntent;
        if (n.getLargeIcon() != null) item.art = n.getLargeIcon().loadDrawable(this);

        if (isCall) {
            addCallButtons(item, n);
            item.tail = "Sürüyor";
            for (Item.Button b : item.buttons) {
                if ("answer".equals(b.icon)) item.tail = "Çalıyor";
            }
            Hub.call = item;
            Hub.changed();
        } else if (isNav) {
            item.tail = "Yol";
            item.buttons.add(new Item.Button("Haritayı aç", item.color, () -> send(this, item.open)));
            Hub.nav = item;
            Hub.changed();
        } else {
            item.tail = "Yeni";
            addMessageButtons(item, n);
            Hub.showMessage(item);
        }
    }

    private void addCallButtons(Item item, Notification n) {
        if (n.actions != null) {
            for (Notification.Action a : n.actions) {
                if (a.title == null || a.actionIntent == null) continue;
                String label = a.title.toString();
                String low = label.toLowerCase(new Locale("tr"));
                boolean end = low.contains("redd") || low.contains("decline") || low.contains("kapat")
                        || low.contains("sonland") || low.contains("hang") || low.contains("từ chối");
                PendingIntent intent = a.actionIntent;
                boolean answer = low.contains("yanıtla") || low.contains("cevap")
                        || low.contains("answer") || low.contains("trả lời")
                        || low.contains("accept") || low.contains("kabul");
                Item.Button button = new Item.Button(label, item.color, () -> send(this, intent));
                button.icon = end ? "end" : answer ? "answer" : null;
                item.buttons.add(button);
                if (item.buttons.size() == 3) break;
            }
        }
        if (item.buttons.isEmpty()) {
            item.buttons.add(new Item.Button("Aramayı aç", item.color, () -> send(this, item.open)));
        }
    }

    private void addMessageButtons(Item item, Notification n) {
        item.buttons.add(new Item.Button("Kapat", 0xFF262B35, () -> {
            Hub.message = null;
            Hub.changed();
        }));
        item.buttons.add(new Item.Button("Aç", item.color, () -> {
            send(this, item.open);
            Hub.message = null;
            Hub.changed();
        }));
        if (n.actions == null) return;
        for (Notification.Action a : n.actions) {
            RemoteInput[] inputs = a.getRemoteInputs();
            if (inputs == null || inputs.length == 0 || a.actionIntent == null) continue;
            item.buttons.add(new Item.Button("Yanıtla", item.color, () -> {
                ReplyActivity.action = a;
                ReplyActivity.heading = item.title;
                Intent i = new Intent(this, ReplyActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                Hub.message = null;
                Hub.changed();
            }));
            break;
        }
    }

    static void send(Context c, PendingIntent intent) {
        if (intent == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions o = ActivityOptions.makeBasic();
                o.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                intent.send(c, 0, null, null, null, null, o.toBundle());
            } else {
                intent.send();
            }
        } catch (PendingIntent.CanceledException ignored) {
            // Bildirim artık geçerli değil.
        }
    }

    private static String text(Bundle b, String key) {
        CharSequence v = b.getCharSequence(key);
        return v == null ? "" : v.toString();
    }

    private String appName(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private static String sourceOf(String pkg) {
        switch (pkg) {
            case "com.samsung.android.messaging":
            case "com.google.android.apps.messaging":
                return "sms";
            case "com.whatsapp":
            case "com.whatsapp.w4b":
                return "wa";
            case "com.zing.zalo":
            case "org.telegram.messenger":
            case "com.facebook.orca":
            case "com.viber.voip":
            case "org.thoughtcrime.securesms":
                return "zalo";
            case "com.instagram.android":
            case "com.facebook.katana":
            case "com.zhiliaoapp.musically":
            case "com.twitter.android":
            case "com.snapchat.android":
                return "sosyal";
            case "com.google.android.youtube":
                return "yt";
            case "com.google.android.apps.youtube.music":
                return "ytm";
            default:
                return null;
        }
    }

    static int colorOf(String source) {
        switch (source) {
            case "arama": return 0xFF4CD97B;
            case "wa": return 0xFF3DDC97;
            case "zalo": return 0xFF59C8FF;
            case "muzik": return 0xFFFF8FB1;
            case "yt": return 0xFFFF7A6E;
            case "ytm": return 0xFFFFB057;
            case "sosyal": return 0xFFD8A1FF;
            case "harita": return 0xFFFFD84D;
            default: return 0xFF6FB1FF;
        }
    }
}

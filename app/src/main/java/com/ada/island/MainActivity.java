package com.ada.island;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(32), dp(20), dp(32));

        title("Ada ayarları", 28);
        title("Kurulum", 18);
        button("1. Kısıtlı ayarlara izin ver (sağ üst ⋮)", () -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()))));
        button("2. Bildirim erişimi ver", () -> startActivity(
                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button("3. Erişilebilirlikte Ada’yı aç", () -> startActivity(
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        button("4. Pil kısıtlamasını kaldır", () -> startActivity(
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        button("Adayı test et", this::test);

        title("Bildirim türleri", 18);
        toggle("arama", "Aramalar");
        toggle("sms", "SMS");
        toggle("wa", "WhatsApp");
        toggle("zalo", "Zalo ve diğer mesajlaşma");
        toggle("muzik", "Çalan müzik");
        toggle("yt", "YouTube");
        toggle("ytm", "YouTube Music");
        toggle("sosyal", "Sosyal medya");
        toggle("harita", "Canlı harita");
        toggle("idle", "Boşta da ada görünsün");

        title("Dikey konum", 18);
        slider("top", 0, 40, 4);
        title("Kapalı ada genişliği", 18);
        slider("width", 160, 260, 200);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        setContentView(scroll);
    }

    private void test() {
        if (Hub.ui == null) {
            Toast.makeText(this, "Önce erişilebilirlikte Ada’yı aç", Toast.LENGTH_LONG).show();
            return;
        }
        Item item = new Item();
        item.key = "test:" + System.currentTimeMillis();
        item.pkg = getPackageName();
        item.app = "Test";
        item.title = "Ada çalışıyor";
        item.sub = "Bu bir deneme bildirimi";
        item.tail = "Yeni";
        item.buttons.add(new Item.Button("Kapat", item.color, () -> {
            Hub.message = null;
            Hub.changed();
        }));
        Hub.showMessage(item);
    }

    private void title(String text, int sp) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setPadding(0, dp(16), 0, dp(8));
        list.addView(t);
    }

    private void button(String text, Runnable run) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(v -> run.run());
        list.addView(b, new LinearLayout.LayoutParams(-1, dp(52)));
    }

    private void toggle(String key, String text) {
        Switch s = new Switch(this);
        s.setText(text);
        s.setTextSize(16);
        s.setChecked(Hub.enabled(this, key));
        s.setOnCheckedChangeListener((v, on) -> {
            Hub.prefs(this).edit().putBoolean(key, on).apply();
            if (!on) {
                if (Hub.call != null && Hub.call.source.equals(key)) Hub.call = null;
                if (Hub.message != null && Hub.message.source.equals(key)) Hub.message = null;
            }
            Hub.changed();
        });
        list.addView(s, new LinearLayout.LayoutParams(-1, dp(52)));
    }

    private void slider(String key, int min, int max, int fallback) {
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(Hub.prefs(this).getInt(key, fallback));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (!fromUser) return;
                Hub.prefs(MainActivity.this).edit().putInt(key, value).apply();
                Hub.changed();
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        list.addView(s, new LinearLayout.LayoutParams(-1, dp(44)));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}

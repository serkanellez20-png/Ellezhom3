package com.ada.island;

import android.app.Activity;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

public class ReplyActivity extends Activity {
    static Notification.Action action;
    static String heading = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Notification.Action a = action;
        if (a == null) {
            finish();
            return;
        }
        setTitle(heading);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        EditText input = new EditText(this);
        input.setHint(heading + " için yanıt yaz");
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        Button send = new Button(this);
        send.setText("Gönder");
        box.addView(send, new LinearLayout.LayoutParams(-1, -2));
        setContentView(box);
        input.requestFocus();

        send.setOnClickListener(v -> {
            if (input.getText().toString().trim().isEmpty()) return;
            Intent intent = new Intent();
            Bundle results = new Bundle();
            for (RemoteInput r : a.getRemoteInputs()) {
                results.putCharSequence(r.getResultKey(), input.getText());
            }
            RemoteInput.addResultsToIntent(a.getRemoteInputs(), intent, results);
            try {
                a.actionIntent.send(this, 0, intent);
            } catch (PendingIntent.CanceledException e) {
                Toast.makeText(this, "Gönderilemedi", Toast.LENGTH_SHORT).show();
            }
            action = null;
            finish();
        });
    }
}

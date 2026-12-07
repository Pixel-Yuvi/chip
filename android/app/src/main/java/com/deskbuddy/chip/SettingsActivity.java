package com.deskbuddy.chip;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.net.HttpURLConnection;
import java.net.URL;

/** Where the laptop lives, for the optional bridge link. Reachable from the notification. */
public final class SettingsActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, pad);

        TextView help = new TextView(this);
        help.setText("Laptop address\n\n"
                + "Only needed for laptop stats, music, typing along and dictation into the laptop. "
                + "Open Chip for Windows on the PC (or run android/bridge-lan.py), copy the address it shows, "
                + "paste it here and tap Test. Leave it empty for a standalone Chip.");
        help.setTextSize(14);
        box.addView(help);

        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        field.setSingleLine(true);
        field.setHint("http://192.168.1.5:8766/ab12cd34");
        field.setText(Prefs.DEFAULT_LAPTOP.equals(ChipApp.get().prefs().laptopUrl())
                ? "" : ChipApp.get().prefs().laptopUrl());
        LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fieldParams.topMargin = dp(12);
        box.addView(field, fieldParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(12);

        Button test = new Button(this);
        test.setText("Test");
        test.setOnClickListener(v -> testLink(Prefs.sanitize(field.getText().toString())));
        row.addView(test);

        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setOnClickListener(v -> finish());
        row.addView(cancel);

        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> {
            ChipApp.get().prefs().setLaptopUrl(field.getText().toString());
            ChipApp.get().reloadUi();
            finish();
        });
        row.addView(save);

        box.addView(row, rowParams);
        setContentView(box);
    }

    /** Ask the laptop's link for /stats: a 200 means the phone's laptop screens will come alive. */
    private void testLink(String address) {
        if (address.isEmpty()) {
            Toast.makeText(this, "Paste the address first", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Checking…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String message;
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(address + "/stats").openConnection();
                connection.setConnectTimeout(4000);
                connection.setReadTimeout(6000);
                connection.setRequestProperty("Accept", "application/json");
                int code = connection.getResponseCode();
                connection.disconnect();
                message = code == 200
                        ? "The laptop answered — tap Save to use it."
                        : "The laptop answered " + code + ": check the address and its code.";
            } catch (Exception error) {
                message = "No answer — is Chip for Windows running, and this phone on the same Wi-Fi?";
            }
            String result = message;
            runOnUiThread(() -> Toast.makeText(this, result, Toast.LENGTH_LONG).show());
        }).start();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

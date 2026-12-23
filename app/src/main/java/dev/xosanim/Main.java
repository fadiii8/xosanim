package dev.xosanim;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.*;

public class Main extends Activity {
    // name, speed %, damping % (estimates, not measured from real devices)
    private static final Object[][] PRESETS = {
        {"Stock", 100, 100}, {"iOS 27 style (video se andaza)", 90, 88},
        {"OxygenOS style (estimate)", 115, 100}, {"ColorOS style (estimate)", 105, 90}
    };
    private SharedPreferences prefs;
    private LinearLayout box;

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            prefs = getSharedPreferences("cfg", Context.MODE_WORLD_READABLE);
        } catch (SecurityException e) {
            prefs = getSharedPreferences("cfg", MODE_PRIVATE);
            toast("Pehle LSPosed mein module enable karo, phir app dobara kholo");
        }
        build();
    }

    private void build() {
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFitsSystemWindows(true);
        box.setPadding(48, 48, 48, 48);
        Switch on = new Switch(this);
        on.setText("Custom animation");
        on.setChecked(prefs.getBoolean("on", false));
        on.setOnCheckedChangeListener((v, c) -> prefs.edit().putBoolean("on", c).apply());
        box.addView(on);
        for (Object[] p : PRESETS) {
            button((String) p[0], () -> {
                prefs.edit().putBoolean("on", true).putInt("speed", (int) p[1])
                        .putInt("damping", (int) p[2])
                        .putInt("blur", ((String) p[0]).startsWith("iOS") ? 45 : 0).apply();
                build();
            });
        }
        slider("Speed", "speed", 50, 150);
        slider("Damping (kam = zyada bounce)", "damping", 50, 150);
        slider("Home blur", "blur", 0, 80);
        button("Restart Launcher", () -> root("am force-stop com.transsion.launcher3"));
        button("Restart SystemUI", () -> root("pkill -f com.android.systemui"));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void button(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }

    private void slider(String title, String key, int min, int max) {
        TextView label = new TextView(this);
        SeekBar bar = new SeekBar(this);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(prefs.getInt(key, key.equals("blur") ? 0 : 100));
        label.setText(title + ": " + bar.getProgress());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int value, boolean user) {
                label.setText(title + ": " + value);
                prefs.edit().putInt(key, value).apply();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(label);
        box.addView(bar);
    }

    private void root(String command) {
        new Thread(() -> {
            boolean ok;
            try {
                ok = Runtime.getRuntime().exec(new String[]{"su", "-c", command}).waitFor() == 0;
            } catch (Exception e) {
                ok = false;
            }
            String msg = ok ? "Restart ho gaya" : "Fail: root permission check karo";
            runOnUiThread(() -> toast(msg));
        }).start();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}

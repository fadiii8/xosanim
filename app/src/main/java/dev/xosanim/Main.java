package dev.xosanim;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;

public class Main extends Activity {
    // name, subtitle, move ms, size ms, bounce, blur, blur ms
    private static final Object[][] PRESETS = {
        {"iOS 27", "Fluid aur bouncy", 360, 320, 55, 55, 260},
        {"ColorOS 17", "Fast aur fluid", 330, 300, 15, 32, 200},
        {"OxygenOS", "Tez aur crisp", 320, 290, 18, 25, 220}
    };
    private static final int CARD = 0xFF1C1C22, ACCENT = 0xFF4F7CFF, DIM = 0xFF9A9AA8;
    private SharedPreferences prefs;
    private LinearLayout page;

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
        page = column();
        page.setPadding(dp(18), dp(24), dp(18), dp(24));
        text(page, "XOS Anim", 30, Color.WHITE);
        text(page, "Launcher animations", 14, DIM);

        LinearLayout main = card();
        Switch on = new Switch(this);
        on.setText("Custom animation");
        on.setTextSize(17);
        on.setTextColor(Color.WHITE);
        on.setChecked(prefs.getBoolean("on", false));
        on.setOnCheckedChangeListener((v, c) -> prefs.edit().putBoolean("on", c).apply());
        main.addView(on);

        String active = prefs.getString("preset", "");
        for (Object[] p : PRESETS) {
            boolean picked = p[0].equals(active);
            button(page, p[0] + "\n" + p[1], picked ? ACCENT : CARD, 68, () -> {
                prefs.edit().putBoolean("on", true).putString("preset", (String) p[0])
                        .putInt("move", (int) p[2]).putInt("size", (int) p[3])
                        .putInt("bounce", (int) p[4]).putInt("blur", (int) p[5])
                        .putInt("blurMs", (int) p[6]).putInt("speed", 100).apply();
                build();
            });
        }

        LinearLayout tune = card();
        slider(tune, "Speed", "speed", 50, 160, 100);
        slider(tune, "Bounce", "bounce", 0, 100, 40);
        slider(tune, "Home blur", "blur", 0, 80, 0);

        button(page, "Restart Launcher", ACCENT, 54,
                () -> root("am force-stop com.transsion.launcher3"));
        button(page, "Restart SystemUI", CARD, 54, () -> root("pkill -f com.android.systemui"));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0D0D11);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(20));
        return d;
    }

    private void add(LinearLayout parent, android.view.View v, int height) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, height);
        lp.topMargin = dp(12);
        parent.addView(v, lp);
    }

    private LinearLayout card() {
        LinearLayout c = column();
        c.setBackground(round(CARD));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        add(page, c, -2);
        return c;
    }

    private TextView text(LinearLayout parent, String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        parent.addView(t);
        return t;
    }

    private void button(LinearLayout parent, String label, int color, int height, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setBackground(round(color));
        b.setStateListAnimator(null);
        b.setOnClickListener(v -> action.run());
        add(parent, b, dp(height));
    }

    private void slider(LinearLayout parent, String title, String key, int min, int max, int def) {
        TextView label = text(parent, title, 15, Color.WHITE);
        SeekBar bar = new SeekBar(this);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(prefs.getInt(key, def));
        label.setText(title + "  " + bar.getProgress());
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int value, boolean user) {
                label.setText(title + "  " + value);
                prefs.edit().putInt(key, value).apply();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(44)));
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

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_LONG).show();
    }
}

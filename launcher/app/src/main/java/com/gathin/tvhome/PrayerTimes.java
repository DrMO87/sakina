package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;

/**
 * Prayer times for where the TV is (ArabicBar's location), on every Home design. Times come from the Aladhan API
 * (calculation method chosen at setup), are cached per day and place, and the next prayer is highlighted with a countdown.
 */
final class PrayerTimes {
    private static final String[] NAMES = {"\u0627\u0644\u0641\u062C\u0631", "\u0627\u0644\u0638\u0647\u0631",
            "\u0627\u0644\u0639\u0635\u0631", "\u0627\u0644\u0645\u063A\u0631\u0628", "\u0627\u0644\u0639\u0634\u0627\u0621"};
    private static final String[] KEYS = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};

    private static PrayerTimes inst;

    private final Context ctx;
    private final float dens;
    private final LinearLayout box;
    private final TextView[] name = new TextView[5], time = new TextView[5];
    private final TextView next;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final int[] minutes = new int[5];
    private boolean have;
    private String loadedKey = "";
    private boolean fetching;
    private int width = 520;

    static void design(int d, boolean animate) {
        if (inst != null) inst.place(d, animate);
    }

    static void attach(FrameLayout root) {
        if (inst != null) inst.ui.removeCallbacks(inst.tick);
        inst = new PrayerTimes(root);
    }

    private PrayerTimes(FrameLayout root) {
        ctx = root.getContext();
        dens = ctx.getResources().getDisplayMetrics().density;
        Typeface face = UiFont.get(ctx, R.string.font_medium);
        box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x66101018);
        bg.setCornerRadius(16 * dens);
        box.setBackground(bg);
        int p = Math.round(8 * dens);
        box.setPadding(p, p, p, Math.round(12 * dens));
        box.setFocusable(false);
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < 5; i++) {
            LinearLayout cell = new LinearLayout(ctx);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            name[i] = text(face, 15, 0xFFBDBDC7);
            name[i].setText(NAMES[i]);
            time[i] = text(face, 17, Color.WHITE);
            time[i].setText("--:--");
            cell.addView(name[i]);
            cell.addView(time[i]);
            row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroupWrap(), 1f));
        }
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        next = text(face, 14, 0xFFFFD27A);
        box.addView(next, new LinearLayout.LayoutParams(-2, -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(width * dens), -2,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        root.addView(box, Math.min(root.getChildCount(), 3), lp);
        place(HomeDesign.get(ctx), false);
        ui.post(tick);
    }

    private static int ViewGroupWrap() { return -2; }

    private TextView text(Typeface face, int sp, int color) {
        TextView t = new TextView(ctx);
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        return t;
    }

    /** Where the strip sits in each design: C, A, B, D. */
    private void place(int d, boolean animate) {
        int g, w, top, side, sp, left = 0;
        switch (d) {
            case 2: g = Gravity.TOP | Gravity.RIGHT; w = 330; top = 410; side = 150; sp = 1; break;
            case 3: g = Gravity.TOP | Gravity.RIGHT; w = 440; top = 22; side = 150; sp = 0; break;
            default: g = Gravity.TOP | Gravity.LEFT; w = 322; top = 140; side = 0; sp = 1; left = 28; break;   // C and A
        }
        float k = sp == 1 ? 0.8f : 1f;
        for (int i = 0; i < 5; i++) {
            name[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 15 * k);
            time[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 17 * k);
        }
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14 * k);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) box.getLayoutParams();
        lp.gravity = g;
        lp.width = Math.round(w * dens);
        lp.topMargin = Math.round(top * dens);
        lp.rightMargin = Math.round(side * dens);
        lp.leftMargin = Math.round(left * dens);
        box.setLayoutParams(lp);
        if (animate) { box.setAlpha(0f); box.animate().alpha(1f).setDuration(420).start(); }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refreshIfNeeded();
            render();
            if (have) Takbir.check(ctx.getApplicationContext(), minutes);
            ui.postDelayed(this, 20000);
        }
    };

    private static String toArabic(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) b.append(c >= '0' && c <= '9' ? (char) ('\u0660' + (c - '0')) : c);
        return b.toString();
    }

    private static String fmt(int m) {
        int h = m / 60, mi = m % 60;
        String suffix = h >= 12 ? " \u0645" : " \u0635";
        h = h % 12;
        if (h == 0) h = 12;
        return toArabic(h + ":" + (mi < 10 ? "0" : "") + mi) + suffix;
    }

    private void render() {
        if (!have) { next.setText(""); return; }
        Calendar c = Calendar.getInstance();
        int now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int n = -1;
        for (int i = 0; i < 5; i++) if (minutes[i] > now) { n = i; break; }
        for (int i = 0; i < 5; i++) {
            time[i].setText(fmt(minutes[i]));
            boolean on = i == (n < 0 ? 0 : n);
            name[i].setTextColor(on ? 0xFFFFD27A : 0xFFBDBDC7);
            time[i].setTextColor(on ? 0xFFFFD27A : Color.WHITE);
        }
        int idx = n < 0 ? 0 : n;
        int diff = (n < 0 ? minutes[0] + 1440 : minutes[n]) - now;
        String left = (diff >= 60 ? toArabic((diff / 60) + "") + " \u0633 " : "") + toArabic((diff % 60) + "") + " \u062F";
        next.setText(NAMES[idx] + " \u0628\u0639\u062F " + left);
    }

    private void refreshIfNeeded() {
        Calendar c = Calendar.getInstance();
        final double lat = ArabicBar.lat(), lon = ArabicBar.lon();
        final String key = c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR) + "@"
                + Math.round(lat * 10) + "," + Math.round(lon * 10) + "," + Profile.method(ctx);
        if (key.equals(loadedKey) || fetching) return;
        SharedPreferences sp = ctx.getSharedPreferences("prayer", Context.MODE_PRIVATE);
        if (key.equals(sp.getString("key", ""))) {
            String[] t = sp.getString("times", "").split(",");
            if (t.length == 5 && apply(t)) { loadedKey = key; return; }
        }
        fetching = true;
        final int day = c.get(Calendar.DAY_OF_MONTH), mon = c.get(Calendar.MONTH) + 1, yr = c.get(Calendar.YEAR);
        new Thread(() -> {
            try {
                URL url = new URL("https://api.aladhan.com/v1/timings/" + day + "-" + mon + "-" + yr
                        + "?latitude=" + lat + "&longitude=" + lon + "&method=" + Profile.method(ctx));
                HttpURLConnection h = (HttpURLConnection) url.openConnection();
                h.setConnectTimeout(10000);
                h.setReadTimeout(15000);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                }
                JSONObject tm = new JSONObject(sb.toString()).getJSONObject("data").getJSONObject("timings");
                final String[] t = new String[5];
                for (int i = 0; i < 5; i++) t[i] = tm.getString(KEYS[i]).substring(0, 5);
                ui.post(() -> {
                    if (apply(t)) {
                        loadedKey = key;
                        ctx.getSharedPreferences("prayer", Context.MODE_PRIVATE).edit()
                                .putString("key", key).putString("times", String.join(",", t)).apply();
                        render();
                    }
                    fetching = false;
                });
            } catch (Exception e) {
                ui.post(() -> fetching = false);
            }
        }, "prayer").start();
    }

    private boolean apply(String[] t) {
        try {
            for (int i = 0; i < 5; i++) {
                String[] hm = t[i].trim().split(":");
                minutes[i] = Integer.parseInt(hm[0]) * 60 + Integer.parseInt(hm[1]);
            }
            have = true;
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
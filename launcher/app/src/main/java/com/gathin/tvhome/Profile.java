package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;

/** What the household chose at setup: family name, assistant name, city and prayer calculation method. */
final class Profile {
    private static final double DEFAULT_LAT = 30.0444, DEFAULT_LON = 31.2357;               // Cairo
    private static final String DEFAULT_CITY = "\u0627\u0644\u0642\u0627\u0647\u0631\u0629";
    private static final String DEFAULT_ASSISTANT = "\u0648\u0646\u064A\u0633";             // Wanis

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("profile", Context.MODE_PRIVATE);
    }

    static String family(Context c) { return prefs(c).getString("family", ""); }
    static String assistant(Context c) { return prefs(c).getString("assistant", DEFAULT_ASSISTANT); }
    static String city(Context c) { return prefs(c).getString("city", DEFAULT_CITY); }
    static boolean hasPlace(Context c) { return prefs(c).contains("lat") && prefs(c).contains("lon"); }
    static double lat(Context c) { return number(c, "lat", DEFAULT_LAT); }
    static double lon(Context c) { return number(c, "lon", DEFAULT_LON); }
    static int method(Context c) { return (int) number(c, "method", 5); }

    private static double number(Context c, String key, double fallback) {
        try {
            return Double.parseDouble(prefs(c).getString(key, ""));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static String greeting(Context c) {
        String f = family(c);
        return f.isEmpty() ? "\u0623\u0647\u0644\u0627 \u0628\u0643\u0645" : "\u0623\u0647\u0644\u0627 \u0622\u0644 " + f;
    }

    /** Takes the setup script's extras. Names arrive as base64 so Arabic survives the adb shell. */
    static void saveFromIntent(Context c, Intent intent) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (String k : new String[]{"family", "assistant", "city"}) {
            String v = intent.getStringExtra(k + "_b64");
            if (v == null) continue;
            try {
                String s = new String(Base64.decode(v, Base64.DEFAULT), StandardCharsets.UTF_8).trim();
                if (!s.isEmpty() && s.length() <= 40) e.putString(k, s);
            } catch (IllegalArgumentException ignored) { }
        }
        for (String k : new String[]{"lat", "lon", "method"}) {
            String v = intent.getStringExtra(k);
            if (v != null && v.matches("-?[0-9]{1,3}(\\.[0-9]+)?")) e.putString(k, v);
        }
        e.apply();
    }
}

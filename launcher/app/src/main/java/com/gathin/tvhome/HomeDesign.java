package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.widget.TextView;

/**
 * Whole-screen designs the Layout pill cycles through: 0 = C (top status bar, fan stack), 1 = A (centred clock,
 * cover-flow), 2 = B (side panel, app grid), 3 = D (ambient corner, chain row). Each part of the Home screen
 * (status bar, verse, app stack) places itself for the chosen design.
 */
final class HomeDesign {
    static final int COUNT = 4;
    private static final String[] LETTERS = {"\u062C", "\u0623", "\u0628", "\u062F"};
    private static int current = -1;
    private static View pill;

    private HomeDesign() { }

    static int get(Context c) {
        if (current < 0) {
            current = c.getSharedPreferences("home_ui", Context.MODE_PRIVATE).getInt("design", 0) % COUNT;
        }
        return current;
    }

    static void bindPill(View p) { pill = p; label(); }

    static void next(Context c) { set(c, (get(c) + 1) % COUNT, true); }

    static void set(Context c, int d, boolean animate) {
        current = d;
        c.getSharedPreferences("home_ui", Context.MODE_PRIVATE).edit().putInt("design", d).apply();
        ArabicBar.design(d, animate);
        QuranVerse.design(d, animate);
        AppStackView.design(d, animate);
        PrayerTimes.design(d, animate);
        label();
    }

    private static void label() {
        if (current < 0 || !(pill instanceof TextView)) return;
        ((TextView) pill).setText("\u0627\u0644\u062A\u0635\u0645\u064A\u0645 " + LETTERS[current]);
    }
}

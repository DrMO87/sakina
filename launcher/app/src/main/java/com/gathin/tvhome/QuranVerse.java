package com.gathin.tvhome;

import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * A fully voweled Quran verse under the Hijri date, in large Aref Ruqaa, with the surah and verse number small
 * beneath it. It changes every 20 minutes.
 */
final class QuranVerse {
    private static final String[][] VERSES = {
        {"\u0625\u0650\u0646\u064E\u0651 \u0645\u064E\u0639\u064E \u0671\u0644\u0652\u0639\u064F\u0633\u0652\u0631\u0650 \u064A\u064F\u0633\u0652\u0631\u064B\u0627", "\u0627\u0644\u0634\u0631\u062D \u0666"},
        {"\u0648\u064E\u0645\u064E\u0646 \u064A\u064E\u062A\u064E\u0648\u064E\u0643\u064E\u0651\u0644\u0652 \u0639\u064E\u0644\u064E\u0649 \u0671\u0644\u0644\u064E\u0651\u0647\u0650 \u0641\u064E\u0647\u064F\u0648\u064E \u062D\u064E\u0633\u0652\u0628\u064F\u0647\u064F\u06E5\u0653", "\u0627\u0644\u0637\u0644\u0627\u0642 \u0663"},
        {"\u0623\u064E\u0644\u064E\u0627 \u0628\u0650\u0630\u0650\u0643\u0652\u0631\u0650 \u0671\u0644\u0644\u064E\u0651\u0647\u0650 \u062A\u064E\u0637\u0652\u0645\u064E\u0626\u0650\u0646\u064F\u0651 \u0671\u0644\u0652\u0642\u064F\u0644\u064F\u0648\u0628\u064F", "\u0627\u0644\u0631\u0639\u062F \u0662\u0668"},
        {"\u0641\u064E\u0671\u0630\u0652\u0643\u064F\u0631\u064F\u0648\u0646\u0650\u0649\u0653 \u0623\u064E\u0630\u0652\u0643\u064F\u0631\u0652\u0643\u064F\u0645\u0652 \u0648\u064E\u0671\u0634\u0652\u0643\u064F\u0631\u064F\u0648\u0627\u06DF \u0644\u0650\u0649 \u0648\u064E\u0644\u064E\u0627 \u062A\u064E\u0643\u0652\u0641\u064F\u0631\u064F\u0648\u0646\u0650", "\u0627\u0644\u0628\u0642\u0631\u0629 \u0661\u0665\u0662"},
        {"\u0648\u064E\u0642\u064F\u0644 \u0631\u064E\u0651\u0628\u0650\u0651 \u0632\u0650\u062F\u0652\u0646\u0650\u0649 \u0639\u0650\u0644\u0652\u0645\u064B\u0627", "\u0637\u0647 \u0661\u0661\u0664"},
        {"\u0631\u064E\u0628\u064E\u0651\u0646\u064E\u0622 \u0621\u064E\u0627\u062A\u0650\u0646\u064E\u0627 \u0641\u0650\u0649 \u0671\u0644\u062F\u064F\u0651\u0646\u0652\u064A\u064E\u0627 \u062D\u064E\u0633\u064E\u0646\u064E\u0629\u064B \u0648\u064E\u0641\u0650\u0649 \u0671\u0644\u0652\u0640\u064E\u0654\u0627\u062E\u0650\u0631\u064E\u0629\u0650 \u062D\u064E\u0633\u064E\u0646\u064E\u0629\u064B \u0648\u064E\u0642\u0650\u0646\u064E\u0627 \u0639\u064E\u0630\u064E\u0627\u0628\u064E \u0671\u0644\u0646\u064E\u0651\u0627\u0631\u0650", "\u0627\u0644\u0628\u0642\u0631\u0629 \u0662\u0660\u0661"},
        {"\u0648\u064E\u0671\u0635\u0652\u0628\u0650\u0631\u0652 \u0648\u064E\u0645\u064E\u0627 \u0635\u064E\u0628\u0652\u0631\u064F\u0643\u064E \u0625\u0650\u0644\u064E\u0651\u0627 \u0628\u0650\u0671\u0644\u0644\u064E\u0651\u0647\u0650", "\u0627\u0644\u0646\u062D\u0644 \u0661\u0662\u0667"},
        {"\u0625\u0650\u0646\u064E\u0651 \u0671\u0644\u0644\u064E\u0651\u0647\u064E \u0645\u064E\u0639\u064E \u0671\u0644\u0635\u064E\u0651\u0640\u0670\u0628\u0650\u0631\u0650\u064A\u0646\u064E", "\u0627\u0644\u0628\u0642\u0631\u0629 \u0661\u0665\u0663"},
        {"\u0648\u064E\u0644\u064E\u0633\u064E\u0648\u0652\u0641\u064E \u064A\u064F\u0639\u0652\u0637\u0650\u064A\u0643\u064E \u0631\u064E\u0628\u064F\u0651\u0643\u064E \u0641\u064E\u062A\u064E\u0631\u0652\u0636\u064E\u0649\u0670\u0653", "\u0627\u0644\u0636\u062D\u0649 \u0665"},
        {"\u0648\u064E\u0646\u064E\u062D\u0652\u0646\u064F \u0623\u064E\u0642\u0652\u0631\u064E\u0628\u064F \u0625\u0650\u0644\u064E\u064A\u0652\u0647\u0650 \u0645\u0650\u0646\u0652 \u062D\u064E\u0628\u0652\u0644\u0650 \u0671\u0644\u0652\u0648\u064E\u0631\u0650\u064A\u062F\u0650", "\u0642 \u0661\u0666"},
        {"\u0671\u0644\u0644\u064E\u0651\u0647\u064F \u0646\u064F\u0648\u0631\u064F \u0671\u0644\u0633\u064E\u0651\u0645\u064E\u0640\u0670\u0648\u064E\u0670\u062A\u0650 \u0648\u064E\u0671\u0644\u0652\u0623\u064E\u0631\u0652\u0636\u0650", "\u0627\u0644\u0646\u0648\u0631 \u0663\u0665"},
        {"\u0648\u064E\u0631\u064E\u062D\u0652\u0645\u064E\u062A\u0650\u0649 \u0648\u064E\u0633\u0650\u0639\u064E\u062A\u0652 \u0643\u064F\u0644\u064E\u0651 \u0634\u064E\u0649\u0652\u0621\u064D", "\u0627\u0644\u0623\u0639\u0631\u0627\u0641 \u0661\u0665\u0666"},
        {"\u0648\u064E\u0647\u064F\u0648\u064E \u0645\u064E\u0639\u064E\u0643\u064F\u0645\u0652 \u0623\u064E\u064A\u0652\u0646\u064E \u0645\u064E\u0627 \u0643\u064F\u0646\u062A\u064F\u0645\u0652", "\u0627\u0644\u062D\u062F\u064A\u062F \u0664"},
        {"\u0633\u064E\u0644\u064E\u0640\u0670\u0645\u064C \u0642\u064E\u0648\u0652\u0644\u064B\u0627 \u0645\u0650\u0651\u0646 \u0631\u064E\u0651\u0628\u064D\u0651 \u0631\u064E\u0651\u062D\u0650\u064A\u0645\u064D", "\u064A\u0633 \u0665\u0668"},
        {"\u0625\u0650\u0646\u064E\u0651 \u0631\u064E\u0628\u0650\u0651\u0649 \u0642\u064E\u0631\u0650\u064A\u0628\u064C \u0645\u064F\u0651\u062C\u0650\u064A\u0628\u064C", "\u0647\u0648\u062F \u0666\u0661"},
        {"\u0648\u064E\u0642\u064F\u0648\u0644\u064F\u0648\u0627\u06DF \u0644\u0650\u0644\u0646\u064E\u0651\u0627\u0633\u0650 \u062D\u064F\u0633\u0652\u0646\u064B\u0627", "\u0627\u0644\u0628\u0642\u0631\u0629 \u0668\u0663"},
        {"\u0671\u062F\u0652\u0639\u064F\u0648\u0646\u0650\u0649\u0653 \u0623\u064E\u0633\u0652\u062A\u064E\u062C\u0650\u0628\u0652 \u0644\u064E\u0643\u064F\u0645\u0652", "\u063A\u0627\u0641\u0631 \u0666\u0660"},
    };
    private static final long PERIOD_MS = 20L * 60 * 1000;

    private static View boxRef;
    private static FrameLayout.LayoutParams boxLp;
    private static float boxDens = 2f;
    private static TextView verseRef;

    private QuranVerse() { }

    private static float scale = 1f;
    private static String curText = "";

    /** Places the verse for a design: 0 C under the Hijri date, 1 A below the centred clock, 2 B in the side panel, 3 D bottom left. */
    static void design(int d, boolean animate) {
        if (boxRef == null) return;
        int dd = Math.round(boxDens);
        int g = Gravity.TOP | Gravity.CENTER_HORIZONTAL, w = FrameLayout.LayoutParams.MATCH_PARENT;
        int l = 120, t = 150, r = 120, b = 0;
        scale = 1f;
        if (d == 1) { t = 226; scale = 0.8f; }
        else if (d == 2) { g = Gravity.TOP | Gravity.RIGHT; w = Math.round(300 * boxDens); l = 0; t = 310; r = 180; scale = 0.72f; }
        else if (d == 3) { g = Gravity.BOTTOM | Gravity.LEFT; w = Math.round(560 * boxDens); l = 40; t = 0; r = 0; b = 36; scale = 0.9f; }
        boxLp.gravity = g;
        boxLp.width = w;
        boxLp.setMargins(Math.round(l * boxDens), Math.round(t * boxDens), Math.round(r * boxDens), Math.round(b * boxDens));
        boxRef.setLayoutParams(boxLp);
        if (verseRef != null && !curText.isEmpty()) fit(verseRef, curText);
        if (animate) { boxRef.setAlpha(0f); boxRef.animate().alpha(1f).setDuration(500).start(); }
    }

    private static void fit(TextView verse, String text) {
        curText = text;
        float base = text.length() > 45 ? 27 : text.length() > 30 ? 31 : 34;
        verse.setTextSize(TypedValue.COMPLEX_UNIT_SP, base * scale);
    }
    private static int index() {
        return (int) ((Calendar.getInstance().getTimeInMillis() / PERIOD_MS) % VERSES.length);
    }

    static void attach(final FrameLayout root) {
        if (root == null) return;
        final float dens = root.getResources().getDisplayMetrics().density;
        final android.content.Context ctx = root.getContext();
        android.graphics.Typeface face = null;
        try { face = root.getResources().getFont(R.font.aref_ruqaa_bold); } catch (Exception ignored) { }

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setFocusable(false);
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        final TextView verse = new TextView(ctx);
        verse.setGravity(Gravity.CENTER);
        verse.setTextColor(0xFFF3E3B0);
        verse.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        verse.setLineSpacing(0, 1.3f);
        verse.setTextDirection(View.TEXT_DIRECTION_RTL);
        verse.setShadowLayer(14f, 0f, 2f, 0xAA000000);
        if (face != null) verse.setTypeface(face);

        final TextView ref = new TextView(ctx);
        ref.setGravity(Gravity.CENTER);
        ref.setTextColor(0xB3F3E3B0);
        ref.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        ref.setTextDirection(View.TEXT_DIRECTION_RTL);
        if (face != null) ref.setTypeface(face);

        box.addView(verse, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rl.topMargin = Math.round(2 * dens);
        box.addView(ref, rl);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = Math.round(150 * dens);
        lp.leftMargin = Math.round(120 * dens);
        lp.rightMargin = Math.round(120 * dens);
        root.addView(box, 1, lp);
        boxRef = box;
        boxLp = lp;
        boxDens = dens;
        verseRef = verse;
        design(HomeDesign.get(ctx), false);

        final Handler h = new Handler(Looper.getMainLooper());
        final int[] shown = {-1};
        final Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            final int i = index();
            if (i != shown[0]) {
                fit(verse, VERSES[i][0]);
                if (shown[0] < 0) {
                    verse.setText("\uFD3F" + VERSES[i][0] + "\uFD3E");
                    ref.setText(VERSES[i][1]);
                } else {
                    box.animate().alpha(0f).setDuration(600).withEndAction(() -> {
                        verse.setText("\uFD3F" + VERSES[i][0] + "\uFD3E");
                        ref.setText(VERSES[i][1]);
                        box.animate().alpha(1f).setDuration(600).start();
                    }).start();
                }
                shown[0] = i;
            }
            h.postDelayed(tick[0], 30000);
        };
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { h.post(tick[0]); }
            @Override public void onViewDetachedFromWindow(View v) { h.removeCallbacks(tick[0]); }
        });
        h.post(tick[0]);
    }
}


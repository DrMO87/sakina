package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.Calendar;

/**
 * Arabic top status bar for the Home header: weather (left), date (centre), clock (right), all in
 * Aref Ruqaa with Arabic-Indic digits. It replaces the header's own children inside the left block
 * and refreshes the clock every minute and the weather every 30 minutes (Open-Meteo, no key).
 */
final class ArabicBar {
    private double lat, lon;
    /** The place the bar (and prayer times) use: the TV's own fix when there is one, else the default city. */
    static double lat() { return inst != null ? inst.lat : 30.0444; }
    static double lon() { return inst != null ? inst.lon : 31.2357; }
    private String city;
    private TextView welcomeLine;

    /** Uses the TV's own last known location when it has one (network, GPS or passive), else Port Said. */
    @SuppressWarnings("MissingPermission")
    private void resolveLocation() {
        lat = Profile.lat(context);
        lon = Profile.lon(context);
        city = Profile.city(context);
        if (Profile.hasPlace(context)) return;   // the city chosen at setup wins over the TV's own fix
        try {
            if (context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            android.location.LocationManager lm = (android.location.LocationManager)
                    context.getSystemService(Context.LOCATION_SERVICE);
            android.location.Location best = null;
            for (String p : lm.getProviders(true)) {
                android.location.Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best == null) return;
            lat = best.getLatitude();
            lon = best.getLongitude();
            String name = null;
            try {
                if (android.location.Geocoder.isPresent()) {
                    java.util.List<android.location.Address> a = new android.location.Geocoder(context,
                            new java.util.Locale("ar")).getFromLocation(lat, lon, 1);
                    if (a != null && !a.isEmpty()) {
                        name = a.get(0).getLocality();
                        if (name == null) name = a.get(0).getSubAdminArea();
                        if (name == null) name = a.get(0).getAdminArea();
                    }
                }
            } catch (Exception ignored) { }
            city = name != null ? name : "\u0645\u0648\u0642\u0639\u0643";
        } catch (Exception ignored) { }
    }

    private static final String[] DAYS = {"\u0627\u0644\u0623\u062D\u062F", "\u0627\u0644\u0627\u062B\u0646\u064A\u0646",
            "\u0627\u0644\u062B\u0644\u0627\u062B\u0627\u0621", "\u0627\u0644\u0623\u0631\u0628\u0639\u0627\u0621",
            "\u0627\u0644\u062E\u0645\u064A\u0633", "\u0627\u0644\u062C\u0645\u0639\u0629", "\u0627\u0644\u0633\u0628\u062A"};
    private static final String[] MONTHS = {"\u064A\u0646\u0627\u064A\u0631", "\u0641\u0628\u0631\u0627\u064A\u0631",
            "\u0645\u0627\u0631\u0633", "\u0623\u0628\u0631\u064A\u0644", "\u0645\u0627\u064A\u0648", "\u064A\u0648\u0646\u064A\u0648",
            "\u064A\u0648\u0644\u064A\u0648", "\u0623\u063A\u0633\u0637\u0633", "\u0633\u0628\u062A\u0645\u0628\u0631",
            "\u0623\u0643\u062A\u0648\u0628\u0631", "\u0646\u0648\u0641\u0645\u0628\u0631", "\u062F\u064A\u0633\u0645\u0628\u0631"};
    private static final String[] HIJRI = {"\u0645\u062D\u0631\u0645", "\u0635\u0641\u0631",
            "\u0631\u0628\u064A\u0639 \u0627\u0644\u0623\u0648\u0644", "\u0631\u0628\u064A\u0639 \u0627\u0644\u0622\u062E\u0631",
            "\u062C\u0645\u0627\u062F\u0649 \u0627\u0644\u0623\u0648\u0644\u0649", "\u062C\u0645\u0627\u062F\u0649 \u0627\u0644\u0622\u062E\u0631\u0629",
            "\u0631\u062C\u0628", "\u0634\u0639\u0628\u0627\u0646", "\u0631\u0645\u0636\u0627\u0646",
            "\u0634\u0648\u0627\u0644", "\u0630\u0648 \u0627\u0644\u0642\u0639\u062F\u0629", "\u0630\u0648 \u0627\u0644\u062D\u062C\u0629"};

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView clock, ampm, dateLine, hijriLine, temp, weatherLine;
    private final View root;
    private boolean running;

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            updateTime();
            long now = System.currentTimeMillis();
            handler.postDelayed(this, 60_000L - (now % 60_000L) + 50L);
        }
    };
    private final Runnable weatherTick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            fetchWeather();
        }
    };

    /** Hides the header's own views inside {@code block} and puts the Arabic bar in their place. */
    static void attach(LinearLayout block) {
        for (int i = 0; i < block.getChildCount(); i++) block.getChildAt(i).setVisibility(View.GONE);
        ArabicBar bar = new ArabicBar(block.getContext());
        block.addView(bar.root, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        inst = bar;
        View rv = block.getRootView().findViewById(R.id.root);
        if (rv instanceof android.widget.FrameLayout) bar.buildOverlay((android.widget.FrameLayout) rv);
        block.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { bar.start(); }
            @Override public void onViewDetachedFromWindow(View v) { bar.stop(); }
        });
        if (block.isAttachedToWindow()) bar.start();

        // Option C: the bar spans the whole width, and the Inputs / Wi-Fi / Settings pills drop below it.
        ViewGroup.LayoutParams lp = block.getLayoutParams();
        if (lp instanceof android.widget.RelativeLayout.LayoutParams) {
            android.widget.RelativeLayout.LayoutParams rlp = (android.widget.RelativeLayout.LayoutParams) lp;
            rlp.removeRule(android.widget.RelativeLayout.START_OF);
            rlp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            rlp.setMarginEnd(0);
            block.setLayoutParams(rlp);
        }
        View buttons = block.getRootView().findViewById(R.id.topButtons);
        if (buttons != null && buttons.getLayoutParams() instanceof android.widget.RelativeLayout.LayoutParams) {
            android.widget.RelativeLayout.LayoutParams tlp =
                    (android.widget.RelativeLayout.LayoutParams) buttons.getLayoutParams();
            tlp.removeRule(android.widget.RelativeLayout.ALIGN_BOTTOM);
            tlp.removeRule(android.widget.RelativeLayout.ALIGN_TOP);
            tlp.addRule(android.widget.RelativeLayout.BELOW, R.id.leftBlock);
            tlp.addRule(android.widget.RelativeLayout.ALIGN_PARENT_END);
            tlp.topMargin = bar.dp(18);
            tlp.bottomMargin = 0;
            buttons.setLayoutParams(tlp);
            if (buttons instanceof LinearLayout) bar.makeSidebar((LinearLayout) buttons);
        }
        bar.applyDesign(HomeDesign.get(block.getContext()), false);
    }

    private static ArabicBar inst;

    static void design(int d, boolean animate) { if (inst != null) inst.applyDesign(d, animate); }

    // ---- Alternative designs (A centred clock, B side panel, D ambient corner) use this overlay. ----
    private android.widget.FrameLayout ov;
    private LinearLayout oTimeBox, oWx;
    private TextView oWelcome, oClock, oAmpm, oDate, oHijri, oTemp, oWeather;
    private View oDivider;

    private void buildOverlay(android.widget.FrameLayout rootFrame) {
        Typeface regular = context.getResources().getFont(R.font.aref_ruqaa_regular);
        Typeface bold = context.getResources().getFont(R.font.aref_ruqaa_bold);
        ov = new android.widget.FrameLayout(context);
        ov.setClipChildren(false);
        ov.setFocusable(false);
        ov.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        oWelcome = text(context, bold, 24, 0xFFF3E3B0, Gravity.CENTER_HORIZONTAL);
        oWelcome.setText(Profile.greeting(context));
        oClock = text(context, bold, 60, Color.WHITE, Gravity.RIGHT);
        oAmpm = text(context, regular, 18, 0xCCFFFFFF, Gravity.LEFT);
        oAmpm.setPadding(dp(8), 0, 0, dp(8));
        oTimeBox = new LinearLayout(context);
        oTimeBox.setOrientation(LinearLayout.HORIZONTAL);
        oTimeBox.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        oTimeBox.setGravity(Gravity.BOTTOM);
        oTimeBox.addView(oClock);
        oTimeBox.addView(oAmpm);
        oDate = text(context, bold, 26, Color.WHITE, Gravity.RIGHT);
        oHijri = text(context, regular, 19, 0xB3FFFFFF, Gravity.RIGHT);
        oTemp = text(context, bold, 32, Color.WHITE, Gravity.RIGHT);
        oWeather = text(context, regular, 19, 0xCCFFFFFF, Gravity.RIGHT);
        oWx = new LinearLayout(context);
        oWx.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        oWx.addView(oTemp);
        oWx.addView(oWeather);
        oDivider = new View(context);
        oDivider.setBackgroundColor(0x55F3E3B0);
        ov.addView(oDivider);
        ov.addView(oWelcome);
        ov.addView(oTimeBox);
        ov.addView(oDate);
        ov.addView(oHijri);
        ov.addView(oWx);
        ov.setVisibility(View.GONE);
        rootFrame.addView(ov, Math.min(2, rootFrame.getChildCount()), new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        syncOverlay();
    }

    private void syncOverlay() {
        if (ov == null) return;
        oClock.setText(clock.getText());
        oAmpm.setText(ampm.getText());
        oDate.setText(dateLine.getText());
        oHijri.setText(hijriLine.getText());
        oTemp.setText(temp.getText());
        oWeather.setText(weatherLine.getText());
    }

    private void put(View v, int gravity, int l, int t, int r, int b, int widthDp) {
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                widthDp > 0 ? dp(widthDp) : ViewGroup.LayoutParams.WRAP_CONTENT,
                v == oDivider ? Math.max(1, dp(1)) : ViewGroup.LayoutParams.WRAP_CONTENT, gravity);
        lp.setMargins(dp(l), dp(t), dp(r), dp(b));
        v.setLayoutParams(lp);
    }

    private void sizes(int welcome, int clockSp, int date, int hijri, int tempSp, int wx, int g) {
        oWelcome.setTextSize(TypedValue.COMPLEX_UNIT_SP, welcome);
        oClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, clockSp);
        oDate.setTextSize(TypedValue.COMPLEX_UNIT_SP, date);
        oHijri.setTextSize(TypedValue.COMPLEX_UNIT_SP, hijri);
        oTemp.setTextSize(TypedValue.COMPLEX_UNIT_SP, tempSp);
        oWeather.setTextSize(TypedValue.COMPLEX_UNIT_SP, wx);
        oWelcome.setGravity(g);
        oDate.setGravity(g);
        oHijri.setGravity(g);
        oTemp.setGravity(g);
        oWeather.setGravity(g);
    }

    private void applyDesign(int d, boolean animate) {
        if (ov == null) return;
        boolean c = d == 0;
        root.setVisibility(c ? View.VISIBLE : View.GONE);
        ov.setVisibility(c ? View.GONE : View.VISIBLE);
        if (c) return;
        final int TOP = Gravity.TOP, BOT = Gravity.BOTTOM, CEN = Gravity.CENTER_HORIZONTAL;
        oDivider.setVisibility(View.GONE);
        oWx.setBackground(null);
        oWx.setPadding(0, 0, 0, 0);
        if (d == 1) {
            // A: centred clock.
            sizes(24, 66, 26, 19, 28, 19, Gravity.CENTER_HORIZONTAL);
            oWx.setOrientation(LinearLayout.HORIZONTAL);
            oWx.setGravity(Gravity.CENTER_VERTICAL);
            oWeather.setPadding(dp(10), 0, 0, 0);
            put(oWelcome, TOP | CEN, 0, 8, 0, 0, 0);
            put(oTimeBox, TOP | CEN, 0, 30, 0, 0, 0);
            put(oDate, TOP | CEN, 0, 120, 0, 0, 0);
            put(oHijri, TOP | CEN, 0, 150, 0, 0, 0);
            put(oWx, TOP | CEN, 0, 176, 0, 0, 0);
            android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
            pill.setColor(0x26FFFFFF);
            pill.setCornerRadius(dp(22));
            oWx.setBackground(pill);
            oWx.setPadding(dp(16), dp(4), dp(16), dp(4));
        } else if (d == 2) {
            // B: side panel on the right, apps on the left.
            sizes(24, 60, 26, 19, 38, 19, Gravity.RIGHT);
            oWx.setOrientation(LinearLayout.VERTICAL);
            oWx.setGravity(Gravity.RIGHT);
            oWeather.setPadding(0, 0, 0, 0);
            int rm = 180;
            put(oWelcome, TOP | Gravity.RIGHT, 0, 20, rm, 0, 0);
            put(oTimeBox, TOP | Gravity.RIGHT, 0, 46, rm, 0, 0);
            put(oDate, TOP | Gravity.RIGHT, 0, 130, rm, 0, 0);
            put(oHijri, TOP | Gravity.RIGHT, 0, 162, rm, 0, 0);
            oDivider.setVisibility(View.VISIBLE);
            put(oDivider, TOP | Gravity.RIGHT, 0, 198, rm, 0, 300);
            put(oWx, TOP | Gravity.RIGHT, 0, 208, rm, 0, 0);
        } else {
            // D: ambient corner, the clock sits low on the right.
            sizes(26, 64, 24, 18, 28, 18, Gravity.RIGHT);
            oWx.setOrientation(LinearLayout.HORIZONTAL);
            oWx.setGravity(Gravity.CENTER_VERTICAL);
            oWeather.setPadding(dp(10), 0, 0, 0);
            put(oWelcome, TOP | Gravity.LEFT, 40, 18, 0, 0, 0);
            put(oWx, BOT | Gravity.RIGHT, 0, 0, 36, 20, 0);
            put(oHijri, BOT | Gravity.RIGHT, 0, 0, 36, 62, 0);
            put(oDate, BOT | Gravity.RIGHT, 0, 0, 36, 90, 0);
            put(oTimeBox, BOT | Gravity.RIGHT, 0, 0, 36, 124, 0);
        }
        syncOverlay();
        if (animate) { ov.setAlpha(0f); ov.animate().alpha(1f).setDuration(420).start(); } else ov.setAlpha(1f);
    }

    /**
     * Turns the pill row into a thin vertical sidebar on the right: icons only, and the pill that has focus
     * slides open to show its name, then folds back when focus leaves.
     */
    private void makeSidebar(LinearLayout side) {
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.END);
        final int closedWidth = dp(60);
        final int closedPad = dp(18);
        java.util.ArrayList<View> shown = new java.util.ArrayList<>();
        for (int i = 0; i < side.getChildCount(); i++) {
            View child = side.getChildAt(i);
            if (child.getVisibility() != View.GONE) shown.add(child);
            if (!(child instanceof TextView)) continue;
            final TextView pill = (TextView) child;
            if (pill.getId() == R.id.btnChat || pill.getId() == R.id.btnLayout) pill.setTypeface(context.getResources().getFont(R.font.aref_ruqaa_bold));
            LinearLayout.LayoutParams plp = (LinearLayout.LayoutParams) pill.getLayoutParams();
            plp.setMarginStart(0);
            plp.setMarginEnd(0);
            plp.bottomMargin = dp(10);
            plp.gravity = Gravity.END;
            pill.setLayoutParams(plp);
            final int openStart = pill.getPaddingStart();
            final int openEnd = pill.getPaddingEnd();
            pill.setEllipsize(null);
            final Runnable fold = () -> {
                pill.setPaddingRelative(closedPad, pill.getPaddingTop(), closedPad, pill.getPaddingBottom());
                pill.setMaxWidth(closedWidth);
                pill.setTextScaleX(0.01f);
            };
            final Runnable open = () -> {
                pill.setPaddingRelative(openStart, pill.getPaddingTop(), openEnd, pill.getPaddingBottom());
                pill.setMaxWidth(Integer.MAX_VALUE);
                pill.setTextScaleX(1f);
            };
            fold.run();
            final View.OnFocusChangeListener previous = pill.getOnFocusChangeListener();
            pill.setOnFocusChangeListener((v, has) -> {
                if (has) open.run(); else fold.run();
                if (previous != null) previous.onFocusChange(v, has);
            });
        }
        // Up and down walk the sidebar; down from the last pill goes on to the app grid.
        for (int i = 0; i < shown.size(); i++) {
            View v = shown.get(i);
            if (v.getId() == View.NO_ID) v.setId(View.generateViewId());
        }
        for (int i = 0; i < shown.size(); i++) {
            View v = shown.get(i);
            if (i > 0) v.setNextFocusUpId(shown.get(i - 1).getId());
            if (i < shown.size() - 1) v.setNextFocusDownId(shown.get(i + 1).getId());
        }
    }

    private ArabicBar(Context context) {
        this.context = context;
        Typeface regular = context.getResources().getFont(R.font.aref_ruqaa_regular);
        Typeface bold = context.getResources().getFont(R.font.aref_ruqaa_bold);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root = row;

        LinearLayout weather = column(context, Gravity.LEFT);
        temp = text(context, bold, 40, Color.WHITE, Gravity.LEFT);
        weatherLine = text(context, regular, 19, 0xCCFFFFFF, Gravity.LEFT);
        weather.addView(temp);
        weather.addView(weatherLine);

        LinearLayout date = column(context, Gravity.CENTER_HORIZONTAL);
        welcomeLine = text(context, bold, 26, 0xFFF3E3B0, Gravity.CENTER_HORIZONTAL);
        welcomeLine.setText(Profile.greeting(context));
        welcomeLine.setPadding(0, 0, 0, dp(4));
        dateLine = text(context, bold, 26, Color.WHITE, Gravity.CENTER_HORIZONTAL);
        hijriLine = text(context, regular, 19, 0xB3FFFFFF, Gravity.CENTER_HORIZONTAL);
        date.addView(welcomeLine);
        date.addView(dateLine);
        date.addView(hijriLine);

        LinearLayout time = new LinearLayout(context);
        time.setOrientation(LinearLayout.HORIZONTAL);
        time.setGravity(Gravity.BOTTOM | Gravity.RIGHT);
        clock = text(context, bold, 60, Color.WHITE, Gravity.RIGHT);
        ampm = text(context, regular, 18, 0xCCFFFFFF, Gravity.LEFT);
        ampm.setPadding(dp(8), 0, 0, dp(6));
        time.addView(clock);
        time.addView(ampm);

        // Equal outer columns, so the date column is centred on the screen and the verse can share its centre.
        row.addView(weather, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(date, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
        row.addView(time, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        temp.setText("\u2014\u00B0");
        city = Profile.city(context);
        lat = Profile.lat(context);
        lon = Profile.lon(context);
        weatherLine.setText(city);
        updateTime();
    }

    private LinearLayout column(Context c, int gravity) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(gravity);
        return l;
    }

    private TextView text(Context c, Typeface face, int sp, int color, int gravity) {
        TextView t = new TextView(c);
        t.setTypeface(face);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(gravity);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }

    private void start() {
        if (running) return;
        running = true;
        handler.removeCallbacks(clockTick);
        handler.post(clockTick);
        handler.post(weatherTick);
    }

    private void stop() {
        running = false;
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(weatherTick);
    }

    private void updateTime() {
        if (welcomeLine != null) welcomeLine.setText(Profile.greeting(context));
        if (oWelcome != null) oWelcome.setText(Profile.greeting(context));
        Calendar c = Calendar.getInstance();
        boolean h24 = DateFormat.is24HourFormat(context);
        int h = c.get(Calendar.HOUR_OF_DAY);
        int m = c.get(Calendar.MINUTE);
        int shown = h24 ? h : (h % 12 == 0 ? 12 : h % 12);
        clock.setText(digits(String.format(java.util.Locale.US, h24 ? "%02d:%02d" : "%d:%02d", shown, m)));
        ampm.setText(h24 ? "" : (h < 12 ? "\u0635" : "\u0645"));

        dateLine.setText(digits(DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + "\u060C " + c.get(Calendar.DAY_OF_MONTH) + " "
                + MONTHS[c.get(Calendar.MONTH)] + " " + c.get(Calendar.YEAR)));
        try {
            HijrahDate hd = HijrahDate.now();
            hijriLine.setText(digits(hd.get(ChronoField.DAY_OF_MONTH) + " "
                    + HIJRI[hd.get(ChronoField.MONTH_OF_YEAR) - 1] + " "
                    + hd.get(ChronoField.YEAR) + " \u0647\u0640"));
        } catch (RuntimeException e) {
            hijriLine.setText("");
        }
        syncOverlay();
    }

    private void fetchWeather() {
        new Thread(() -> {
            String tempText = null, lineText = null;
            try {
                resolveLocation();
                URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code,wind_speed_10m&timezone=auto");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                } finally {
                    conn.disconnect();
                }
                JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
                long t = Math.round(cur.getDouble("temperature_2m"));
                long wind = Math.round(cur.getDouble("wind_speed_10m"));
                tempText = digits(t + "\u00B0");
                lineText = city + " \u00B7 " + condition(cur.getInt("weather_code"));
            } catch (Exception e) {
                // Keep what is on screen and try again soon.
            }
            final String tt = tempText, ll = lineText;
            handler.post(() -> {
                if (tt != null) {
                    temp.setText(tt);
                    weatherLine.setText(ll);
                    syncOverlay();
                }
                if (running) {
                    handler.removeCallbacks(weatherTick);
                    handler.postDelayed(weatherTick, tt != null ? 30 * 60_000L : 5 * 60_000L);
                }
            });
        }, "arabic-bar-weather").start();
    }

    /** WMO weather code to Arabic. */
    private static String condition(int code) {
        if (code == 0) return "\u0635\u0627\u0641\u064D";
        if (code <= 2) return "\u063A\u0627\u0626\u0645 \u062C\u0632\u0626\u064A\u0627\u064B";
        if (code == 3) return "\u063A\u0627\u0626\u0645";
        if (code <= 48) return "\u0636\u0628\u0627\u0628";
        if (code <= 57) return "\u0631\u0630\u0627\u0630";
        if (code <= 67) return "\u0645\u0637\u0631";
        if (code <= 77) return "\u062B\u0644\u062C";
        if (code <= 82) return "\u0632\u062E\u0627\u062A \u0645\u0637\u0631";
        if (code <= 86) return "\u0632\u062E\u0627\u062A \u062B\u0644\u062C";
        return "\u0639\u0627\u0635\u0641\u0629 \u0631\u0639\u062F\u064A\u0629";
    }

    /** Western digits to Arabic-Indic digits. */
    private static String digits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            sb.append(ch >= '0' && ch <= '9' ? (char) ('\u0660' + (ch - '0')) : ch);
        }
        return sb.toString();
    }
}


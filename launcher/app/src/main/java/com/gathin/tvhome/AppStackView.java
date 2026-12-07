package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * All the apps in one 3D stack: cards that slide behind and into each other, the focused one in front. It sits
 * in the free space left of the sidebar and replaces the tile grid, which stays hidden but keeps the app list
 * and the launching.
 */
final class AppStackView extends FrameLayout {
    private static AppStackView instance;

    private final AppAdapter adapter;
    private final Runnable toSidebar;
    private final List<AppAdapter.Entry> entries = new ArrayList<>();
    private final List<View> cards = new ArrayList<>();
    private final TextView label;
    private final float dens;
    private int cur;
    private int[] order = new int[0];

    /** Stack style: 0 fan, 1 chain, 2 cover-flow, 3 grid. Set by the whole-screen design. */
    private int mode;
    private int cols = 4;
    private int designNo;

    /** C = fan at the bottom, A = cover-flow, B = grid on the left, D = chain row along the top. */
    static void design(int d, boolean animate) {
        if (instance != null) instance.applyDesign(d, animate);
    }

    private void applyDesign(int d, boolean animate) {
        designNo = d;
        mode = d == 1 ? 2 : d == 2 ? 3 : d == 3 ? 1 : 0;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        if (lp == null) return;
        lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
        lp.height = Math.round(250 * dens);
        lp.gravity = Gravity.BOTTOM;
        lp.leftMargin = Math.round(56 * dens);
        lp.rightMargin = Math.round(140 * dens);
        lp.topMargin = 0;
        lp.bottomMargin = Math.round(14 * dens);
        float ty = 0f;
        if (d == 1) ty = -4f * dens;
        if (d == 2) {
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            lp.height = Math.round(480 * dens);
            lp.leftMargin = Math.round(28 * dens);
            lp.rightMargin = Math.round(490 * dens);
            lp.topMargin = Math.round(30 * dens);
            lp.bottomMargin = 0;
        } else if (d == 3) {
            lp.gravity = Gravity.TOP;
            lp.height = Math.round(210 * dens);
            lp.topMargin = Math.round(110 * dens);
            lp.bottomMargin = 0;
        }
        setLayoutParams(lp);
        setTranslationY(ty);
        if (animate) { setAlpha(0f); animate().alpha(1f).setDuration(420).start(); }
        post(() -> poseAll(animate));
    }
    static boolean active() { return instance != null && !instance.cards.isEmpty(); }

    static void focus() { if (instance != null) instance.focusCurrent(); }

    static void attach(FrameLayout root, AppAdapter adapter, Runnable toSidebar) {
        AppStackView v = new AppStackView(root.getContext(), adapter, toSidebar);
        float d = root.getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(250 * d), Gravity.BOTTOM);
        lp.leftMargin = Math.round(56 * d);
        lp.rightMargin = Math.round(56 * d + 84 * d);
        lp.bottomMargin = Math.round(14 * d);
        root.addView(v, root.getChildCount(), lp);
        instance = v;
        adapter.onReloaded = v::rebuild;
        v.rebuild();
        v.applyDesign(HomeDesign.get(root.getContext()), false);
    }

    private AppStackView(Context c, AppAdapter adapter, Runnable toSidebar) {
        super(c);
        this.adapter = adapter;
        this.toSidebar = toSidebar;
        dens = c.getResources().getDisplayMetrics().density;
        setClipChildren(false);
        setClipToPadding(false);
        setChildrenDrawingOrderEnabled(true);
        label = new TextView(c);
        label.setTypeface(UiFont.get(c, R.string.font_medium));
        label.setTextColor(Color.WHITE);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setShadowLayer(10f, 0f, 2f, 0xCC000000);
        FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addView(label, ll);
    }

    @Override
    protected int getChildDrawingOrder(int childCount, int i) {
        // The label is child 0; the cards follow, farthest first, so the focused card is drawn last.
        if (i == 0) return 0;
        int k = i - 1;
        return k < order.length ? order[k] + 1 : i;
    }

    private void rebuild() {
        for (View v : cards) removeView(v);
        cards.clear();
        entries.clear();
        for (AppAdapter.Entry e : adapter.snapshot()) {
            if (e.kind == AppAdapter.Entry.APP || e.kind == AppAdapter.Entry.CARD) entries.add(e);
        }
        if (cur >= entries.size()) cur = 0;
        for (int i = 0; i < entries.size(); i++) {
            View card = makeCard(entries.get(i));
            cards.add(card);
            addView(card);
        }
        order = new int[cards.size()];
        poseAll(false);
        if (!cards.isEmpty() && getRootView().findFocus() == null) post(this::focusCurrent);
    }

    private View makeCard(final AppAdapter.Entry e) {
        FrameLayout card = new FrameLayout(getContext());
        int w = Math.round(230 * dens), h = Math.round(130 * dens);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, Gravity.CENTER);
        lp.bottomMargin = Math.round(34 * dens);
        card.setLayoutParams(lp);
        card.setFocusable(true);
        card.setClickable(true);
        final float radius = 18 * dens;
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) { o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius); }
        });
        card.setClipToOutline(true);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF2A2A33, 0xFF14141A});
        card.setBackground(bg);
        ImageView img = new ImageView(getContext());
        Drawable art = e.banner != null ? e.banner : e.icon;
        if (art != null && art.getConstantState() != null) art = art.getConstantState().newDrawable().mutate();
        img.setImageDrawable(art);
        if (e.banner != null) {
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int s = Math.round(80 * dens);
            card.addView(img, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
        }
        card.setOnClickListener(v -> adapter.open(e));
        card.setOnFocusChangeListener((v, has) -> {
            int index = cards.indexOf(v);
            if (index < 0) return;
            if (has && cur != index) {
                cur = index;
                poseAll(true);
            } else if (has) {
                ringOn(v, true);
            }
            if (has) setName(e.name); else ringOn(v, false);
        });
        card.setOnKeyListener((v, keyCode, event) -> {
            final int index = cards.indexOf(v);
            if (moving == v || (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
                if (carryKey(v, keyCode, event)) return true;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) {
                return keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                        || keyCode == KeyEvent.KEYCODE_DPAD_DOWN;
            }
            if (mode == 3) return gridKey(keyCode, index, v);
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    step(-1, v);
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (index >= cards.size() - 1) { v.playSoundEffect(SoundEffectConstants.NAVIGATION_RIGHT); toSidebar.run(); }
                    else step(1, v);
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    v.playSoundEffect(SoundEffectConstants.NAVIGATION_UP);
                    toSidebar.run();
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    return true;
                default:
                    return false;
            }
        });
        return card;
    }

    // ---------------------------------------------------------------- move mode (hold OK on a card)

    private View moving;
    private boolean holdPending, swallowUp;

    /** Hold OK picks a card up; arrows move it; OK or Back drops it and saves the order. True when the key was used. */
    private boolean carryKey(View v, int keyCode, KeyEvent event) {
        boolean ok = keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER;
        if (swallowUp && ok && event.getAction() == KeyEvent.ACTION_UP) { swallowUp = false; return true; }
        if (moving == null) {
            if (ok && event.getAction() == KeyEvent.ACTION_DOWN
                    && (event.getRepeatCount() >= 1 || event.isLongPress() || (event.getFlags() & KeyEvent.FLAG_LONG_PRESS) != 0)) {
                moving = v;
                holdPending = true;
                v.animate().cancel();
                v.setForeground(null);
                GradientDrawable ring = new GradientDrawable();
                ring.setColor(0x33FFD27A);
                ring.setCornerRadius(18 * dens);
                ring.setStroke(Math.round(4 * dens), 0xFFFFD27A);
                v.setForeground(ring);
                shown = "";
                setName("\u062D\u0631\u0651\u0643 \u0628\u0627\u0644\u0623\u0633\u0647\u0645 \u062B\u0645 \u0627\u0636\u063A\u0637 OK");
                poseAll(true);
                return true;
            }
            return false;   // a normal press: the click / navigation below
        }
        if (v != moving) return false;
        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (ok && holdPending) { holdPending = false; return true; }
            if (ok || keyCode == KeyEvent.KEYCODE_BACK) { dropCard(); }
            return true;
        }
        if (ok || keyCode == KeyEvent.KEYCODE_BACK) { if (!(ok && holdPending)) { dropCard(); swallowUp = ok; } return true; }
        int from = cards.indexOf(v), to = from;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: to = from - 1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: to = from + 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: if (mode == 3) to = from - cols; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (mode == 3) to = from + cols; break;
            default: return true;
        }
        holdPending = false;
        if (to < 0 || to >= cards.size() || to == from) return true;
        cards.add(to, cards.remove(from));
        entries.add(to, entries.remove(from));
        cur = to;
        v.playSoundEffect(SoundEffectConstants.NAVIGATION_DOWN);
        poseAll(true);
        return true;
    }

    private void dropCard() {
        View v = moving;
        moving = null;
        holdPending = false;
        if (v != null) ringOn(v, true);
        java.util.List<String> keys = new ArrayList<>();
        for (AppAdapter.Entry e : entries) keys.add(e.component.flattenToShortString());
        adapter.saveOrder(keys);
        shown = "";
        if (cur >= 0 && cur < entries.size()) setName(entries.get(cur).name);
        poseAll(true);
    }

    private boolean gridKey(int keyCode, int index, View v) {
        int n = cards.size();
        int target = -1;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (index % cols > 0) target = index - 1; else return true;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (index % cols < cols - 1 && index < n - 1) target = index + 1;
                else { v.playSoundEffect(SoundEffectConstants.NAVIGATION_RIGHT); toSidebar.run(); return true; }
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (index >= cols) target = index - cols;
                else { v.playSoundEffect(SoundEffectConstants.NAVIGATION_UP); toSidebar.run(); return true; }
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (index + cols < n) target = index + cols;
                else if (index / cols < (n - 1) / cols) target = n - 1;
                else return true;
                break;
            default:
                return false;
        }
        v.playSoundEffect(SoundEffectConstants.NAVIGATION_DOWN);
        cards.get(target).requestFocus();
        return true;
    }

    private void step(int dir, View from) {
        int n = cur + dir;
        if (n < 0 || n >= cards.size()) return;
        from.playSoundEffect(dir < 0 ? SoundEffectConstants.NAVIGATION_LEFT : SoundEffectConstants.NAVIGATION_RIGHT);
        cards.get(n).requestFocus();
    }

    private void focusCurrent() {
        if (cards.isEmpty()) return;
        View c = cards.get(Math.max(0, Math.min(cur, cards.size() - 1)));
        if (!c.requestFocus()) return;
        setName(entries.get(cur).name);
    }

    private String shown = "";

    private void setName(final String name) {
        if (name == null || name.equals(shown)) return;
        shown = name;
        label.animate().cancel();
        label.setAlpha(0f);
        label.setText(name);
        label.animate().alpha(1f).setDuration(220).start();
    }

    private void ringOn(View card, boolean on) {
        if (!(card instanceof FrameLayout)) return;
        if (on) {
            GradientDrawable ring = new GradientDrawable();
            ring.setColor(Color.TRANSPARENT);
            ring.setCornerRadius(18 * dens);
            ring.setStroke(Math.round(3 * dens), 0xFFF3EFE6);
            card.setForeground(ring);
        } else {
            card.setForeground(null);
        }
    }

    private void poseAll(boolean animate) {
        int n = cards.size();
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        final int focus = cur;
        java.util.Arrays.sort(idx, (a, b) -> Integer.compare(Math.abs(b - focus), Math.abs(a - focus)));
        order = new int[n];
        for (int i = 0; i < n; i++) order[i] = idx[i];
        // Every card stays visible, fanned like a hand of cards: the step between cards shrinks so the whole
        // deck, however many apps, fits the width on both sides of the focused one.
        if (mode == 3) { poseGrid(animate); invalidate(); return; }
        int maxSide = Math.max(1, Math.max(cur, n - 1 - cur));
        float half = getWidth() > 0 ? getWidth() / 2f : 380f * dens;
        float gap = 118f * dens * k();
        float step = Math.max(14f * dens, Math.min(64f * dens, (half - gap - 40f * dens) / maxSide));
        for (int i = 0; i < n; i++) pose(cards.get(i), i - cur, gap, step, animate);
        invalidate();
    }

    /** Design B: every app in a tidy grid that picks the column count which makes the cards largest. */
    private void poseGrid(boolean animate) {
        int n = cards.size();
        if (n == 0) return;
        float pad = 18f * dens;
        float w = (getWidth() > 0 ? getWidth() : 492f * dens) - 2 * pad;
        float h = getHeight() > 0 ? getHeight() : 480f * dens;
        float gh = h - 46f * dens - pad;
        float cw = 230f * dens, ch = 130f * dens;
        int bestC = 3;
        float bestS = 0f;
        for (int c = 3; c <= 8; c++) {
            int r = (n + c - 1) / c;
            float s = Math.min((w / c - 18f * dens) / cw, (gh / r - 18f * dens) / ch);
            if (s > bestS) { bestS = s; bestC = c; }
        }
        cols = bestC;
        int rows = (n + cols - 1) / cols;
        float cellW = w / cols, cellH = gh / rows;
        float yc = (h - 34f * dens) / 2f;
        for (int i = 0; i < n; i++) {
            int r = i / cols, c = i % cols;
            int inRow = r == rows - 1 ? n - r * cols : cols;
            float x = cellW * (c + 0.5f + (cols - inRow) / 2f) - w / 2f;
            float y = pad + cellH * (r + 0.5f) - yc;
            boolean f = i == cur;
            applyPose(cards.get(i), (f ? 1.16f : 1f) * bestS, 0f, x, y, f ? 1f : 0.92f, 0, animate);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (!cards.isEmpty()) poseAll(false);
    }

    /** Card size per stack style, so the focused card never hides its neighbours. */
    private float k() { return mode == 0 ? 0.8f : mode == 1 ? 0.58f : mode == 2 ? 0.7f : 1f; }

    private void pose(View v, int d, float gap, float step, boolean animate) {
        int a = Math.abs(d);
        float sign = Math.signum(d);
        float scale, rot, tx, ty, alpha;
        if (mode == 1) {
            // Chain: a flat, evenly linked row that undulates like links in a chain.
            scale = d == 0 ? 1.12f : Math.max(0.6f, 0.82f - 0.03f * a);
            rot = 0f;
            float s = Math.min(100f * dens * k(), step * 1.7f);
            tx = d == 0 ? 0f : sign * (gap * 1.12f + (a - 1) * s);
            ty = d == 0 ? -10f * dens : (float) Math.sin(a * 1.1) * 9f * dens;
            alpha = d == 0 ? 1f : Math.max(0.6f, 0.95f - 0.03f * a);
        } else if (mode == 2) {
            // Cover-flow: wide, strongly turned cards that fade towards the ends.
            scale = d == 0 ? 1.12f : Math.max(0.62f, 0.86f - 0.03f * a);
            rot = d == 0 ? 0f : -sign * 62f;
            tx = d == 0 ? 0f : sign * (gap * 1.45f + (a - 1) * step * 0.9f);
            ty = d == 0 ? -8f * dens : 0f;
            alpha = d == 0 ? 1f : Math.max(0.4f, 0.95f - 0.07f * a);
        } else {
            scale = d == 0 ? 1.08f : Math.max(0.68f, 0.9f - 0.02f * a);
            rot = d == 0 ? 0f : -sign * 40f;
            tx = d == 0 ? 0f : sign * (gap + (a - 1) * step);
            // The deck curves down towards its ends; the focused card lifts out of it.
            ty = d == 0 ? -14f * dens : Math.min(a, 8) * 3.5f * dens;
            alpha = d == 0 ? 1f : Math.max(0.55f, 0.95f - 0.04f * a);
        }
        applyPose(v, scale * k(), rot, tx, ty * k(), alpha, a, animate);
    }

    private void applyPose(View v, float scale, float rot, float tx, float ty, float alpha, int a, boolean animate) {
        v.setCameraDistance(9000f * dens);
        if (v != moving) ringOn(v, v.hasFocus() && cards.indexOf(v) == cur);
        if (animate) {
            v.animate().scaleX(scale).scaleY(scale).rotationY(rot).translationX(tx).translationY(ty).alpha(alpha)
                    .setStartDelay(Math.min(a, 6) * 18L)
                    .setDuration(460)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(0.9f))
                    .start();
        } else {
            v.animate().cancel();
            v.setScaleX(scale);
            v.setScaleY(scale);
            v.setRotationY(rot);
            v.setTranslationX(tx);
            v.setTranslationY(ty);
            v.setAlpha(alpha);
        }
    }
}
package com.gathin.tvhome;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import androidx.recyclerview.widget.RecyclerView;

/**
 * Cover-flow style 3D stack for the app row. The row keeps its normal layout and focus handling; each tile is
 * only tilted, shrunk and pulled towards the focused one, so the tiles overlap like a fanned stack. The room on
 * the right is left free for the icon sidebar.
 */
final class StackFx {
    static final boolean ENABLED = false;
    private static final float TILT = 40f;
    private static final long MS = 280;

    private StackFx() { }

    static void attach(final RecyclerView grid) {
        if (!ENABLED) return;
        final float dens = grid.getResources().getDisplayMetrics().density;
        // Leave the sidebar's column free, so the stack sits in the space beside it.
        ViewGroup parent = (ViewGroup) grid.getParent();
        if (parent.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) parent.getLayoutParams();
            lp.setMarginEnd(Math.round(84 * dens));
            parent.setLayoutParams(lp);
        }
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        parent.setClipChildren(false);
        final int[] cur = {0};

        grid.addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override public void onChildViewAttachedToWindow(View v) { pose(grid, v, cur[0], false, dens); }
            @Override public void onChildViewDetachedFromWindow(View v) { }
        });
        grid.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> poseAll(grid, cur[0], false, dens));
        grid.getViewTreeObserver().addOnGlobalFocusChangeListener(new ViewTreeObserver.OnGlobalFocusChangeListener() {
            @Override
            public void onGlobalFocusChanged(View oldFocus, View newFocus) {
                if (newFocus == null) return;
                View item = newFocus;
                while (item != null && item.getParent() != grid) {
                    item = item.getParent() instanceof View ? (View) item.getParent() : null;
                }
                if (item == null) return;
                int pos = grid.getChildAdapterPosition(item);
                if (pos < 0 || pos == cur[0]) return;
                cur[0] = pos;
                poseAll(grid, pos, true, dens);
            }
        });
    }

    private static void poseAll(RecyclerView grid, int focus, boolean animate, float dens) {
        for (int i = 0; i < grid.getChildCount(); i++) pose(grid, grid.getChildAt(i), focus, animate, dens);
    }

    private static void pose(RecyclerView grid, View v, int focus, boolean animate, float dens) {
        int pos = grid.getChildAdapterPosition(v);
        if (pos < 0) return;
        int d = pos - focus;
        int a = Math.abs(d);
        float sign = Math.signum(d);
        float scale = d == 0 ? 1f : Math.max(0.5f, 0.84f - 0.1f * (a - 1));
        float rot = d == 0 ? 0f : -sign * Math.min(TILT + 6f * (a - 1), 58f);
        float w = Math.max(1, v.getWidth());
        float tx = d == 0 ? 0f : -sign * (a * 0.30f - 0.10f) * w;
        float z = 40f * dens - a * 8f * dens;
        v.setCameraDistance(9000f * dens);
        v.setPivotX(w / 2f);
        v.setPivotY(v.getHeight() / 2f);
        if (animate) {
            v.animate().scaleX(scale).scaleY(scale).rotationY(rot).translationX(tx).translationZ(z)
                    .setDuration(MS).start();
        } else {
            v.animate().cancel();
            v.setScaleX(scale);
            v.setScaleY(scale);
            v.setRotationY(rot);
            v.setTranslationX(tx);
            v.setTranslationZ(z);
        }
    }
}

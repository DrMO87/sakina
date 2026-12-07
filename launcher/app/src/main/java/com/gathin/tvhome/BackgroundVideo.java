package com.gathin.tvhome;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * The looping motion-graphic background (res/raw/bg_loop.mp4), muted, behind everything on the Home screen.
 * One player lives as long as the view; the surface is only swapped in and out, so the view being re-laid-out
 * never leaves a decoder writing into a dead surface (which showed as a black screen).
 */
final class BackgroundVideo extends TextureView implements TextureView.SurfaceTextureListener {
    private MediaPlayer player;
    private Surface surface;
    private boolean ready;

    static void attach(FrameLayout root) {
        BackgroundVideo v = new BackgroundVideo(root.getContext());
        root.addView(v, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private BackgroundVideo(Context c) {
        super(c);
        setSurfaceTextureListener(this);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        dropSurface();
        surface = new Surface(st);
        if (player == null) { if (getWindowVisibility() == VISIBLE) startPlayer(); return; }
        try {
            player.setSurface(surface);
            if (ready && getWindowVisibility() == VISIBLE && !player.isPlaying()) player.start();
        } catch (Exception e) {
            killPlayer();
            startPlayer();
        }
    }

    private void startPlayer() {
        try {
            AssetFileDescriptor fd = getResources().openRawResourceFd(R.raw.bg_loop);
            MediaPlayer mp = new MediaPlayer();
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            fd.close();
            mp.setSurface(surface);
            mp.setLooping(true);
            mp.setVolume(0f, 0f);
            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING);
            mp.setOnPreparedListener(p -> {
                ready = true;
                if (getWindowVisibility() == VISIBLE) p.start();
            });
            mp.setOnErrorListener((p, what, extra) -> {
                killPlayer();
                post(() -> { if (isAvailable()) startPlayer(); });
                return true;
            });
            mp.prepareAsync();
            player = mp;
        } catch (Exception e) {
            killPlayer();
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) {
            // Other apps need the hardware decoder: give it back the moment the launcher is not on screen.
            killPlayer();
            return;
        }
        if (player == null && surface != null) startPlayer();
        else if (player != null && ready) { try { if (!player.isPlaying()) player.start(); } catch (Exception ignored) { } }
    }
    private void dropSurface() {
        Surface s = surface;
        surface = null;
        if (s != null) { try { s.release(); } catch (Exception ignored) { } }
    }

    private void killPlayer() {
        ready = false;
        MediaPlayer p = player;
        player = null;
        if (p != null) { try { p.release(); } catch (Exception ignored) { } }
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        MediaPlayer p = player;
        if (p != null) { try { p.setSurface(null); } catch (Exception ignored) { } }
        dropSurface();
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        killPlayer();
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
}

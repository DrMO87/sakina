package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.util.Log;

import java.util.Calendar;

/**
 * Plays "Allahu akbar, Allahu akbar" (res/raw/takbir.mp3) once when a prayer time arrives, pausing other audio for
 * its length. Recording: "Beautiful adhan.ogg" by Adam-synagda, Wikimedia Commons, CC0; trimmed and cleaned.
 */
final class Takbir {
    static void check(Context ctx, int[] minutes) {
        Calendar c = Calendar.getInstance();
        int now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        for (int i = 0; i < minutes.length; i++) {
            if (now != minutes[i] && now != minutes[i] + 1) continue;
            String key = c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR) + "-" + i;
            SharedPreferences sp = ctx.getSharedPreferences("takbir", Context.MODE_PRIVATE);
            if (key.equals(sp.getString("last", ""))) return;
            sp.edit().putString("last", key).apply();
            play(ctx);
            return;
        }
    }

    private static void play(Context ctx) {
        AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        AudioFocusRequest focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs).build();
        MediaPlayer p = MediaPlayer.create(ctx, R.raw.takbir, attrs, am.generateAudioSessionId());
        if (p == null) return;
        am.requestAudioFocus(focus);
        p.setOnCompletionListener(done -> {
            done.release();
            am.abandonAudioFocusRequest(focus);
        });
        p.start();
        Log.i("Takbir", "playing");
    }
}
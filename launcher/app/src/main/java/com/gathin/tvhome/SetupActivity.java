package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

/**
 * Receives the setup script's choices over adb. The manifest guards it with android.permission.DUMP, which the adb
 * shell holds and installed apps do not, so no other app can change the key, the server or the household's names.
 */
public final class SetupActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent intent = getIntent();
        if (intent != null) {
            Profile.saveFromIntent(this, intent);
            SharedPreferences.Editor e = getSharedPreferences(ChatActivity.PREFS, MODE_PRIVATE).edit();
            for (String k : new String[]{"api_key", "base_url", "model"}) {
                String v = intent.getStringExtra(k);
                if (v != null && !v.trim().isEmpty()) e.putString(k, v.trim());
            }
            e.apply();
        }
        finish();
    }
}
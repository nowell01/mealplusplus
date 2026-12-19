package com.example.meal_plus_plus;

import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;

//Branded splash screen shown for 3 seconds on every launch, then hands over to the loading screen.
//Flow: SplashActivity (3 s) -> LoadingActivity (3 s) -> PrivacyActivity (first run only) -> MainActivity
public class SplashActivity extends AppCompatActivity {

    static final long SPLASH_DELAY = 3000; // 3 seconds
    private static final String STATE_STARTED_AT = "started_at";

    //Handler attached to the main (UI) thread's Looper - see LoadingActivity for a worker thread
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long startedAt;

    //the callback: code we hand over now, that Android runs later (after the delay)
    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            // Transition to the next activity
            Intent intent = new Intent(SplashActivity.this, LoadingActivity.class);
            //fade instead of the default slide (works on every Android version the app supports)
            startActivity(intent, ActivityOptions.makeCustomAnimation(SplashActivity.this,
                    android.R.anim.fade_in, android.R.anim.fade_out).toBundle());
            finish(); // Prevent returning to splash screen
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        //brand colour behind both system bars, so their icons are always light
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_splash);
        //the course template, but keeping the layout's own padding (see Utility.applyInsets)
        Utility.applyInsets(findViewById(R.id.main), null);

        TextView version = findViewById(R.id.splashVersion);
        version.setText(getString(R.string.version_label, Utility.versionName(this)));

        // Survive rotation without restarting the full 3 seconds.
        startedAt = savedInstanceState != null
                ? savedInstanceState.getLong(STATE_STARTED_AT, SystemClock.elapsedRealtime())
                : SystemClock.elapsedRealtime();
    }

    //region Why onStart / onStop and not onCreate - Click to expand
    /*
    The class demo posts the delayed Runnable once in onCreate(). That works, but if the user
    leaves the app during the 3 seconds, the next screen still opens in the background.
    Posting in onStart() and removing the callback in onStop() ties the timer to the screen being
    visible: when the user comes back, only the time that was left is waited.
     */
    //endregion
    @Override
    protected void onStart() {
        super.onStart();
        long remaining = SPLASH_DELAY - (SystemClock.elapsedRealtime() - startedAt);
        handler.postDelayed(next, Math.max(0, remaining));
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(next); // never jump to the next screen while the app is in the background
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_STARTED_AT, startedAt);
    }
}

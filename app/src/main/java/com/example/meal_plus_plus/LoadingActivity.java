package com.example.meal_plus_plus;

import android.app.ActivityOptions;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.example.meal_plus_plus.data.MealRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

//Loading screen (3 seconds). While the progress bar runs, the SQLite database is opened
//(created and seeded on first launch) on a background thread. The app only moves on when
//both the 3 seconds have passed and the database is ready.
public class LoadingActivity extends AppCompatActivity {

    private static final int LOADING_DELAY = 3000; // 3 seconds
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread worker;
    private Handler workerHandler;

    private LinearProgressIndicator progress;
    private TextView status;
    private TextView percent;
    private int lastStep = -1;
    private long startedAt;

    private boolean timerDone;
    private boolean dbReady;
    private boolean navigated;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_loading);
        //the course template, but keeping the layout's own padding (see Utility.applyInsets)
        Utility.applyInsets(findViewById(R.id.main), null);

        progress = findViewById(R.id.loadingProgress);
        status = findViewById(R.id.loadingStatus);
        percent = findViewById(R.id.loadingPercent);

        // Back during loading simply closes the app instead of leaving a half-started screen.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finishAffinity();
            }
        });

        //start the worker once; it waits for jobs posted with workerHandler.post()
        worker = new HandlerThread("DatabaseWorker");
        worker.start();
        workerHandler = new Handler(worker.getLooper());

        startProgress();
        openDatabase();
    }

    //Progress is driven by the real clock (not an Animator), so the screen always lasts
    //3 seconds even when system animations are turned off in Accessibility settings.
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long elapsed = SystemClock.elapsedRealtime() - startedAt;
            int value = (int) Math.min(100, elapsed * 100 / LOADING_DELAY);
            showProgress(value);
            if (elapsed >= LOADING_DELAY) {
                timerDone = true;
                maybeContinue();
            } else {
                main.postDelayed(this, 50);
            }
        }
    };

    private void startProgress() {
        startedAt = SystemClock.elapsedRealtime();
        main.post(tick);
    }

    private void showProgress(int value) {
        progress.setProgressCompat(value, false);
        percent.setText(getString(R.string.loading_percent, value));
        int step = value < 35 ? 0 : value < 70 ? 1 : value < 100 ? 2 : 3;
        if (step != lastStep) {
            lastStep = step;
            int[] steps = {R.string.loading_step_db, R.string.loading_step_sessions,
                    R.string.loading_step_days, R.string.loading_step_done};
            status.setText(steps[step]);
        }
    }

    private void openDatabase() {
        //runs on the worker thread
        workerHandler.post(() -> {
            boolean ok;
            try {
                MealRepository.get(this).warmUp();
                ok = true;
            } catch (RuntimeException e) {
                ok = false;
            }
            final boolean success = ok;
            //back to the UI thread to update the screen
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (success) {
                    dbReady = true;
                    maybeContinue();
                } else {
                    showDatabaseError();
                }
            });
        });
    }

    private void showDatabaseError() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.loading_error_title)
                .setMessage(R.string.loading_error_message)
                .setCancelable(false)
                .setPositiveButton(R.string.retry, (d, w) -> openDatabase())
                .setNegativeButton(R.string.close_app, (d, w) -> finishAffinity())
                .show();
    }

    private void maybeContinue() {
        if (!timerDone || !dbReady || navigated) return;
        navigated = true;
        Class<?> next = Prefs.isPrivacyAccepted(this) ? MainActivity.class : PrivacyActivity.class;
        Intent intent = new Intent(LoadingActivity.this, next);
        startActivity(intent, ActivityOptions.makeCustomAnimation(this,
                android.R.anim.fade_in, android.R.anim.fade_out).toBundle());
        finish(); // prevents returning to this screen
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(tick);
        //let the worker finish the job it has, then end the thread
        worker.quitSafely();
        super.onDestroy();
    }
}

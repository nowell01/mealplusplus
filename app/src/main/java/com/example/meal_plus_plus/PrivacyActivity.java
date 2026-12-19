package com.example.meal_plus_plus;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

//Privacy request shown on first launch (and again only if the policy version changes or the
//user withdraws their agreement in Settings). Agreeing is recorded with a timestamp and the
//policy version (see Prefs), so this screen is not shown again.
public class PrivacyActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_privacy);
        Utility.applyInsets(findViewById(R.id.main), findViewById(R.id.appBar));

        bindPoint(R.id.pointLocal, R.drawable.ic_shield, R.string.privacy_point_local_title, R.string.privacy_point_local);
        bindPoint(R.id.pointNone, R.drawable.ic_cancel, R.string.privacy_point_none_title, R.string.privacy_point_none);
        bindPoint(R.id.pointControl, R.drawable.ic_settings, R.string.privacy_point_control_title, R.string.privacy_point_control);

        CheckBox agreeCheck = findViewById(R.id.agreeCheck);
        Button agree = findViewById(R.id.btnAgree);
        Button decline = findViewById(R.id.btnDecline);

        agreeCheck.setOnCheckedChangeListener((b, checked) -> agree.setEnabled(checked));
        agree.setEnabled(agreeCheck.isChecked());

        agree.setOnClickListener(v -> {
            if (!agreeCheck.isChecked()) {
                agreeCheck.setError(getString(R.string.privacy_check_first));
                return;
            }
            Prefs.acceptPrivacy(this);
            Intent intent = new Intent(PrivacyActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        });
        decline.setOnClickListener(v -> showDeclineDialog());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                showDeclineDialog();
            }
        });
    }

    private void bindPoint(int includeId, @DrawableRes int icon, @StringRes int title, @StringRes int body) {
        View point = findViewById(includeId);
        ((ImageView) point.findViewById(R.id.pointIcon)).setImageResource(icon);
        ((TextView) point.findViewById(R.id.pointTitle)).setText(title);
        ((TextView) point.findViewById(R.id.pointBody)).setText(body);
    }

    private void showDeclineDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.privacy_decline_title)
                .setMessage(R.string.privacy_decline_message)
                .setPositiveButton(R.string.privacy_decline_back, null)
                .setNegativeButton(R.string.close_app, (d, w) -> finishAffinity())
                .show();
    }
}

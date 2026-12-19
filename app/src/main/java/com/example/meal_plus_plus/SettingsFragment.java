package com.example.meal_plus_plus;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.example.meal_plus_plus.data.MealRepository;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Date;

//Daily goal, CSV export, delete-all, privacy agreement status / withdrawal, and app info.
public class SettingsFragment extends Fragment {

    private static final int MIN_GOAL = 500;
    private static final int MAX_GOAL = 10000;

    private MealRepository repo;
    private TextInputLayout tilGoal;
    private TextInputEditText etGoal;
    private CheckBox cbApplyToday;
    private TextView tvPerSession;
    private LocalDate today;

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Utility.applyInsets(view, view.findViewById(R.id.appBar));

        Context context = requireContext();
        repo = MealRepository.get(context);
        today = LocalDate.now();
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());

        tilGoal = view.findViewById(R.id.tilGoal);
        etGoal = view.findViewById(R.id.etGoal);
        cbApplyToday = view.findViewById(R.id.cbApplyToday);
        tvPerSession = view.findViewById(R.id.tvPerSessionSetting);
        //the saved view state (what the user typed) is restored after this, so it wins
        etGoal.setText(String.valueOf(repo.getDefaultGoal()));
        updatePerSession();
        etGoal.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                tilGoal.setError(null);
                updatePerSession();
            }
        });
        etGoal.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveGoal();
                return true;
            }
            return false;
        });
        view.findViewById(R.id.btnSaveGoal).setOnClickListener(v -> saveGoal());
        view.findViewById(R.id.btnExport).setOnClickListener(v -> exportCsv());
        view.findViewById(R.id.btnDeleteAll).setOnClickListener(v ->
                Utility.confirm(context, getString(R.string.settings_delete_all_title),
                        getString(R.string.settings_delete_all_message), getString(R.string.delete), () -> {
                            repo.deleteAllData();
                            Draft.clear(context);
                            showMessage(getString(R.string.settings_delete_all_done));
                        }));
        view.findViewById(R.id.btnViewPolicy).setOnClickListener(v ->
                MainActivity.showScreen(getParentFragmentManager(), PrivacyPolicyFragment.class,
                        MainActivity.TAG_PRIVACY_POLICY));
        view.findViewById(R.id.btnWithdraw).setOnClickListener(v ->
                Utility.confirm(context, getString(R.string.settings_withdraw_title),
                        getString(R.string.settings_withdraw_message), getString(R.string.settings_withdraw_confirm),
                        () -> {
                            Prefs.withdrawPrivacy(context);
                            requireActivity().finishAffinity(); //close the app; it asks again next launch
                        }));

        long at = Prefs.getPrivacyAcceptedAt(context);
        String when = at == 0 ? "—"
                : DateFormat.getMediumDateFormat(context).format(new Date(at)) + ", "
                + DateFormat.getTimeFormat(context).format(new Date(at));
        ((TextView) view.findViewById(R.id.tvConsent)).setText(
                getString(R.string.settings_consent_status, Prefs.getPrivacyVersion(context), when));
        ((TextView) view.findViewById(R.id.tvAbout)).setText(
                getString(R.string.settings_about, Utility.versionName(context)));
    }

    // @return the goal typed, or -1 when the field is empty / not a number
    private int parseGoal() {
        CharSequence cs = etGoal.getText();
        try {
            return cs == null ? -1 : Integer.parseInt(cs.toString().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void updatePerSession() {
        int goal = parseGoal();
        int sessions = repo.getDefaultSessions();
        tvPerSession.setText(goal > 0
                ? getString(R.string.summary_per_session, Math.round(goal / (float) sessions), sessions)
                : "");
    }

    private void saveGoal() {
        int goal = parseGoal();
        if (goal < MIN_GOAL || goal > MAX_GOAL) {
            tilGoal.setError(getString(R.string.settings_goal_error));
            etGoal.requestFocus();
            return;
        }
        repo.setDefaultGoal(goal);
        if (cbApplyToday.isChecked()) {
            repo.setDayGoal(today, goal);
        }
        showMessage(getString(R.string.settings_goal_saved, goal));
    }

    //region CSV export - Click to expand
    /*
    The log is written to a file in the app's private cache folder (getCacheDir()/exports).
    Cache files are app-specific storage: no permission is needed, other apps can't read them,
    and Android may clear them when space is low - fine for a file we only need for a moment.

    Other apps can't open a private file by its path, so FileProvider (declared in the manifest,
    folder listed in res/xml/file_paths.xml) turns it into a content:// Uri, and
    FLAG_GRANT_READ_URI_PERMISSION lets only the app the user picks read it.
    Intent.ACTION_SEND is an implicit intent: the system shows the share sheet.
     */
    //endregion
    private void exportCsv() {
        String csv = repo.exportCsv();
        if (csv.isEmpty()) {
            showMessage(getString(R.string.settings_export_empty));
            return;
        }
        Context context = requireContext();
        try {
            File dir = new File(context.getCacheDir(), "exports");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create export folder");
            File file = new File(dir, "mealplusplus-" + today + ".csv");
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(csv.getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".exports", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/csv");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.settings_export_subject));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, getString(R.string.settings_export_chooser)));
        } catch (IOException | IllegalArgumentException e) {
            showMessage(getString(R.string.settings_export_empty));
        }
    }

    private void showMessage(String text) {
        Snackbar.make(requireView(), text, Snackbar.LENGTH_SHORT).show();
    }
}

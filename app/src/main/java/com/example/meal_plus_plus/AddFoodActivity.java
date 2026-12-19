package com.example.meal_plus_plus;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.meal_plus_plus.data.FoodEntry;
import com.example.meal_plus_plus.data.FoodSuggestion;
import com.example.meal_plus_plus.data.MealRepository;
import com.example.meal_plus_plus.data.MealType;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

//Data-entry screen for a single food ("Dates – 130") or a whole meal ("Breakfast – 500").
//Also used to edit or delete an existing entry. Save writes straight to SQLite.
//If the user leaves without saving (or the app is closed), what they typed is kept as a
//Draft file and offered again on the day screen.
//Started by DayFragment with an ActivityResultLauncher; sends back RESULT_OK + a message.
public class AddFoodActivity extends AppCompatActivity {

    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_ENTRY_ID = "entry_id";
    public static final String EXTRA_MEAL_TYPE_ID = "meal_type_id";
    public static final String EXTRA_RESUME_DRAFT = "resume_draft";
    //Result: confirmation text for the day screen to show
    public static final String EXTRA_RESULT_MESSAGE = "result_message";

    private static final String STATE_MEAL_TYPE = "state_meal_type";
    private static final String STATE_ENTRY_ID = "state_entry_id";
    private static final String STATE_INITIAL = "state_initial";
    private static final int MAX_CALORIES = 10000;

    private MealRepository repo;
    private LocalDate date;
    private long entryId = -1L;
    private long selectedMealTypeId;
    private boolean completed; // saved, deleted or discarded: do not keep a draft
    //Field values when the screen opened, to know if anything changed
    private String initialSnapshot;

    private TextInputLayout tilName;
    private MaterialAutoCompleteTextView etName;
    private TextInputLayout tilCalories;
    private TextInputEditText etCalories;
    private MaterialAutoCompleteTextView ddSession;
    private CheckBox cbWholeMeal;
    private TextView tvPreviewSession;
    private TextView tvPreviewDay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_add_food);
        Utility.applyInsets(findViewById(R.id.main), findViewById(R.id.appBar));

        repo = MealRepository.get(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        tilName = findViewById(R.id.tilName);
        etName = findViewById(R.id.etName);
        tilCalories = findViewById(R.id.tilCalories);
        etCalories = findViewById(R.id.etCalories);
        ddSession = findViewById(R.id.ddSession);
        cbWholeMeal = findViewById(R.id.cbWholeMeal);
        tvPreviewSession = findViewById(R.id.tvPreviewSession);
        tvPreviewDay = findViewById(R.id.tvPreviewDay);
        Button btnDelete = findViewById(R.id.btnDelete);

        String dateExtra = getIntent().getStringExtra(EXTRA_DATE);
        date = dateExtra != null ? LocalDate.parse(dateExtra) : LocalDate.now();
        entryId = getIntent().getLongExtra(EXTRA_ENTRY_ID, -1L);

        List<MealType> mealTypes = repo.getMealTypes();
        Draft draft = getIntent().getBooleanExtra(EXTRA_RESUME_DRAFT, false) ? Draft.load(this) : null;

        if (savedInstanceState != null) {
            // Rotation / process restore: the text fields restore themselves.
            entryId = savedInstanceState.getLong(STATE_ENTRY_ID, entryId);
            selectedMealTypeId = savedInstanceState.getLong(STATE_MEAL_TYPE, mealTypes.get(0).id);
            initialSnapshot = savedInstanceState.getString(STATE_INITIAL);
        } else if (draft != null) {
            date = draft.date;
            entryId = draft.entryId > 0 && repo.getEntry(draft.entryId) != null ? draft.entryId : -1L;
            selectedMealTypeId = repo.getMealType(draft.mealTypeId) != null ? draft.mealTypeId : defaultMealType();
            initialSnapshot = entryId > 0 ? snapshotOf(repo.getEntry(entryId)) : snapshot("", "", selectedMealTypeId, false);
            etName.setText(draft.name);
            etCalories.setText(draft.calories);
            cbWholeMeal.setChecked(draft.wholeMeal);
        } else if (entryId > 0) {
            FoodEntry e = repo.getEntry(entryId);
            if (e == null) { // deleted meanwhile
                completed = true;
                finish();
                return;
            }
            selectedMealTypeId = e.mealTypeId;
            etName.setText(e.foodName);
            etCalories.setText(String.valueOf(e.calories));
            cbWholeMeal.setChecked(e.wholeMeal);
            initialSnapshot = snapshotOf(e);
        } else {
            long requested = getIntent().getLongExtra(EXTRA_MEAL_TYPE_ID, -1L);
            selectedMealTypeId = repo.getMealType(requested) != null ? requested : defaultMealType();
            initialSnapshot = snapshot("", "", selectedMealTypeId, false);
        }

        boolean editing = entryId > 0;
        toolbar.setTitle(editing ? R.string.edit_food_title : R.string.add_food_title);
        btnDelete.setVisibility(editing ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.tvAddDate)).setText(getString(R.string.add_date, DateFmt.full(date)));

        // Session drop-down
        ArrayAdapter<MealType> sessionAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, mealTypes);
        ddSession.setAdapter(sessionAdapter);
        showSelectedSession();
        ddSession.setOnItemClickListener((parent, v, pos, id) -> {
            MealType mt = sessionAdapter.getItem(pos);
            if (mt != null) selectedMealTypeId = mt.id;
            updatePreview();
        });

        setUpSuggestions();

        etCalories.addTextChangedListener(new SimpleWatcher(() -> {
            tilCalories.setError(null);
            updatePreview();
        }));
        etName.addTextChangedListener(new SimpleWatcher(() -> tilName.setError(null)));
        etCalories.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                save();
                return true;
            }
            return false;
        });
        cbWholeMeal.setOnCheckedChangeListener((b, checked) -> {
            String name = text(etName);
            String def = getString(R.string.whole_meal_default_name);
            if (checked && name.isEmpty()) etName.setText(def);
            else if (!checked && name.equals(def)) etName.setText("");
        });

        findViewById(R.id.btnSave).setOnClickListener(v -> save());
        findViewById(R.id.btnCancel).setOnClickListener(v -> attemptLeave());
        btnDelete.setOnClickListener(v -> confirmDelete());
        toolbar.setNavigationOnClickListener(v -> attemptLeave());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptLeave();
            }
        });

        updatePreview();
        if (savedInstanceState == null && !editing && draft == null) {
            etName.requestFocus();
        }
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        showSelectedSession(); // re-set without filtering so the full list is offered
        updatePreview();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_MEAL_TYPE, selectedMealTypeId);
        outState.putLong(STATE_ENTRY_ID, entryId);
        outState.putString(STATE_INITIAL, initialSnapshot);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // "Close and continue": keep unsaved input so it can be resumed after the app is closed.
        if (completed) return;
        if (hasChanges()) {
            Draft.save(this, new Draft(date, entryId, text(etName), text(etCalories),
                    selectedMealTypeId, cbWholeMeal.isChecked()));
        } else {
            Draft.clear(this);
        }
    }

    // ------------------------------------------------------------------ setup helpers

    //Picks the session that fits the current time of day (planning doc, label 8)
    private long defaultMealType() {
        List<MealType> types = repo.getMealTypes();
        int minutes = LocalTime.now().getHour() * 60 + LocalTime.now().getMinute();
        int index;
        if (minutes < 10 * 60 + 30) index = 0;        // Breakfast  – before 10:30
        else if (minutes < 11 * 60 + 45) index = 1;   // Snack 1    – before 11:45
        else if (minutes < 14 * 60 + 30) index = 2;   // Lunch      – before 14:30
        else if (minutes < 17 * 60 + 30) index = 3;   // Snack 2    – before 17:30
        else index = 4;                               // Dinner
        return types.get(Math.min(index, types.size() - 1)).id;
    }

    private void showSelectedSession() {
        MealType mt = repo.getMealType(selectedMealTypeId);
        if (mt == null) {
            mt = repo.getMealTypes().get(0);
            selectedMealTypeId = mt.id;
        }
        ddSession.setText(mt.name, false);
    }

    private void setUpSuggestions() {
        List<FoodSuggestion> suggestions = repo.getSuggestions(200);
        ArrayAdapter<FoodSuggestion> nameAdapter =
                new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, suggestions);
        etName.setAdapter(nameAdapter);
        etName.setOnItemClickListener((parent, v, pos, id) -> {
            Object item = parent.getItemAtPosition(pos);
            if (item instanceof FoodSuggestion) applySuggestion((FoodSuggestion) item);
        });

        ChipGroup chips = findViewById(R.id.chipsRecent);
        chips.removeAllViews();
        int shown = 0;
        for (FoodSuggestion s : suggestions) {
            if (shown == 8) break;
            Chip chip = new Chip(this);
            chip.setText(s.name + " · " + s.calories);
            chip.setContentDescription(getString(R.string.recent_chip_desc, s.name, s.calories));
            chip.setEnsureMinTouchTargetSize(true);
            chip.setOnClickListener(v -> {
                etName.setText(s.name, false);
                applySuggestion(s);
            });
            chips.addView(chip);
            shown++;
        }
        int visibility = shown == 0 ? View.GONE : View.VISIBLE;
        findViewById(R.id.tvRecentLabel).setVisibility(visibility);
        findViewById(R.id.recentScroll).setVisibility(visibility);
    }

    private void applySuggestion(FoodSuggestion s) {
        etName.setSelection(text(etName).length());
        etCalories.setText(String.valueOf(s.calories));
        etCalories.setSelection(text(etCalories).length());
        cbWholeMeal.setChecked(s.wholeMeal);
        etCalories.requestFocus();
        updatePreview();
    }

    // ------------------------------------------------------------------ preview & validation

    private void updatePreview() {
        if (tvPreviewSession == null) return;
        int typed = parseCalories();
        if (typed < 0) typed = 0;
        int goal = repo.getGoalFor(date);
        int sessions = repo.getSessionsFor(date);
        int target = Math.round(goal / (float) sessions);
        int sessionUsed = repo.getSessionTotal(date, selectedMealTypeId, entryId) + typed;
        int dayUsed = repo.getDayTotal(date, entryId) + typed;
        MealType mt = repo.getMealType(selectedMealTypeId);
        String name = mt != null ? mt.name : "";

        boolean over = sessionUsed > target;
        tvPreviewSession.setText(over
                ? getString(R.string.preview_session_over, name, sessionUsed, target, sessionUsed - target)
                : getString(R.string.preview_session, name, sessionUsed, target));
        tvPreviewSession.setTextColor(over
                ? ContextCompat.getColor(this, R.color.over_budget)
                : MaterialColors.getColor(tvPreviewSession, com.google.android.material.R.attr.colorPrimary));
        tvPreviewDay.setText(getString(R.string.preview_day, dayUsed, goal));
    }

    // @return calories typed, or -1 when the field is empty / not a number
    private int parseCalories() {
        String s = text(etCalories);
        if (s.isEmpty()) return -1;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void save() {
        String name = text(etName);
        int calories = parseCalories();
        boolean ok = true;

        if (calories < 0) {
            tilCalories.setError(getString(R.string.error_calories_required));
            ok = false;
        } else if (calories < 1 || calories > MAX_CALORIES) {
            tilCalories.setError(getString(R.string.error_calories_range));
            ok = false;
        }
        if (name.isEmpty()) {
            tilName.setError(getString(R.string.error_name_required));
            etName.requestFocus();
            ok = false;
        } else if (!ok) {
            etCalories.requestFocus();
        }
        if (!ok) return;

        String message;
        if (entryId > 0) {
            repo.updateEntry(entryId, selectedMealTypeId, name, calories, cbWholeMeal.isChecked());
            message = getString(R.string.updated_entry, name);
        } else {
            repo.addEntry(date, selectedMealTypeId, name, calories, cbWholeMeal.isChecked());
            message = getString(R.string.saved_entry, name);
        }
        Prefs.setLastDate(this, date);
        //send the result back to the screen that launched us (same as Screen2 in the ActionResult example)
        Intent intent = new Intent();
        intent.putExtra(EXTRA_RESULT_MESSAGE, message);
        setResult(RESULT_OK, intent);
        finishCompleted();
    }

    private void confirmDelete() {
        Utility.confirm(this, getString(R.string.delete_entry_title, text(etName)), null,
                getString(R.string.delete), () -> {
                    repo.deleteEntry(entryId);
                    Intent intent = new Intent();
                    intent.putExtra(EXTRA_RESULT_MESSAGE, getString(R.string.entry_deleted, text(etName)));
                    setResult(RESULT_OK, intent);
                    finishCompleted();
                });
    }

    private void attemptLeave() {
        if (!hasChanges()) {
            finishCompleted();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.discard_title)
                .setMessage(R.string.discard_message)
                .setNegativeButton(R.string.keep_editing, null)
                .setPositiveButton(R.string.discard, (d, w) -> finishCompleted())
                .show();
    }

    private void finishCompleted() {
        completed = true;
        Draft.clear(this);
        finish();
    }

    private boolean hasChanges() {
        String now = snapshot(text(etName), text(etCalories), selectedMealTypeId, cbWholeMeal.isChecked());
        return !Objects.equals(now, initialSnapshot);
    }

    private static String snapshotOf(FoodEntry e) {
        return e == null ? "" : snapshot(e.foodName, String.valueOf(e.calories), e.mealTypeId, e.wholeMeal);
    }

    private static String snapshot(String name, String calories, long mealTypeId, boolean whole) {
        return name + '\u0000' + calories + '\u0000' + mealTypeId + '\u0000' + whole;
    }

    private static String text(TextView v) {
        CharSequence cs = v.getText();
        return cs == null ? "" : cs.toString().trim();
    }

    //TextWatcher that only cares that the text changed
    private static final class SimpleWatcher implements TextWatcher {
        private final Runnable onChange;

        SimpleWatcher(Runnable onChange) {
            this.onChange = onChange;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            onChange.run();
        }
    }
}

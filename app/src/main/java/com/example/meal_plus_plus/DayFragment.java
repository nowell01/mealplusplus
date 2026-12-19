package com.example.meal_plus_plus;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.example.meal_plus_plus.data.DayLog;
import com.example.meal_plus_plus.data.FoodEntry;
import com.example.meal_plus_plus.data.MealRepository;
import com.example.meal_plus_plus.data.MealType;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

//Main "day" screen: pick a date, see goal / eaten / remaining, and the day's food grouped by
//eating session. Every change is already in the database, so the user can close the app at
//any time; the last viewed day is remembered and reopened next time.
public class DayFragment extends Fragment {

    //Argument (from MainActivity): which day to open, yyyy-MM-dd, may be null
    static final String ARG_DATE = "date";
    private static final String STATE_DATE = "state_date";

    private MealRepository repo;
    private LocalDate currentDate;
    //set when the app reopens on an earlier day, so we can say so once
    private LocalDate continuingFrom;
    private boolean draftOffered;

    private View root;
    private MaterialToolbar toolbar;
    private Button btnDate;
    private Button btnToday;
    private MaterialCardView cardSummary;
    private TextView tvGoal;
    private TextView tvEaten;
    private TextView tvRemaining;
    private ImageView ivOver;
    private LinearProgressIndicator progressDay;
    private TextView tvPerSession;
    private LinearLayout sessionsContainer;
    private TextView tvNotes;
    private View bottomBar;

    private final ActivityResultLauncher<Intent> addFoodLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Bundle bundle = result.getData().getExtras();
                    if (bundle != null && bundle.getString(AddFoodActivity.EXTRA_RESULT_MESSAGE) != null) {
                        showMessage(bundle.getString(AddFoodActivity.EXTRA_RESULT_MESSAGE), Snackbar.LENGTH_SHORT);
                    }
                }
            });

    public DayFragment() {
        //Required empty public constructor - the layout is passed to the Fragment class
        super(R.layout.fragment_day);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = MealRepository.get(requireContext());

        //Which day to show: rotation state > explicit request > last day the user was on > today.
        String requested = getArguments() != null ? getArguments().getString(ARG_DATE) : null;
        if (savedInstanceState != null && savedInstanceState.getString(STATE_DATE) != null) {
            currentDate = LocalDate.parse(savedInstanceState.getString(STATE_DATE));
        } else if (requested != null) {
            currentDate = LocalDate.parse(requested);
        } else {
            LocalDate last = Prefs.getLastDate(requireContext());
            currentDate = last != null ? last : LocalDate.now();
            if (last != null && !last.equals(LocalDate.now())) continuingFrom = last;
        }
        Prefs.setLastDate(requireContext(), currentDate);

        getParentFragmentManager().setFragmentResultListener(HistoryFragment.REQUEST_OPEN_DAY, this,
                (requestKey, bundle) -> {
                    String date = bundle.getString(HistoryFragment.RESULT_DATE);
                    if (date != null) setDate(LocalDate.parse(date));
                });
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        //register your events here, like onCreate() of an activity
        root = view;
        Utility.applyInsets(view, view.findViewById(R.id.appBar));

        toolbar = view.findViewById(R.id.toolbar);
        btnDate = view.findViewById(R.id.btnDate);
        btnToday = view.findViewById(R.id.btnToday);
        cardSummary = view.findViewById(R.id.cardSummary);
        tvGoal = view.findViewById(R.id.tvGoal);
        tvEaten = view.findViewById(R.id.tvEaten);
        tvRemaining = view.findViewById(R.id.tvRemaining);
        ivOver = view.findViewById(R.id.ivOver);
        progressDay = view.findViewById(R.id.progressDay);
        tvPerSession = view.findViewById(R.id.tvPerSession);
        sessionsContainer = view.findViewById(R.id.sessionsContainer);
        tvNotes = view.findViewById(R.id.tvNotes);
        bottomBar = view.findViewById(R.id.bottomBar);

        //Toolbar menu (res/menu/menu_main.xml): the other screens are fragments shown on top of this one
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_stats) {
                MainActivity.showScreen(getParentFragmentManager(), StatsFragment.class, MainActivity.TAG_STATS);
            } else if (id == R.id.action_settings) {
                MainActivity.showScreen(getParentFragmentManager(), SettingsFragment.class, MainActivity.TAG_SETTINGS);
            } else if (id == R.id.action_copy_previous) {
                confirmCopyPreviousDay();
            } else if (id == R.id.action_privacy) {
                MainActivity.showScreen(getParentFragmentManager(), PrivacyPolicyFragment.class,
                        MainActivity.TAG_PRIVACY_POLICY);
            } else {
                return false;
            }
            return true;
        });

        view.findViewById(R.id.btnPrevDay).setOnClickListener(v -> setDate(currentDate.minusDays(1)));
        view.findViewById(R.id.btnNextDay).setOnClickListener(v -> setDate(currentDate.plusDays(1)));
        btnDate.setOnClickListener(v -> showDatePicker());
        view.findViewById(R.id.btnCalendar).setOnClickListener(v -> showDatePicker());
        btnToday.setOnClickListener(v -> setDate(LocalDate.now()));
        view.findViewById(R.id.btnHistory).setOnClickListener(v ->
                MainActivity.showScreen(getParentFragmentManager(), HistoryFragment.class, MainActivity.TAG_HISTORY));
        view.findViewById(R.id.fabAdd).setOnClickListener(v -> openAddFood(-1L, -1L));
        view.findViewById(R.id.cardNotes).setOnClickListener(v -> editNotes());

        if (continuingFrom != null) {
            Snackbar.make(root, getString(R.string.continuing_day, DateFmt.full(continuingFrom)), Snackbar.LENGTH_LONG)
                    .setAnchorView(bottomBar)
                    .setAction(R.string.go_to_today, v -> setDate(LocalDate.now()))
                    .show();
            continuingFrom = null; //only once
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        //reload every time the screen comes back (after adding food, changing settings, etc.)
        refresh();
        offerDraftIfAny();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_DATE, currentDate.toString());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        //the fragment object lives on in the back stack, but its views are gone
        root = null;
    }

    //region Date handling

    private void setDate(LocalDate date) {
        currentDate = date;
        Prefs.setLastDate(requireContext(), date);
        if (root == null) return; //no view yet: onResume() will refresh
        refresh();
        ((NestedScrollView) root.findViewById(R.id.scroll)).scrollTo(0, 0);
    }

    private void showDatePicker() {
        long selection = currentDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.choose_date)
                .setSelection(selection)
                .build();
        picker.addOnPositiveButtonClickListener(sel ->
                setDate(Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate()));
        //a dialog fragment shown from a fragment uses the child fragment manager
        picker.show(getChildFragmentManager(), "date_picker");
    }

    //endregion

    //region Rendering

    private void refresh() {
        if (root == null) return;
        LocalDate today = LocalDate.now();
        DayLog day = repo.getDay(currentDate);
        int goal = day != null ? day.calorieGoal : repo.getDefaultGoal();
        int sessions = day != null ? day.sessionsPerDay : repo.getDefaultSessions();
        List<FoodEntry> entries = repo.getEntries(currentDate);
        int total = 0;
        for (FoodEntry e : entries) total += e.calories;

        //Title + date bar
        if (currentDate.equals(today)) toolbar.setTitle(R.string.title_today);
        else if (currentDate.equals(today.minusDays(1))) toolbar.setTitle(R.string.title_yesterday);
        else if (currentDate.equals(today.plusDays(1))) toolbar.setTitle(R.string.title_tomorrow);
        else toolbar.setTitle(R.string.title_other_day);
        btnDate.setText(DateFmt.full(currentDate));
        btnDate.setContentDescription(getString(R.string.date_button_desc, DateFmt.spoken(currentDate)));
        btnToday.setVisibility(currentDate.equals(today) ? View.GONE : View.VISIBLE);

        //Summary card
        boolean over = total > goal;
        int primary = MaterialColors.getColor(cardSummary, com.google.android.material.R.attr.colorPrimary);
        int onContainer = MaterialColors.getColor(cardSummary, com.google.android.material.R.attr.colorOnPrimaryContainer);
        int overColor = ContextCompat.getColor(requireContext(), R.color.over_budget);
        tvGoal.setText(getString(R.string.summary_goal, goal));
        tvEaten.setText(getString(R.string.summary_eaten, total));
        String remainingText = over
                ? getString(R.string.summary_over, total - goal)
                : getString(R.string.summary_remaining, goal - total);
        tvRemaining.setText(remainingText);
        tvRemaining.setTextColor(over ? overColor : onContainer);
        ivOver.setVisibility(over ? View.VISIBLE : View.GONE);
        progressDay.setMax(goal);
        progressDay.setProgressCompat(Math.min(total, goal), true);
        progressDay.setIndicatorColor(over ? overColor : primary);
        int perSession = Math.round(goal / (float) sessions);
        tvPerSession.setText(getString(R.string.summary_per_session, perSession, sessions));
        cardSummary.setContentDescription(getString(R.string.summary_desc, goal, total, remainingText)
                + " " + tvPerSession.getText());

        renderSessions(entries, perSession);

        //Notes
        String notes = day != null ? day.notes : null;
        tvNotes.setText(notes != null ? notes : getString(R.string.notes_empty));
    }

    //One section per eating session (item_session.xml), each with its entries (item_entry.xml).
    //A RecyclerView is not needed here: there are always five short sections inside a scroll view.
    private void renderSessions(List<FoodEntry> entries, int target) {
        sessionsContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int overColor = ContextCompat.getColor(requireContext(), R.color.over_budget);
        int normalColor = MaterialColors.getColor(sessionsContainer, com.google.android.material.R.attr.colorOnSurface);

        for (MealType mt : repo.getMealTypes()) {
            View section = inflater.inflate(R.layout.item_session, sessionsContainer, false);
            TextView name = section.findViewById(R.id.tvSessionName);
            TextView totalTv = section.findViewById(R.id.tvSessionTotal);
            ImageView overIcon = section.findViewById(R.id.ivSessionOver);
            ImageButton add = section.findViewById(R.id.btnAddToSession);
            LinearLayout list = section.findViewById(R.id.entriesContainer);
            View empty = section.findViewById(R.id.tvSessionEmpty);

            int sessionTotal = 0;
            for (FoodEntry e : entries) {
                if (e.mealTypeId != mt.id) continue;
                sessionTotal += e.calories;
                list.addView(buildEntryRow(inflater, list, e, mt));
            }
            boolean over = sessionTotal > target;
            name.setText(mt.name);
            totalTv.setText(getString(over ? R.string.session_total_over : R.string.session_total, sessionTotal, target));
            name.setTextColor(over ? overColor : normalColor);
            totalTv.setTextColor(over ? overColor : normalColor);
            overIcon.setVisibility(over ? View.VISIBLE : View.GONE);
            empty.setVisibility(list.getChildCount() == 0 ? View.VISIBLE : View.GONE);
            section.findViewById(R.id.sessionHeader).setContentDescription(getString(R.string.session_desc,
                    mt.name, sessionTotal, target, over ? getString(R.string.session_desc_over) : ""));
            add.setContentDescription(getString(R.string.add_to_session, mt.name));
            add.setOnClickListener(v -> openAddFood(-1L, mt.id));
            sessionsContainer.addView(section);
        }
    }

    private View buildEntryRow(LayoutInflater inflater, ViewGroup parent, FoodEntry e, MealType mt) {
        View row = inflater.inflate(R.layout.item_entry, parent, false);
        ((TextView) row.findViewById(R.id.tvFoodName)).setText(e.foodName);
        ((TextView) row.findViewById(R.id.tvFoodMeta)).setText(e.wholeMeal
                ? getString(R.string.entry_meta_whole, e.entryTime)
                : getString(R.string.entry_meta, e.entryTime));
        ((TextView) row.findViewById(R.id.tvFoodCalories)).setText(getString(R.string.entry_calories, e.calories));
        row.setContentDescription(getString(R.string.entry_desc, e.foodName, e.calories,
                e.wholeMeal ? getString(R.string.entry_desc_whole) : ""));
        row.setOnClickListener(v -> openAddFood(e.id, mt.id));
        row.setOnLongClickListener(v -> {
            Utility.confirm(requireContext(), getString(R.string.delete_entry_title, e.foodName), null,
                    getString(R.string.delete), () -> deleteWithUndo(e));
            return true;
        });
        return row;
    }

    //endregion

    //region Actions

    private void openAddFood(long entryId, long mealTypeId) {
        Intent intent = new Intent(requireContext(), AddFoodActivity.class);
        intent.putExtra(AddFoodActivity.EXTRA_DATE, currentDate.toString());
        if (entryId > 0) intent.putExtra(AddFoodActivity.EXTRA_ENTRY_ID, entryId);
        if (mealTypeId > 0) intent.putExtra(AddFoodActivity.EXTRA_MEAL_TYPE_ID, mealTypeId);
        addFoodLauncher.launch(intent);
    }

    private void deleteWithUndo(FoodEntry e) {
        repo.deleteEntry(e.id);
        refresh();
        Snackbar.make(root, getString(R.string.entry_deleted, e.foodName), Snackbar.LENGTH_LONG)
                .setAnchorView(bottomBar)
                .setAction(R.string.undo, v -> {
                    repo.restoreEntry(e);
                    refresh();
                })
                .show();
    }

    private void editNotes() {
        View content = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_notes, null, false);
        TextInputEditText et = content.findViewById(R.id.etNotes);
        DayLog day = repo.getDay(currentDate);
        if (day != null && day.notes != null) {
            et.setText(day.notes);
            et.setSelection(day.notes.length());
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.notes_title) + " · " + DateFmt.full(currentDate))
                .setView(content)
                .setNegativeButton(R.string.cancel, null)
                .setNeutralButton(R.string.clear, (d, w) -> {
                    repo.setNotes(currentDate, null);
                    refresh();
                })
                .setPositiveButton(R.string.save, (d, w) -> {
                    repo.setNotes(currentDate, et.getText() == null ? null : et.getText().toString());
                    refresh();
                })
                .show();
        et.requestFocus();
    }

    private void confirmCopyPreviousDay() {
        LocalDate prev = currentDate.minusDays(1);
        List<FoodEntry> source = repo.getEntries(prev);
        if (source.isEmpty()) {
            showMessage(getString(R.string.copy_nothing, DateFmt.full(prev)), Snackbar.LENGTH_LONG);
            return;
        }
        int kcal = 0;
        for (FoodEntry e : source) kcal += e.calories;
        String message = getResources().getQuantityString(R.plurals.copy_message, source.size(), source.size(), kcal,
                DateFmt.full(prev), DateFmt.full(currentDate));
        Utility.confirm(requireContext(), getString(R.string.copy_title, DateFmt.full(prev)), message,
                getString(R.string.copy_confirm), () -> {
                    int n = repo.copyEntries(prev, currentDate);
                    refresh();
                    showMessage(getResources().getQuantityString(R.plurals.copy_done, n, n), Snackbar.LENGTH_SHORT);
                });
    }

    //If the user left the Add Food screen without saving (e.g. the app was closed), offer to resume it.
    private void offerDraftIfAny() {
        if (draftOffered) return;
        Draft draft = Draft.load(requireContext());
        if (draft == null) return;
        draftOffered = true;
        String msg = draft.name == null || draft.name.trim().isEmpty()
                ? getString(R.string.draft_found_unnamed)
                : getString(R.string.draft_found, draft.name.trim());
        Snackbar.make(root, msg, 8000)
                .setAnchorView(bottomBar)
                .setAction(R.string.resume, v -> {
                    currentDate = draft.date;
                    Prefs.setLastDate(requireContext(), currentDate);
                    Intent intent = new Intent(requireContext(), AddFoodActivity.class);
                    intent.putExtra(AddFoodActivity.EXTRA_DATE, draft.date.toString());
                    intent.putExtra(AddFoodActivity.EXTRA_RESUME_DRAFT, true);
                    addFoodLauncher.launch(intent);
                })
                .show();
    }

    private void showMessage(String text, int duration) {
        if (root == null) return;
        Snackbar.make(root, text, duration).setAnchorView(bottomBar).show();
    }

    //endregion
}

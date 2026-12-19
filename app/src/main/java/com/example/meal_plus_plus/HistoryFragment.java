package com.example.meal_plus_plus;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.meal_plus_plus.data.DaySummary;
import com.example.meal_plus_plus.data.MealRepository;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

//List of saved days, newest first. Tapping a day opens it on the day screen to review or continue.
public class HistoryFragment extends Fragment implements HistoryAdapter.Listener {

    //Fragment Result API: the key DayFragment listens for, and the value inside the Bundle
    static final String REQUEST_OPEN_DAY = "open_day";
    static final String RESULT_DATE = "date";

    private MealRepository repo;
    //collection for the RecyclerView (the adapter keeps a reference to this same list)
    private final ArrayList<DaySummary> data = new ArrayList<>();
    private HistoryAdapter adapter;
    private ChipGroup filter;
    private TextView summary;
    private TextView hint;
    private TextView empty;

    public HistoryFragment() {
        super(R.layout.fragment_history);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Utility.applyInsets(view, view.findViewById(R.id.appBar));

        repo = MealRepository.get(requireContext());
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        //Back arrow: undo the transaction that showed this screen (same as the Back button)
        toolbar.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());

        filter = view.findViewById(R.id.chipsFilter);
        summary = view.findViewById(R.id.tvHistorySummary);
        hint = view.findViewById(R.id.tvHistoryHint);
        empty = view.findViewById(R.id.tvHistoryEmpty);

        //set up recycler view
        RecyclerView rv = view.findViewById(R.id.rvHistory);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new HistoryAdapter(data, this);
        rv.setAdapter(adapter);

        filter.setOnCheckedStateChangeListener((group, ids) -> load());
        view.findViewById(R.id.btnBackToday).setOnClickListener(v -> openDay(LocalDate.now()));
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        List<DaySummary> all = repo.getHistory();
        int within = 0;
        long sum = 0;
        int logged = 0;
        for (DaySummary d : all) {
            if (d.entryCount == 0) continue;
            logged++;
            sum += d.total;
            if (!d.isOverGoal()) within++;
        }
        summary.setText(getResources().getQuantityString(R.plurals.history_summary, logged, logged,
                logged == 0 ? 0 : (int) (sum / logged), within));
        summary.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);
        hint.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);

        int checked = filter.getCheckedChipId();
        data.clear();
        for (DaySummary d : all) {
            if (checked == R.id.chipWithin && d.isOverGoal()) continue;
            if (checked == R.id.chipOver && !d.isOverGoal()) continue;
            data.add(d);
        }
        adapter.notifyDataSetChanged();
        empty.setText(all.isEmpty() ? R.string.history_empty : R.string.history_empty_filter);
        empty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onOpen(DaySummary day) {
        openDay(day.date);
    }

    //Sends the chosen day back to DayFragment, then returns to it.
    private void openDay(LocalDate date) {
        Bundle result = new Bundle();
        result.putString(RESULT_DATE, date.toString());
        getParentFragmentManager().setFragmentResult(REQUEST_OPEN_DAY, result);
        getParentFragmentManager().popBackStack();
    }

    @Override
    public void onDelete(DaySummary day) {
        Utility.confirm(requireContext(), getString(R.string.delete_day_title, DateFmt.full(day.date)),
                getString(R.string.delete_day_message), getString(R.string.delete), () -> {
                    repo.deleteDay(day.date);
                    load();
                    Snackbar.make(requireView(), getString(R.string.day_deleted, DateFmt.full(day.date)),
                            Snackbar.LENGTH_SHORT).show();
                });
    }
}

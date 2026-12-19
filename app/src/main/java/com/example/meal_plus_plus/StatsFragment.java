package com.example.meal_plus_plus;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.meal_plus_plus.data.DaySummary;
import com.example.meal_plus_plus.data.MealRepository;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

//Progress over the last 7 / 14 / 30 days: a bar chart against the goal, average intake,
//days within goal, the current within-goal streak and the total deficit (with a rough
//body-weight estimate, since the user's long-term aim is weight loss).
public class StatsFragment extends Fragment {

    private static final String STATE_RANGE = "range";
    private static final double KCAL_PER_KG = 7700.0;

    private MealRepository repo;
    private BarChartView chart;
    private View root;
    private int rangeDays = 7;

    public StatsFragment() {
        super(R.layout.fragment_stats);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = MealRepository.get(requireContext());
        if (savedInstanceState != null) rangeDays = savedInstanceState.getInt(STATE_RANGE, 7);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        root = view;
        Utility.applyInsets(view, view.findViewById(R.id.appBar));

        chart = view.findViewById(R.id.chart);
        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> getParentFragmentManager().popBackStack());

        MaterialButtonToggleGroup toggle = view.findViewById(R.id.toggleRange);
        toggle.check(rangeDays == 30 ? R.id.btnRange30 : rangeDays == 14 ? R.id.btnRange14 : R.id.btnRange7);
        toggle.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            rangeDays = id == R.id.btnRange30 ? 30 : id == R.id.btnRange14 ? 14 : 7;
            render();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_RANGE, rangeDays);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
        chart = null;
    }

    private void render() {
        if (root == null) return;
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(rangeDays - 1);
        Map<LocalDate, DaySummary> days = repo.getSummaries(from, today);
        int defaultGoal = repo.getDefaultGoal();

        List<BarChartView.Bar> bars = new ArrayList<>();
        int logged = 0, within = 0;
        long sum = 0, deficit = 0;
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            DaySummary s = days.get(d);
            String label = rangeDays == 7 ? DateFmt.weekdayLetter(d) : String.valueOf(d.getDayOfMonth());
            if (s == null) {
                bars.add(new BarChartView.Bar(label, 0, defaultGoal));
                continue;
            }
            bars.add(new BarChartView.Bar(label, s.total, s.goal));
            logged++;
            sum += s.total;
            deficit += s.goal - s.total;
            if (!s.isOverGoal()) within++;
        }
        chart.setBars(bars);
        int avg = logged == 0 ? 0 : (int) (sum / logged);
        chart.setContentDescription(getString(R.string.stats_chart_desc, rangeDays, logged, avg, within));
        root.findViewById(R.id.tvNoData).setVisibility(logged == 0 ? View.VISIBLE : View.GONE);

        setTile(R.id.tileAvg, getString(R.string.stats_avg), getString(R.string.stats_kcal, avg), null);
        setTile(R.id.tileWithin, getString(R.string.stats_within), getString(R.string.stats_of, within, logged), null);
        setTile(R.id.tileStreak, getString(R.string.stats_streak), streakText(currentStreak(today)),
                getString(R.string.stats_streak_hint));
        String kg = deficit >= 0
                ? getString(R.string.stats_deficit_kg, deficit / KCAL_PER_KG)
                : getString(R.string.stats_surplus_kg, -deficit / KCAL_PER_KG);
        setTile(R.id.tileDeficit, getString(R.string.stats_deficit), getString(R.string.stats_kcal, (int) deficit), kg);
    }

    //Consecutive logged days within goal, counting back from today (or from yesterday if
    //today has nothing logged yet, so an unfinished morning does not reset the streak).
    private int currentStreak(LocalDate today) {
        Map<LocalDate, DaySummary> recent = repo.getSummaries(today.minusDays(365), today);
        LocalDate d = recent.containsKey(today) ? today : today.minusDays(1);
        int streak = 0;
        while (true) {
            DaySummary s = recent.get(d);
            if (s == null || s.isOverGoal()) break;
            streak++;
            d = d.minusDays(1);
        }
        return streak;
    }

    private String streakText(int days) {
        return getResources().getQuantityString(R.plurals.stats_days, days, days);
    }

    //Fills one of the four <include layout="@layout/item_stat_tile"> tiles
    private void setTile(int includeId, String label, String value, String sub) {
        View tile = root.findViewById(includeId);
        ((TextView) tile.findViewById(R.id.tileLabel)).setText(label);
        ((TextView) tile.findViewById(R.id.tileValue)).setText(value);
        TextView subTv = tile.findViewById(R.id.tileSub);
        subTv.setText(sub);
        subTv.setVisibility(sub == null ? View.GONE : View.VISIBLE);
        tile.setContentDescription(label + ": " + value + (sub == null ? "" : ". " + sub));
    }
}

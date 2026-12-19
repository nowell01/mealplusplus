package com.example.meal_plus_plus.data;

import java.time.LocalDate;

//A day with its calculated total, used by the History and Statistics screens.
public final class DaySummary {
    public final LocalDate date;
    public final int goal;
    public final int total;
    public final int entryCount;
    public final boolean hasNotes;

    public DaySummary(LocalDate date, int goal, int total, int entryCount, boolean hasNotes) {
        this.date = date;
        this.goal = goal;
        this.total = total;
        this.entryCount = entryCount;
        this.hasNotes = hasNotes;
    }

    public boolean isOverGoal() {
        return total > goal;
    }
}

package com.example.meal_plus_plus.data;

import java.time.LocalDate;

//One row of DailyLog. The goal and session count are copied from UserSettings when the day is created.
public final class DayLog {
    public final long dayId;
    public final LocalDate date;
    public final int calorieGoal;
    public final int sessionsPerDay;
    public final String notes;

    public DayLog(long dayId, LocalDate date, int calorieGoal, int sessionsPerDay, String notes) {
        this.dayId = dayId;
        this.date = date;
        this.calorieGoal = calorieGoal;
        this.sessionsPerDay = sessionsPerDay;
        this.notes = notes;
    }
}

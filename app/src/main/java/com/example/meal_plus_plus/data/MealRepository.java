package com.example.meal_plus_plus.data;

import static com.example.meal_plus_plus.data.MealDbHelper.*;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

//Single access point to the SQLite database. Every change is written immediately,
//so the app can be closed at any moment without losing anything.
//The data set is tiny (a few rows per day), so queries run directly on the caller's thread.
public final class MealRepository {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static volatile MealRepository instance;

    private final MealDbHelper helper;
    private List<MealType> mealTypesCache;

    private MealRepository(Context context) {
        helper = new MealDbHelper(context);
    }

    public static MealRepository get(Context context) {
        if (instance == null) {
            synchronized (MealRepository.class) {
                if (instance == null) {
                    instance = new MealRepository(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    //region Reading with a Cursor - Click to expand
    /*
    rawQuery() / query() return a Cursor: a pointer that walks through the result rows.
    The SQLiteDemo loop
        for (cursor.moveToFirst(); !cursor.isAfterLast(); cursor.moveToNext())
    is written here as
        while (c.moveToNext())
    which does the same thing (moveToNext() returns false after the last row).
    Each Cursor is opened in try ( ... ) - "try-with-resources" - so it is always closed,
    even if an exception happens; an unclosed Cursor keeps database memory busy.
    Values are passed with ? placeholders and a String[] of arguments instead of being glued
    into the SQL text, so a food called  Mom's "pie"  can't break (or inject into) the query.

    getWritableDatabase() opens the file once and then returns the same open connection,
    so it is cheap after the loading screen has opened it on its worker thread.
     */
    //endregion
    private SQLiteDatabase db() {
        return helper.getWritableDatabase();
    }

    //Opens (and on first run creates and seeds) the database. Called from the loading screen.
    public void warmUp() {
        db();
        getMealTypes();
        getDefaultGoal();
    }

    // ---------------------------------------------------------------- settings

    public int getDefaultGoal() {
        try (Cursor c = db().query(T_SETTINGS, new String[]{C_DEFAULT_GOAL},
                C_SETTINGS_ID + " = 1", null, null, null, null)) {
            return c.moveToFirst() ? c.getInt(0) : DEFAULT_GOAL;
        }
    }

    public int getDefaultSessions() {
        try (Cursor c = db().query(T_SETTINGS, new String[]{C_DEFAULT_SESSIONS},
                C_SETTINGS_ID + " = 1", null, null, null, null)) {
            return c.moveToFirst() ? c.getInt(0) : DEFAULT_SESSIONS;
        }
    }

    public void setDefaultGoal(int goal) {
        ContentValues v = new ContentValues();
        v.put(C_DEFAULT_GOAL, goal);
        db().update(T_SETTINGS, v, C_SETTINGS_ID + " = 1", null);
    }

    // ---------------------------------------------------------------- meal types

    public synchronized List<MealType> getMealTypes() {
        if (mealTypesCache == null) {
            List<MealType> list = new ArrayList<>();
            try (Cursor c = db().query(T_MEAL_TYPE, new String[]{C_MEAL_TYPE_ID, C_NAME, C_SORT},
                    null, null, null, null, C_SORT)) {
                while (c.moveToNext()) {
                    list.add(new MealType(c.getLong(0), c.getString(1), c.getInt(2)));
                }
            }
            mealTypesCache = Collections.unmodifiableList(list);
        }
        return mealTypesCache;
    }

    @Nullable
    public MealType getMealType(long id) {
        for (MealType mt : getMealTypes()) {
            if (mt.id == id) return mt;
        }
        return null;
    }

    // ---------------------------------------------------------------- days

    @Nullable
    public DayLog getDay(LocalDate date) {
        try (Cursor c = db().query(T_DAY, new String[]{C_DAY_ID, C_GOAL, C_SESSIONS, C_NOTES},
                C_LOG_DATE + " = ?", new String[]{date.toString()}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            return new DayLog(c.getLong(0), date, c.getInt(1), c.getInt(2),
                    c.isNull(3) ? null : c.getString(3));
        }
    }

    //Goal for a date: the day's own goal if it exists, otherwise the current default.
    public int getGoalFor(LocalDate date) {
        DayLog d = getDay(date);
        return d != null ? d.calorieGoal : getDefaultGoal();
    }

    public int getSessionsFor(LocalDate date) {
        DayLog d = getDay(date);
        return d != null ? d.sessionsPerDay : getDefaultSessions();
    }

    //Returns the DailyLog id for a date, creating the row (with the current defaults) if needed.
    private long getOrCreateDayId(SQLiteDatabase db, LocalDate date) {
        try (Cursor c = db.query(T_DAY, new String[]{C_DAY_ID}, C_LOG_DATE + " = ?",
                new String[]{date.toString()}, null, null, null)) {
            if (c.moveToFirst()) return c.getLong(0);
        }
        ContentValues v = new ContentValues();
        v.put(C_LOG_DATE, date.toString());
        v.put(C_GOAL, getDefaultGoal());
        v.put(C_SESSIONS, getDefaultSessions());
        return db.insertOrThrow(T_DAY, null, v);
    }

    public void setNotes(LocalDate date, @Nullable String notes) {
        SQLiteDatabase db = db();
        String clean = notes == null || notes.trim().isEmpty() ? null : notes.trim();
        if (clean == null && getDay(date) == null) return; // nothing to clear
        long dayId = getOrCreateDayId(db, date);
        ContentValues v = new ContentValues();
        if (clean == null) v.putNull(C_NOTES); else v.put(C_NOTES, clean);
        db.update(T_DAY, v, C_DAY_ID + " = ?", new String[]{String.valueOf(dayId)});
    }

    //Changes the goal of one existing day (used when the user applies a new goal to today).
    public void setDayGoal(LocalDate date, int goal) {
        ContentValues v = new ContentValues();
        v.put(C_GOAL, goal);
        db().update(T_DAY, v, C_LOG_DATE + " = ?", new String[]{date.toString()});
    }

    //Deletes a day; its food entries are removed by ON DELETE CASCADE.
    public boolean deleteDay(LocalDate date) {
        return db().delete(T_DAY, C_LOG_DATE + " = ?", new String[]{date.toString()}) > 0;
    }

    public void deleteAllData() {
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            db.delete(T_ENTRY, null, null);
            db.delete(T_DAY, null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ---------------------------------------------------------------- entries

    private static final String ENTRY_COLUMNS = "f." + C_ENTRY_ID + ", f." + C_DAY_ID + ", f." + C_MEAL_TYPE_ID
            + ", f." + C_FOOD_NAME + ", f." + C_CALORIES + ", f." + C_WHOLE_MEAL + ", f." + C_ENTRY_TIME;

    private static FoodEntry readEntry(Cursor c) {
        return new FoodEntry(c.getLong(0), c.getLong(1), c.getLong(2), c.getString(3),
                c.getInt(4), c.getInt(5) != 0, c.getString(6));
    }

    //All entries for a date, in session order and then in the order they were logged.
    public List<FoodEntry> getEntries(LocalDate date) {
        List<FoodEntry> list = new ArrayList<>();
        String sql = "SELECT " + ENTRY_COLUMNS + " FROM " + T_ENTRY + " f"
                + " JOIN " + T_DAY + " d ON d." + C_DAY_ID + " = f." + C_DAY_ID
                + " JOIN " + T_MEAL_TYPE + " m ON m." + C_MEAL_TYPE_ID + " = f." + C_MEAL_TYPE_ID
                + " WHERE d." + C_LOG_DATE + " = ?"
                + " ORDER BY m." + C_SORT + ", f." + C_ENTRY_TIME + ", f." + C_ENTRY_ID;
        try (Cursor c = db().rawQuery(sql, new String[]{date.toString()})) {
            while (c.moveToNext()) list.add(readEntry(c));
        }
        return list;
    }

    @Nullable
    public FoodEntry getEntry(long entryId) {
        String sql = "SELECT " + ENTRY_COLUMNS + " FROM " + T_ENTRY + " f WHERE f." + C_ENTRY_ID + " = ?";
        try (Cursor c = db().rawQuery(sql, new String[]{String.valueOf(entryId)})) {
            return c.moveToFirst() ? readEntry(c) : null;
        }
    }

    //Date of the day an entry belongs to.
    @Nullable
    public LocalDate getEntryDate(long entryId) {
        String sql = "SELECT d." + C_LOG_DATE + " FROM " + T_ENTRY + " f JOIN " + T_DAY + " d ON d."
                + C_DAY_ID + " = f." + C_DAY_ID + " WHERE f." + C_ENTRY_ID + " = ?";
        try (Cursor c = db().rawQuery(sql, new String[]{String.valueOf(entryId)})) {
            return c.moveToFirst() ? LocalDate.parse(c.getString(0)) : null;
        }
    }

    public long addEntry(LocalDate date, long mealTypeId, String foodName, int calories, boolean wholeMeal) {
        return addEntryAt(date, mealTypeId, foodName, calories, wholeMeal, LocalTime.now());
    }

    //Same as addEntry() but with an explicit time of day (used when importing or seeding demo data).
    public long addEntryAt(LocalDate date, long mealTypeId, String foodName, int calories, boolean wholeMeal,
                           LocalTime time) {
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            long dayId = getOrCreateDayId(db, date);
            ContentValues v = new ContentValues();
            v.put(C_DAY_ID, dayId);
            v.put(C_MEAL_TYPE_ID, mealTypeId);
            v.put(C_FOOD_NAME, foodName);
            v.put(C_CALORIES, calories);
            v.put(C_WHOLE_MEAL, wholeMeal ? 1 : 0);
            v.put(C_ENTRY_TIME, time.format(TIME_FORMAT));
            long id = db.insertOrThrow(T_ENTRY, null, v);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public void updateEntry(long entryId, long mealTypeId, String foodName, int calories, boolean wholeMeal) {
        ContentValues v = new ContentValues();
        v.put(C_MEAL_TYPE_ID, mealTypeId);
        v.put(C_FOOD_NAME, foodName);
        v.put(C_CALORIES, calories);
        v.put(C_WHOLE_MEAL, wholeMeal ? 1 : 0);
        db().update(T_ENTRY, v, C_ENTRY_ID + " = ?", new String[]{String.valueOf(entryId)});
    }

    public void deleteEntry(long entryId) {
        db().delete(T_ENTRY, C_ENTRY_ID + " = ?", new String[]{String.valueOf(entryId)});
    }

    //Puts back an entry removed with deleteEntry() (used by "Undo").
    public void restoreEntry(FoodEntry e) {
        ContentValues v = new ContentValues();
        v.put(C_ENTRY_ID, e.id);
        v.put(C_DAY_ID, e.dayId);
        v.put(C_MEAL_TYPE_ID, e.mealTypeId);
        v.put(C_FOOD_NAME, e.foodName);
        v.put(C_CALORIES, e.calories);
        v.put(C_WHOLE_MEAL, e.wholeMeal ? 1 : 0);
        v.put(C_ENTRY_TIME, e.entryTime);
        db().insertWithOnConflict(T_ENTRY, null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    //Calories already logged in one session of a day, optionally ignoring the entry being edited.
    public int getSessionTotal(LocalDate date, long mealTypeId, long excludeEntryId) {
        String sql = "SELECT COALESCE(SUM(f." + C_CALORIES + "), 0) FROM " + T_ENTRY + " f"
                + " JOIN " + T_DAY + " d ON d." + C_DAY_ID + " = f." + C_DAY_ID
                + " WHERE d." + C_LOG_DATE + " = ? AND f." + C_MEAL_TYPE_ID + " = ? AND f." + C_ENTRY_ID + " <> ?";
        try (Cursor c = db().rawQuery(sql, new String[]{date.toString(), String.valueOf(mealTypeId),
                String.valueOf(excludeEntryId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    //Calories logged on a whole day, optionally ignoring the entry being edited.
    public int getDayTotal(LocalDate date, long excludeEntryId) {
        String sql = "SELECT COALESCE(SUM(f." + C_CALORIES + "), 0) FROM " + T_ENTRY + " f"
                + " JOIN " + T_DAY + " d ON d." + C_DAY_ID + " = f." + C_DAY_ID
                + " WHERE d." + C_LOG_DATE + " = ? AND f." + C_ENTRY_ID + " <> ?";
        try (Cursor c = db().rawQuery(sql, new String[]{date.toString(), String.valueOf(excludeEntryId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    //Copies every entry of one day into another day (keeps their sessions and whole-meal flags).
    public int copyEntries(LocalDate from, LocalDate to) {
        List<FoodEntry> source = getEntries(from);
        if (source.isEmpty()) return 0;
        SQLiteDatabase db = db();
        db.beginTransaction();
        try {
            long dayId = getOrCreateDayId(db, to);
            for (FoodEntry e : source) {
                ContentValues v = new ContentValues();
                v.put(C_DAY_ID, dayId);
                v.put(C_MEAL_TYPE_ID, e.mealTypeId);
                v.put(C_FOOD_NAME, e.foodName);
                v.put(C_CALORIES, e.calories);
                v.put(C_WHOLE_MEAL, e.wholeMeal ? 1 : 0);
                v.put(C_ENTRY_TIME, e.entryTime);
                db.insertOrThrow(T_ENTRY, null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return source.size();
    }

    //Distinct foods logged before, most recent first, each with the calories used last time.
    public List<FoodSuggestion> getSuggestions(int limit) {
        List<FoodSuggestion> list = new ArrayList<>();
        String sql = "SELECT " + C_FOOD_NAME + ", " + C_CALORIES + ", " + C_WHOLE_MEAL + " FROM " + T_ENTRY
                + " WHERE " + C_ENTRY_ID + " IN (SELECT MAX(" + C_ENTRY_ID + ") FROM " + T_ENTRY
                + " GROUP BY " + C_FOOD_NAME + " COLLATE NOCASE)"
                + " ORDER BY " + C_ENTRY_ID + " DESC LIMIT " + limit;
        try (Cursor c = db().rawQuery(sql, null)) {
            while (c.moveToNext()) list.add(new FoodSuggestion(c.getString(0), c.getInt(1), c.getInt(2) != 0));
        }
        return list;
    }

    // ---------------------------------------------------------------- history & stats

    private static final String SUMMARY_SQL = "SELECT d." + C_LOG_DATE + ", d." + C_GOAL
            + ", COALESCE(SUM(f." + C_CALORIES + "), 0), COUNT(f." + C_ENTRY_ID + "), d." + C_NOTES
            + " FROM " + T_DAY + " d LEFT JOIN " + T_ENTRY + " f ON f." + C_DAY_ID + " = d." + C_DAY_ID;

    private static DaySummary readSummary(Cursor c) {
        String notes = c.isNull(4) ? null : c.getString(4);
        return new DaySummary(LocalDate.parse(c.getString(0)), c.getInt(1), c.getInt(2), c.getInt(3),
                notes != null && !notes.isEmpty());
    }

    //Every saved day that has at least one entry or a note, newest first.
    public List<DaySummary> getHistory() {
        List<DaySummary> list = new ArrayList<>();
        String sql = SUMMARY_SQL + " GROUP BY d." + C_DAY_ID
                + " HAVING COUNT(f." + C_ENTRY_ID + ") > 0 OR (d." + C_NOTES + " IS NOT NULL AND d." + C_NOTES + " <> '')"
                + " ORDER BY d." + C_LOG_DATE + " DESC";
        try (Cursor c = db().rawQuery(sql, null)) {
            while (c.moveToNext()) list.add(readSummary(c));
        }
        return list;
    }

    //Days with entries between two dates (inclusive), keyed by date.
    public Map<LocalDate, DaySummary> getSummaries(LocalDate from, LocalDate to) {
        Map<LocalDate, DaySummary> map = new HashMap<>();
        String sql = SUMMARY_SQL + " WHERE d." + C_LOG_DATE + " BETWEEN ? AND ?"
                + " GROUP BY d." + C_DAY_ID + " HAVING COUNT(f." + C_ENTRY_ID + ") > 0";
        try (Cursor c = db().rawQuery(sql, new String[]{from.toString(), to.toString()})) {
            while (c.moveToNext()) {
                DaySummary s = readSummary(c);
                map.put(s.date, s);
            }
        }
        return map;
    }

    //The full log as CSV text, oldest first; empty string when there is nothing to export.
    public String exportCsv() {
        String sql = "SELECT d." + C_LOG_DATE + ", m." + C_NAME + ", f." + C_FOOD_NAME + ", f." + C_CALORIES
                + ", f." + C_WHOLE_MEAL + ", f." + C_ENTRY_TIME + ", d." + C_GOAL
                + " FROM " + T_ENTRY + " f JOIN " + T_DAY + " d ON d." + C_DAY_ID + " = f." + C_DAY_ID
                + " JOIN " + T_MEAL_TYPE + " m ON m." + C_MEAL_TYPE_ID + " = f." + C_MEAL_TYPE_ID
                + " ORDER BY d." + C_LOG_DATE + ", m." + C_SORT + ", f." + C_ENTRY_TIME;
        StringBuilder sb = new StringBuilder();
        try (Cursor c = db().rawQuery(sql, null)) {
            if (c.getCount() == 0) return "";
            sb.append("date,session,food,calories,whole_meal,time,day_goal\n");
            while (c.moveToNext()) {
                sb.append(c.getString(0)).append(',')
                        .append(csv(c.getString(1))).append(',')
                        .append(csv(c.getString(2))).append(',')
                        .append(c.getInt(3)).append(',')
                        .append(c.getInt(4) != 0 ? "yes" : "no").append(',')
                        .append(c.getString(5)).append(',')
                        .append(c.getInt(6)).append('\n');
            }
        }
        return sb.toString();
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }
}

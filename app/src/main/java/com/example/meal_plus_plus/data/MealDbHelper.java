package com.example.meal_plus_plus.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/*
 * Creates the local SQLite database described in the planning document's data model.
 *
 * UserSettings (settingsId PK, defaultCalorieGoal, defaultSessions)   – single row, no FK
 * DailyLog     (dayId PK, logDate UQ, calorieGoal, sessionsPerDay, notes)
 * MealType     (mealTypeId PK, name, sortOrder)                       – seeded with 5 sessions
 * FoodEntry    (entryId PK, dayId FK → DailyLog, mealTypeId FK → MealType,
 *               foodName, calories > 0, isWholeMeal, entryTime)
 *
 * DailyLog 1 ── 0..* FoodEntry   ("contains", ON DELETE CASCADE)
 * MealType 1 ── 0..* FoodEntry   ("categorizes")
 *
 * The day total is never stored: it is always SUM(FoodEntry.calories), so it cannot get out of sync.
 */
public final class MealDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "mealplusplus.db";
    public static final int DB_VERSION = 1;

    public static final int DEFAULT_GOAL = 2000;
    public static final int DEFAULT_SESSIONS = 5;

    // Table and column names
    public static final String T_SETTINGS = "UserSettings";
    public static final String C_SETTINGS_ID = "settingsId";
    public static final String C_DEFAULT_GOAL = "defaultCalorieGoal";
    public static final String C_DEFAULT_SESSIONS = "defaultSessions";

    public static final String T_DAY = "DailyLog";
    public static final String C_DAY_ID = "dayId";
    public static final String C_LOG_DATE = "logDate";
    public static final String C_GOAL = "calorieGoal";
    public static final String C_SESSIONS = "sessionsPerDay";
    public static final String C_NOTES = "notes";

    public static final String T_MEAL_TYPE = "MealType";
    public static final String C_MEAL_TYPE_ID = "mealTypeId";
    public static final String C_NAME = "name";
    public static final String C_SORT = "sortOrder";

    public static final String T_ENTRY = "FoodEntry";
    public static final String C_ENTRY_ID = "entryId";
    public static final String C_FOOD_NAME = "foodName";
    public static final String C_CALORIES = "calories";
    public static final String C_WHOLE_MEAL = "isWholeMeal";
    public static final String C_ENTRY_TIME = "entryTime";

    //region CREATE TABLE statements - Click to expand
    /*
    Same idea as the class SQLiteDemo: the SQL strings are constants at the top of the helper,
    close to the code that uses them (strings.xml is for text the user sees, not for code).
    CHECK constraints let the database itself refuse bad values (e.g. 0 calories),
    REFERENCES ... ON DELETE CASCADE removes a day's entries when the day is deleted.
     */
    //endregion
    private static final String CREATE_TABLE_SETTINGS = "CREATE TABLE " + T_SETTINGS + " ("
            + C_SETTINGS_ID + " INTEGER PRIMARY KEY CHECK (" + C_SETTINGS_ID + " = 1), "
            + C_DEFAULT_GOAL + " INTEGER NOT NULL DEFAULT " + DEFAULT_GOAL
            + " CHECK (" + C_DEFAULT_GOAL + " > 0), "
            + C_DEFAULT_SESSIONS + " INTEGER NOT NULL DEFAULT " + DEFAULT_SESSIONS
            + " CHECK (" + C_DEFAULT_SESSIONS + " > 0))";

    private static final String CREATE_TABLE_DAY = "CREATE TABLE " + T_DAY + " ("
            + C_DAY_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + C_LOG_DATE + " TEXT NOT NULL UNIQUE, "          // yyyy-MM-dd
            + C_GOAL + " INTEGER NOT NULL CHECK (" + C_GOAL + " > 0), "
            + C_SESSIONS + " INTEGER NOT NULL CHECK (" + C_SESSIONS + " > 0), "
            + C_NOTES + " TEXT)";

    private static final String CREATE_TABLE_MEAL_TYPE = "CREATE TABLE " + T_MEAL_TYPE + " ("
            + C_MEAL_TYPE_ID + " INTEGER PRIMARY KEY, "
            + C_NAME + " TEXT NOT NULL UNIQUE, "
            + C_SORT + " INTEGER NOT NULL)";

    private static final String CREATE_TABLE_ENTRY = "CREATE TABLE " + T_ENTRY + " ("
            + C_ENTRY_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
            + C_DAY_ID + " INTEGER NOT NULL REFERENCES " + T_DAY + "(" + C_DAY_ID + ") ON DELETE CASCADE, "
            + C_MEAL_TYPE_ID + " INTEGER NOT NULL REFERENCES " + T_MEAL_TYPE + "(" + C_MEAL_TYPE_ID + "), "
            + C_FOOD_NAME + " TEXT NOT NULL, "
            + C_CALORIES + " INTEGER NOT NULL CHECK (" + C_CALORIES + " > 0), "
            + C_WHOLE_MEAL + " INTEGER NOT NULL DEFAULT 0, "
            + C_ENTRY_TIME + " TEXT NOT NULL)";               // HH:mm

    private static final String CREATE_INDEX_ENTRY_DAY =
            "CREATE INDEX idx_entry_day ON " + T_ENTRY + "(" + C_DAY_ID + ")";
    private static final String CREATE_INDEX_ENTRY_NAME =
            "CREATE INDEX idx_entry_name ON " + T_ENTRY + "(" + C_FOOD_NAME + " COLLATE NOCASE)";

    //The five eating sessions from the planning document, in display order.
    static final String[] MEAL_TYPES = {"Breakfast", "Snack 1", "Lunch", "Snack 2", "Dinner"};

    public MealDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        // SQLite ignores FOREIGN KEY clauses unless this is switched on for every connection.
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        //only runs the first time, when the database file does not exist yet
        db.execSQL(CREATE_TABLE_SETTINGS);
        db.execSQL(CREATE_TABLE_DAY);
        db.execSQL(CREATE_TABLE_MEAL_TYPE);
        db.execSQL(CREATE_TABLE_ENTRY);
        db.execSQL(CREATE_INDEX_ENTRY_DAY);
        db.execSQL(CREATE_INDEX_ENTRY_NAME);

        //Seed data - ContentValues + insert() map the values to the columns for us
        //(no quotes to escape, no SQL injection), as recommended in the SQLiteDemo notes
        ContentValues settings = new ContentValues();
        settings.put(C_SETTINGS_ID, 1);
        settings.put(C_DEFAULT_GOAL, DEFAULT_GOAL);
        settings.put(C_DEFAULT_SESSIONS, DEFAULT_SESSIONS);
        db.insertOrThrow(T_SETTINGS, null, settings);

        for (int i = 0; i < MEAL_TYPES.length; i++) {
            ContentValues mt = new ContentValues();
            mt.put(C_MEAL_TYPE_ID, i + 1);
            mt.put(C_NAME, MEAL_TYPES[i]);
            mt.put(C_SORT, i + 1);
            db.insertOrThrow(T_MEAL_TYPE, null, mt);
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the first release; future schema changes add migrations here.
    }
}

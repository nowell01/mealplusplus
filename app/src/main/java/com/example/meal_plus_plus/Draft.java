package com.example.meal_plus_plus;

import android.content.Context;

import androidx.annotation.Nullable;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.time.LocalDate;

//What the user had typed on the Add Food screen when they left it without saving
//(for example the app was closed between meals). It is offered again on the day screen.
public class Draft implements Serializable {
    //region Why a file and not the database or SharedPreferences - Click to expand
    /*
    Data and file storage overview (developer.android.com/training/data-storage):
        App-specific files  - private files only this app uses      -> this draft
        Preferences         - small private key/value pairs         -> Prefs (privacy record, last day)
        Databases           - structured, related, queryable data   -> MealDbHelper / MealRepository
     */
    //endregion
    private static final long serialVersionUID = 1L;
    private static final String FILE_NAME = "draft";

    public final LocalDate date;
    public final long entryId;
    public final String name;
    public final String calories;
    public final long mealTypeId;
    public final boolean wholeMeal;

    public Draft(LocalDate date, long entryId, String name, String calories, long mealTypeId, boolean wholeMeal) {
        this.date = date;
        this.entryId = entryId;
        this.name = name;
        this.calories = calories;
        this.mealTypeId = mealTypeId;
        this.wholeMeal = wholeMeal;
    }

    static void save(Context context, Draft draft) {
        //MODE_PRIVATE - overwrite the file each time (there is only ever one draft)
        try (FileOutputStream file = context.openFileOutput(FILE_NAME, Context.MODE_PRIVATE);
             ObjectOutputStream out = new ObjectOutputStream(file)) {
            out.writeObject(draft);
        } catch (Exception ignored) {
            //a lost draft is not worth interrupting the user for
        }
    }

    @Nullable
    static Draft load(Context context) {
        //try-with-resources closes both streams for us, even when an exception happens
        try (FileInputStream file = context.openFileInput(FILE_NAME);
             ObjectInputStream in = new ObjectInputStream(file)) {
            return (Draft) in.readObject();
        } catch (Exception e) {
            //no file (nothing unsaved) or an unreadable old file
            return null;
        }
    }

    static void clear(Context context) {
        context.deleteFile(FILE_NAME);
    }
}

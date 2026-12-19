package com.example.meal_plus_plus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.meal_plus_plus.data.DayLog;
import com.example.meal_plus_plus.data.DaySummary;
import com.example.meal_plus_plus.data.MealRepository;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.List;

/** Checks the SQLite rules from the data model: totals, goal copying, constraints and cascade delete. */
@RunWith(AndroidJUnit4.class)
public class RepositoryTest {

    private MealRepository repo;
    private final LocalDate day = LocalDate.of(2026, 11, 29);

    @Before
    public void setUp() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        repo = MealRepository.get(c);
        repo.deleteAllData();
        repo.setDefaultGoal(2000);
    }

    @Test
    public void fiveMealTypesAreSeededInOrder() {
        assertEquals(5, repo.getMealTypes().size());
        assertEquals("Breakfast", repo.getMealTypes().get(0).name);
        assertEquals("Dinner", repo.getMealTypes().get(4).name);
    }

    @Test
    public void dayCopiesGoalWhenCreated_andKeepsItWhenDefaultChanges() {
        repo.addEntry(day, 1, "Oatmeal", 300, false);
        repo.setDefaultGoal(1800);
        DayLog log = repo.getDay(day);
        assertNotNull(log);
        assertEquals(2000, log.calorieGoal);
        assertEquals(5, log.sessionsPerDay);
    }

    @Test
    public void totalsAreCalculatedFromEntries() {
        repo.addEntry(day, 1, "Whole meal", 500, true);
        repo.addEntry(day, 2, "Dates", 130, false);
        assertEquals(630, repo.getDayTotal(day, -1));
        assertEquals(130, repo.getSessionTotal(day, 2, -1));
        List<DaySummary> history = repo.getHistory();
        assertEquals(1, history.size());
        assertEquals(630, history.get(0).total);
        assertEquals(2, history.get(0).entryCount);
    }

    @Test(expected = SQLiteConstraintException.class)
    public void zeroCaloriesAreRejectedByTheDatabase() {
        repo.addEntry(day, 1, "Water", 0, false);
    }

    @Test
    public void deletingADayCascadesToItsEntries() {
        repo.addEntry(day, 1, "Toast", 200, false);
        assertTrue(repo.deleteDay(day));
        assertNull(repo.getDay(day));
        assertEquals(0, repo.getEntries(day).size());
        assertEquals(0, repo.getDayTotal(day, -1));
    }

    @Test
    public void copyPreviousDayDuplicatesEntriesIntoTheNewDay() {
        repo.addEntry(day, 1, "Toast", 200, false);
        repo.addEntry(day, 5, "Pasta", 650, false);
        assertEquals(2, repo.copyEntries(day, day.plusDays(1)));
        assertEquals(850, repo.getDayTotal(day.plusDays(1), -1));
        assertEquals(850, repo.getDayTotal(day, -1));
    }

    @Test
    public void csvExportEscapesCommas() {
        repo.addEntry(day, 3, "Rice, beans", 450, false);
        String csv = repo.exportCsv();
        assertTrue(csv.startsWith("date,session,food,calories,whole_meal,time,day_goal\n"));
        assertTrue(csv.contains("2026-11-29,Lunch,\"Rice, beans\",450,no,"));
    }
}

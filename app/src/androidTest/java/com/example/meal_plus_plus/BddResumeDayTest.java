package com.example.meal_plus_plus;

import static androidx.test.espresso.Espresso.closeSoftKeyboard;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.meal_plus_plus.data.FoodEntry;
import com.example.meal_plus_plus.data.MealRepository;
import com.example.meal_plus_plus.data.MealType;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.List;

/**
 * Automated version of the planning document's Behaviour-Driven Design test.
 *
 * Scenario: As a dieter who eats five times a day, I want every food I log to be saved the
 * moment I add it, so that I can close the app between meals and continue the same day later.
 */
@RunWith(AndroidJUnit4.class)
public class BddResumeDayTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 30);

    private Context context;
    private MealRepository repo;

    @Before
    public void given_breakfastAlreadyLoggedOnNov30() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        repo = MealRepository.get(context);
        repo.deleteAllData();
        repo.setDefaultGoal(2000);
        Draft.clear(context);
        Prefs.acceptPrivacy(context);

        // Given the day already has "Breakfast – 500 kcal" (whole meal) against a 2000 kcal goal
        MealType breakfast = repo.getMealTypes().get(0);
        repo.addEntry(DAY, breakfast.id, "Whole meal", 500, true);
    }

    @Test
    public void addDates_closeApp_reopenFromHistory_showsBothEntriesAndTotals() {
        // Given the user has opened the app and selected Monday, Nov 30, 2026
        Intent open = new Intent(context, MainActivity.class).putExtra(MainActivity.EXTRA_DATE, DAY.toString());
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(open)) {
            // When the user taps "+", types "Dates", enters 130, chooses "Snack 1" and taps Save
            onView(withId(R.id.fabAdd)).perform(click());
            onView(withId(R.id.etName)).perform(replaceText("Dates"));
            onView(withId(R.id.etCalories)).perform(replaceText("130"));
            closeSoftKeyboard();
            onView(withId(R.id.ddSession)).perform(click());
            onView(withText("Snack 1")).inRoot(isPlatformPopup()).perform(click());
            onView(withId(R.id.btnSave)).perform(click());
            onView(withId(R.id.tvEaten)).check(matches(withText("Eaten 630")));
        } // and the user fully closes the app (activity destroyed)

        // and the user reopens the app on another day and selects Nov 30, 2026 from the History screen
        Intent reopen = new Intent(context, MainActivity.class)
                .putExtra(MainActivity.EXTRA_DATE, DAY.plusDays(3).toString());
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(reopen)) {
            onView(withId(R.id.btnHistory)).perform(click());
            onView(allOf(withId(R.id.tvTotals), withText("630 / 2000 kcal · 2 entries"))).check(matches(isDisplayed()));
            onView(withText(DateFmt.full(DAY))).perform(click());

            // Then the day screen comes back on Nov 30 (HistoryFragment -> DayFragment via the Fragment Result API)
            onView(withId(R.id.btnDate)).check(matches(withText(DateFmt.full(DAY))));
            // ...and shows both entries...
            onView(withText("Whole meal")).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withText("Dates")).perform(scrollTo()).check(matches(isDisplayed()));
            // ...and Eaten 630 / Remaining 1370, and Snack 1 shows 130 / 400
            onView(withId(R.id.tvEaten)).check(matches(withText("Eaten 630")));
            onView(withId(R.id.tvRemaining)).check(matches(withText("Remaining 1370 kcal")));
            onView(allOf(withId(R.id.sessionHeader), hasDescendant(withText("Snack 1"))))
                    .check(matches(hasDescendant(withText("130 / 400"))));
        }

        // and no entry is lost or duplicated
        List<FoodEntry> entries = repo.getEntries(DAY);
        assertEquals(2, entries.size());
        assertEquals(630, entries.get(0).calories + entries.get(1).calories);
    }

    @Test
    public void relaunchWithoutDate_continuesLastViewedDay() {
        Prefs.setLastDate(context, DAY);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.btnDate)).check(matches(withText(DateFmt.full(DAY))));
            onView(withId(R.id.tvEaten)).check(matches(withText("Eaten 500")));
        }
    }
}

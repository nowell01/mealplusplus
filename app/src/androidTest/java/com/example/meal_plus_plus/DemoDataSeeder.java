package com.example.meal_plus_plus;

import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.os.Bundle;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.meal_plus_plus.data.MealRepository;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Fills the app with two weeks of realistic sample days for store screenshots and the demo video.
 * It is skipped during normal test runs. To run it on purpose (this replaces all logged data):
 * <pre>
 * adb shell am instrument -w -e class com.example.meal_plus_plus.DemoDataSeeder -e seedDemo true \
 *     com.novytskyi.mealplusplus.test/androidx.test.runner.AndroidJUnitRunner
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public class DemoDataSeeder {

    private static final long BREAKFAST = 1, SNACK1 = 2, LUNCH = 3, SNACK2 = 4, DINNER = 5;

    @Test
    public void seedDemoData() {
        Bundle args = InstrumentationRegistry.getArguments();
        assumeTrue("Pass -e seedDemo true to seed demo data", "true".equals(args.getString("seedDemo")));

        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        MealRepository repo = MealRepository.get(c);
        repo.deleteAllData();
        repo.setDefaultGoal(2000);
        Draft.clear(c);
        LocalDate today = LocalDate.now();

        // {daysAgo, session, name, kcal, wholeMeal(0/1), hour, minute}
        Object[][] days = {
                {13, BREAKFAST, "Oatmeal with banana", 380, 0, 7, 40}, {13, LUNCH, "Turkey sandwich", 520, 0, 12, 30}, {13, SNACK2, "Greek yogurt", 150, 0, 15, 45}, {13, DINNER, "Dinner", 700, 1, 18, 50},
                {12, BREAKFAST, "Breakfast", 450, 1, 8, 0}, {12, SNACK1, "Apple", 95, 0, 10, 30}, {12, LUNCH, "Chicken Caesar salad", 610, 0, 12, 45}, {12, DINNER, "Spaghetti bolognese", 780, 0, 19, 0}, {12, SNACK2, "Chocolate bar", 240, 0, 21, 15},
                {11, BREAKFAST, "Scrambled eggs on toast", 410, 0, 7, 50}, {11, SNACK1, "Dates", 130, 0, 10, 15}, {11, LUNCH, "Lentil soup", 390, 0, 12, 20}, {11, DINNER, "Salmon with rice", 640, 0, 18, 40},
                {10, BREAKFAST, "Greek yogurt with granola", 330, 0, 7, 30}, {10, LUNCH, "Lunch", 550, 1, 12, 30}, {10, SNACK2, "Almonds", 170, 0, 16, 0}, {10, DINNER, "Chicken stir-fry", 690, 0, 18, 30},
                {9, BREAKFAST, "Pancakes with syrup", 620, 0, 9, 0}, {9, LUNCH, "Burger and fries", 1050, 0, 13, 15}, {9, DINNER, "Pizza (3 slices)", 850, 0, 19, 30},
                {8, BREAKFAST, "Oatmeal with banana", 380, 0, 7, 45}, {8, SNACK1, "Dates", 130, 0, 10, 20}, {8, LUNCH, "Tuna wrap", 470, 0, 12, 40}, {8, SNACK2, "Apple", 95, 0, 15, 30}, {8, DINNER, "Grilled chicken and vegetables", 560, 0, 18, 45},
                {7, BREAKFAST, "Breakfast", 400, 1, 7, 55}, {7, LUNCH, "Lentil soup", 390, 0, 12, 10}, {7, SNACK2, "Protein bar", 210, 0, 15, 50}, {7, DINNER, "Beef tacos", 720, 0, 18, 35},
                {6, BREAKFAST, "Scrambled eggs on toast", 410, 0, 8, 10}, {6, SNACK1, "Banana", 105, 0, 10, 40}, {6, LUNCH, "Chicken Caesar salad", 610, 0, 12, 50}, {6, DINNER, "Salmon with rice", 640, 0, 18, 20},
                {5, BREAKFAST, "Greek yogurt with granola", 330, 0, 7, 35}, {5, SNACK1, "Dates", 130, 0, 10, 5}, {5, LUNCH, "Turkey sandwich", 520, 0, 12, 25}, {5, SNACK2, "Almonds", 170, 0, 15, 40}, {5, DINNER, "Vegetable curry", 590, 0, 18, 55},
                {4, BREAKFAST, "Oatmeal with banana", 380, 0, 7, 40}, {4, LUNCH, "Lunch", 600, 1, 12, 35}, {4, DINNER, "Chicken stir-fry", 690, 0, 18, 25}, {4, SNACK2, "Ice cream", 270, 0, 20, 45},
                {3, BREAKFAST, "Breakfast", 450, 1, 8, 5}, {3, SNACK1, "Apple", 95, 0, 10, 25}, {3, LUNCH, "Tuna wrap", 470, 0, 12, 30}, {3, SNACK2, "Greek yogurt", 150, 0, 15, 35}, {3, DINNER, "Grilled chicken and vegetables", 560, 0, 18, 40},
                {2, BREAKFAST, "Scrambled eggs on toast", 410, 0, 7, 50}, {2, SNACK1, "Dates", 130, 0, 10, 10}, {2, LUNCH, "Chicken Caesar salad", 610, 0, 12, 40}, {2, DINNER, "Salmon with rice", 640, 0, 18, 30},
                {1, BREAKFAST, "Oatmeal with banana", 380, 0, 7, 45}, {1, SNACK1, "Banana", 105, 0, 10, 30}, {1, LUNCH, "Lentil soup", 390, 0, 12, 15}, {1, SNACK2, "Protein bar", 210, 0, 15, 45}, {1, DINNER, "Vegetable curry", 590, 0, 18, 50},
                {0, BREAKFAST, "Breakfast", 500, 1, 7, 50}, {0, SNACK1, "Dates", 130, 0, 10, 20}, {0, LUNCH, "Chicken Caesar salad", 610, 0, 12, 35},
        };
        for (Object[] d : days) {
            repo.addEntryAt(today.minusDays((Integer) d[0]), (Long) d[1], (String) d[2], (Integer) d[3],
                    ((Integer) d[4]) == 1, LocalTime.of((Integer) d[5], (Integer) d[6]));
        }
        repo.setNotes(today.minusDays(9), "Birthday lunch with the team. Back on track tomorrow.");
        repo.setNotes(today.minusDays(5), "30-minute walk after dinner.");
        Prefs.setLastDate(c, today);
    }
}

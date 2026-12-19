package com.example.meal_plus_plus.data;

//One row of FoodEntry: a single food item or a whole meal eaten on a day.
public final class FoodEntry {
    public final long id;
    public final long dayId;
    public final long mealTypeId;
    public final String foodName;
    public final int calories;
    public final boolean wholeMeal;
    //HH:mm when the entry was first logged.
    public final String entryTime;

    public FoodEntry(long id, long dayId, long mealTypeId, String foodName, int calories,
                     boolean wholeMeal, String entryTime) {
        this.id = id;
        this.dayId = dayId;
        this.mealTypeId = mealTypeId;
        this.foodName = foodName;
        this.calories = calories;
        this.wholeMeal = wholeMeal;
        this.entryTime = entryTime;
    }
}

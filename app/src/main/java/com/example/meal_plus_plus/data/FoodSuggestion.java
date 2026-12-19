package com.example.meal_plus_plus.data;

import androidx.annotation.NonNull;

//A food the user has logged before, with the calories they used last time.
public final class FoodSuggestion {
    public final String name;
    public final int calories;
    public final boolean wholeMeal;

    public FoodSuggestion(String name, int calories, boolean wholeMeal) {
        this.name = name;
        this.calories = calories;
        this.wholeMeal = wholeMeal;
    }

    //AutoCompleteTextView puts this text into the field when a suggestion is picked.
    @NonNull
    @Override
    public String toString() {
        return name;
    }
}

package com.example.meal_plus_plus.data;

import androidx.annotation.NonNull;

//One eating session (Breakfast, Snack 1, Lunch, Snack 2, Dinner) from the MealType lookup table.
public final class MealType {
    public final long id;
    public final String name;
    public final int sortOrder;

    public MealType(long id, String name, int sortOrder) {
        this.id = id;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    //Used by the session drop-down adapter.
    @NonNull
    @Override
    public String toString() {
        return name;
    }
}

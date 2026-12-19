package com.example.meal_plus_plus;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

//Date formats used on screen ("Mon, Nov 30 2026") and for screen readers ("Monday, November 30, 2026").
public final class DateFmt {

    private DateFmt() {
    }

    public static String full(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("EEE, MMM d yyyy", Locale.getDefault()));
    }

    public static String spoken(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault()));
    }

    public static String shortDay(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()));
    }

    //One- or two-letter weekday label for chart axes.
    public static String weekdayLetter(LocalDate d) {
        return d.getDayOfWeek().getDisplayName(TextStyle.NARROW, Locale.getDefault());
    }
}

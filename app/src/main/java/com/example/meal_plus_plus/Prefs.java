package com.example.meal_plus_plus;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import java.time.LocalDate;

//Small app state kept in SharedPreferences (not in the food database):
//the privacy agreement record and the last day the user was looking at.
//region SharedPreferences - Click to expand
/*
SharedPreferences stores small key/value pairs in a private XML file:
    /data/data/<package>/shared_prefs/meal_prefs.xml
getSharedPreferences(name, Context.MODE_PRIVATE) - MODE_PRIVATE means only this app can read it.
Changes are made through an Editor:
    apply()  - writes in the background, returns immediately (use for most values)
    commit() - writes now and returns true/false (used for the privacy record so it is
               definitely on disk before the app moves on)
The food log itself is NOT kept here - it is relational data and lives in SQLite.
 */
//endregion
public final class Prefs {

    //Bump this when the privacy policy text changes: users are asked to agree again.
    public static final String POLICY_VERSION = "1.0";

    private static final String FILE = "meal_prefs";
    private static final String KEY_PRIVACY_ACCEPTED = "privacy_accepted";
    private static final String KEY_PRIVACY_TIME = "privacy_accepted_at";
    private static final String KEY_PRIVACY_VERSION = "privacy_version";
    private static final String KEY_LAST_DATE = "last_date";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------ privacy agreement

    public static boolean isPrivacyAccepted(Context c) {
        SharedPreferences p = sp(c);
        return p.getBoolean(KEY_PRIVACY_ACCEPTED, false)
                && POLICY_VERSION.equals(p.getString(KEY_PRIVACY_VERSION, null));
    }

    //Records the user's agreement: the choice, when it was made and which policy version it covers.
    public static void acceptPrivacy(Context c) {
        sp(c).edit()
                .putBoolean(KEY_PRIVACY_ACCEPTED, true)
                .putLong(KEY_PRIVACY_TIME, System.currentTimeMillis())
                .putString(KEY_PRIVACY_VERSION, POLICY_VERSION)
                .commit(); // commit (not apply) so the record is on disk before we move on
    }

    public static long getPrivacyAcceptedAt(Context c) {
        return sp(c).getLong(KEY_PRIVACY_TIME, 0L);
    }

    public static String getPrivacyVersion(Context c) {
        return sp(c).getString(KEY_PRIVACY_VERSION, POLICY_VERSION);
    }

    public static void withdrawPrivacy(Context c) {
        sp(c).edit()
                .remove(KEY_PRIVACY_ACCEPTED)
                .remove(KEY_PRIVACY_TIME)
                .remove(KEY_PRIVACY_VERSION)
                .commit();
    }

    // ------------------------------------------------------------ last viewed day

    @Nullable
    public static LocalDate getLastDate(Context c) {
        String s = sp(c).getString(KEY_LAST_DATE, null);
        try {
            return s == null ? null : LocalDate.parse(s);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static void setLastDate(Context c, LocalDate date) {
        sp(c).edit().putString(KEY_LAST_DATE, date.toString()).apply();
    }
}

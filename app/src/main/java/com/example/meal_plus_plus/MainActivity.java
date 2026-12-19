package com.example.meal_plus_plus;

import android.graphics.Color;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

//region Fragments - Click to expand
/*
MainActivity only hosts the FragmentContainerView. Every in-app screen is a Fragment:
    DayFragment            - the day screen (always at the bottom of the back stack)
    HistoryFragment        - saved days
    StatsFragment          - progress over 7 / 14 / 30 days
    SettingsFragment       - daily goal, export, delete, privacy
    PrivacyPolicyFragment  - the policy text
 */
//endregion
public class MainActivity extends AppCompatActivity {

    //Intent extra: open the app on a specific day (yyyy-MM-dd)
    public static final String EXTRA_DATE = "date";

    //Tags let us find a fragment again with findFragmentByTag()
    static final String TAG_DAY = "DAY";
    static final String TAG_HISTORY = "HISTORY";
    static final String TAG_STATS = "STATS";
    static final String TAG_SETTINGS = "SETTINGS";
    static final String TAG_PRIVACY_POLICY = "PRIVACY_POLICY";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        //Every screen in this activity has the dark-blue app bar, so the status bar icons stay light.
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_main);
        //No insets listener here: each fragment pads its own app bar and content (Utility.applyInsets).

        //Only add the first fragment once. After a rotation the FragmentManager
        //restores the fragments (and the back stack) by itself.
        if (savedInstanceState == null) {
            //the Bundle carries values to the fragment (read with getArguments())
            Bundle args = new Bundle();
            args.putString(DayFragment.ARG_DATE, getIntent().getStringExtra(EXTRA_DATE));

            getSupportFragmentManager()
                    .beginTransaction()
                    .setReorderingAllowed(true)
                    .add(R.id.fragmentContainerView, DayFragment.class, args, TAG_DAY)
                    .commit();
        }
    }

    //Shows a screen on top of the current one and saves the change to the back stack.
    //Used by the fragments: MainActivity.showScreen(getParentFragmentManager(), ...)
    static void showScreen(FragmentManager manager, Class<? extends Fragment> screen, String tag) {
        //Already showing (e.g. a double tap)? Don't add a second copy.
        Fragment existing = manager.findFragmentByTag(tag);
        if (existing != null && existing.isAdded()) return;

        manager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.fragmentContainerView, screen, null, tag)
                .addToBackStack(tag)
                .commit();
    }
}

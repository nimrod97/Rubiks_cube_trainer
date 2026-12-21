package com.rubiks.rubikscubetrainer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import com.google.android.material.navigation.NavigationView;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SectionNavigationTest {
    @Test
    public void learnOpensBothGuidesInTheCurrentOrientation() {
        try (ActivityScenario<PlayingOptionsActivity> screen =
                     ActivityScenario.launch(PlayingOptionsActivity.class)) {
            int orientation = orientation(screen);
            clickInScroll(R.id.home_learn);
            assertSection(screen, R.id.learn_id);
            clickInScroll(R.id.notations);
            assertScreen(R.id.title_notation, orientation);
            pressBackFrom(R.id.title_notation);
            clickInScroll(R.id.solvingMethods);
            assertScreen(R.id.title_solving_methods, orientation);
            pressBackFrom(R.id.title_solving_methods);
            pressBackFrom(R.id.notations);
            assertSection(screen, R.id.home_id);
        }
    }

    @Test
    public void statsOpensEveryResultScreenAndRetainsItsSection() {
        try (ActivityScenario<PlayingOptionsActivity> screen =
                     ActivityScenario.launch(PlayingOptionsActivity.class)) {
            int orientation = orientation(screen);
            clickInScroll(R.id.home_history);
            assertSection(screen, R.id.stats_id);
            screen.recreate();
            assertSection(screen, R.id.stats_id);
            int[][] results = {
                    {R.id.myLastGame, R.string.stats_history},
                    {R.id.gamesOfOthers, R.string.stats_community},
                    {R.id.solved_myself, R.string.stats_solo},
                    {R.id.mostPlaying, R.string.stats_most_played},
            };
            for (int[] result : results) {
                clickInScroll(result[0]);
                assertHistory(result[1], orientation);
                pressBackFrom(R.id.history_title);
            }
            clickInScroll(R.id.toughest_cubes);
            assertScreen(R.id.message, orientation);
            for (int method : new int[] {R.id.beginner, R.id.cfop, R.id.kociemba}) {
                clickInScroll(method);
                assertHistory(R.string.stats_toughest, orientation);
                pressBackFrom(R.id.history_title);
            }
            pressBackFrom(R.id.message);
            pressBackFrom(R.id.stats_title);
            assertSection(screen, R.id.home_id);
        }
    }

    private int orientation(ActivityScenario<PlayingOptionsActivity> screen) {
        AtomicInteger value = new AtomicInteger();
        screen.onActivity(activity -> value.set(activity.getResources().getConfiguration().orientation));
        return value.get();
    }

    private void assertSection(ActivityScenario<PlayingOptionsActivity> screen, int expected) {
        inForeground(activity -> {
            if (!(activity instanceof PlayingOptionsActivity)) return false;
            NavigationView drawer = activity.findViewById(R.id.navView);
            return drawer.getCheckedItem() != null && drawer.getCheckedItem().getItemId() == expected;
        });
        screen.onActivity(activity -> {
            NavigationView drawer = activity.findViewById(R.id.navView);
            assertEquals(expected, drawer.getCheckedItem().getItemId());
        });
    }

    private void assertScreen(int heading, int orientation) {
        inForeground(activity -> {
            View title = activity.findViewById(heading);
            if (title == null || !title.getGlobalVisibleRect(new Rect())) return false;
            assertEquals("Opening the screen must keep the device orientation",
                    orientation, activity.getResources().getConfiguration().orientation);
            return true;
        });
    }

    private void assertHistory(int title, int orientation) {
        assertScreen(R.id.history_title, orientation);
        inForeground(activity -> {
            TextView heading = activity.findViewById(R.id.history_title);
            return heading != null && activity.getString(title).contentEquals(heading.getText());
        });
    }

    private void clickInScroll(int id) {
        inForeground(activity -> {
            View control = activity.findViewById(id);
            if (control == null || !control.isLaidOut() || !control.isShown()) return false;
            control.requestRectangleOnScreen(new Rect(0, 0, control.getWidth(), control.getHeight()), true);
            Rect visible = new Rect();
            return control.getGlobalVisibleRect(visible) && visible.width() == control.getWidth()
                    && visible.height() == control.getHeight() && control.performClick();
        });
    }

    private void pressBackFrom(int expectedView) {
        inForeground(activity -> {
            View view = activity.findViewById(expectedView);
            if (view == null || !view.isShown()) return false;
            activity.onBackPressed();
            return true;
        });
    }

    private void inForeground(Predicate<Activity> action) {
        AtomicBoolean complete = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 15_000;
        while (!complete.get() && SystemClock.uptimeMillis() < deadline) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (!activity.isFinishing() && action.test(activity)) {
                        complete.set(true);
                        break;
                    }
                }
            });
            if (!complete.get()) SystemClock.sleep(100);
        }
        assertTrue("The foreground screen should show and respond to its controls", complete.get());
    }
}

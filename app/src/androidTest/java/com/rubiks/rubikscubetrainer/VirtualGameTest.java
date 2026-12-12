package com.rubiks.rubikscubetrainer;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.rubiks.rubikscubetrainer.activities.CubeGLActivity;
import com.rubiks.rubikscubetrainer.activities.MainActivity;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class VirtualGameTest {
    @Test
    public void restartOpensANewGameAndInitializesItsCube() {
        try (ActivityScenario<CubeGLActivity> scenario = ActivityScenario.launch(CubeGLActivity.class)) {
            String firstGameId = awaitReadyGame(null);
            onView(withId(R.id.replay)).perform(click());
            assertNotEquals(firstGameId, awaitReadyGame(firstGameId));
            onView(withId(R.id.glview)).check(matches(isDisplayed()));
            onView(withId(R.id.solve)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void offlinePracticeOpensAVirtualCubeFromTheWelcomeScreen() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.practice_offline)).perform(click());
            onView(withId(R.id.play_in_the_app_button)).perform(click());
            assertNotNull(awaitReadyGame(null));
            onView(withId(R.id.solve)).check(matches(isDisplayed()));
        }
    }

    private String awaitReadyGame(String previousGameId) {
        AtomicReference<String> readyGameId = new AtomicReference<>();
        long deadline = SystemClock.uptimeMillis() + 10_000;
        while (readyGameId.get() == null && SystemClock.uptimeMillis() < deadline) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (!(activity instanceof CubeGLActivity)) continue;
                    GLView view = activity.findViewById(R.id.glview);
                    String gameId = view.getGlrenderer().getGameId();
                    if (!gameId.equals(previousGameId) && view.cubeReady()) {
                        readyGameId.set(gameId);
                    }
                }
            });
            if (readyGameId.get() == null) SystemClock.sleep(50);
        }
        assertNotNull("The cube should finish initializing", readyGameId.get());
        return readyGameId.get();
    }
}

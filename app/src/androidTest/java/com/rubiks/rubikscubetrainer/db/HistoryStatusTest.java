package com.rubiks.rubikscubetrainer.db;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.rubiks.rubikscubetrainer.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(AndroidJUnit4.class)
public class HistoryStatusTest {
    @Test
    public void unreadableHistoryOffersRetryAndEmptyHistoryDoesNot() {
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("trainerHistoryFixture")));
        try (ActivityScenario<MyLastGames> screen = ActivityScenario.launch(MyLastGames.class)) {
            awaitStatus(screen, R.string.history_unavailable, true);
            screen.onActivity(activity -> {
                View retry = activity.findViewById(R.id.history_retry);
                Rect visible = new Rect();
                assertTrue("Retry should be fully on screen", retry.getGlobalVisibleRect(visible)
                        && visible.height() == retry.getHeight());
                assertTrue(retry.performClick());
            });
            awaitStatus(screen, R.string.history_empty, false);
        }
        try (ActivityScenario<MyLastGames> screen = ActivityScenario.launch(MyLastGames.class)) {
            long deadline = SystemClock.uptimeMillis() + 12_000;
            AtomicBoolean rendered = new AtomicBoolean();
            do {
                screen.onActivity(activity -> {
                    LinearLayout list = activity.findViewById(R.id.history_list);
                    rendered.set(list.getChildCount() == 1 && list.getChildAt(0).isShown()
                            && !activity.findViewById(R.id.history_status).isShown());
                });
                if (!rendered.get()) SystemClock.sleep(100);
            } while (!rendered.get() && SystemClock.uptimeMillis() < deadline);
            assertTrue("A valid game should display after reopening history", rendered.get());
        }
    }

    private void awaitStatus(ActivityScenario<MyLastGames> screen, int message, boolean canRetry) {
        long deadline = SystemClock.uptimeMillis() + 12_000;
        AtomicBoolean ready = new AtomicBoolean();
        do {
            screen.onActivity(activity -> {
                TextView status = activity.findViewById(R.id.history_status);
                View retry = activity.findViewById(R.id.history_retry);
                ready.set(status.isShown() && activity.getString(message).contentEquals(status.getText())
                        && retry.isShown() == canRetry);
            });
            if (!ready.get()) SystemClock.sleep(100);
        } while (!ready.get() && SystemClock.uptimeMillis() < deadline);
        assertTrue("History should display the expected result and retry state", ready.get());
    }
}

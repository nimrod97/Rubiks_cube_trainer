package com.rubiks.rubikscubetrainer.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.rubiks.rubikscubetrainer.GLView;
import com.rubiks.rubikscubetrainer.R;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SavedCubeViewerTest {
    @Test
    public void viewerPreservesSavedStickersAndKeepsBackReachable() {
        Context context = ApplicationProvider.getApplicationContext();
        String[] stickers = new String[54];
        String[] colors = {"W", "B", "Y", "G", "R", "O"};
        for (int i = 0; i < stickers.length; i++) stickers[i] = colors[i % colors.length];
        Intent intent = new Intent(context, CubeFromDB.class)
                .putExtra(CubeFromDB.EXTRA_COLORS, stickers);
        try (ActivityScenario<CubeFromDB> screen = ActivityScenario.launch(intent)) {
            waitForCube(screen);
            screen.onActivity(activity -> {
                GLView cubeView = activity.findViewById(R.id.glview);
                drag(cubeView);
                assertEquals(Arrays.asList(stickers), cubeView.getGlrenderer().getCube().getColors());
                View back = assertBackVisible(activity);
                Rect preview = new Rect();
                Rect footer = new Rect();
                assertTrue(cubeView.getGlobalVisibleRect(preview));
                assertTrue(back.getGlobalVisibleRect(footer));
                assertTrue("The preview must not cover the Back action", !Rect.intersects(preview, footer));
            });
            screen.recreate();
            waitForCube(screen);
            screen.onActivity(activity -> {
                GLView cubeView = activity.findViewById(R.id.glview);
                assertEquals(Arrays.asList(stickers), cubeView.getGlrenderer().getCube().getColors());
                assertTrue("Back must invoke its click handler",
                        assertBackVisible(activity).performClick());
                assertTrue("Back must finish the saved-cube viewer", activity.isFinishing());
            });
        }
    }

    @Test
    public void invalidSavedStickersShowARecoverableMessage() {
        Context context = ApplicationProvider.getApplicationContext();
        Intent intent = new Intent(context, CubeFromDB.class)
                .putExtra(CubeFromDB.EXTRA_COLORS, new String[] {"W"});
        try (ActivityScenario<CubeFromDB> screen = ActivityScenario.launch(intent)) {
            screen.onActivity(activity -> {
                assertNull(activity.findViewById(R.id.glview));
                TextView message = activity.findViewById(R.id.saved_cube_hint);
                assertEquals(activity.getString(R.string.saved_cube_unavailable), message.getText());
            });
        }
    }

    private void waitForCube(ActivityScenario<CubeFromDB> screen) {
        AtomicBoolean ready = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 25_000;
        while (!ready.get() && SystemClock.uptimeMillis() < deadline) {
            screen.onActivity(activity -> {
                GLView view = activity.findViewById(R.id.glview);
                ready.set(view.cubeReady() && view.getWidth() > 0 && view.getHeight() > 0);
            });
            if (!ready.get()) SystemClock.sleep(100);
        }
        assertTrue("The saved cube must be drawn in a nonempty viewport", ready.get());
    }

    private View assertBackVisible(CubeFromDB activity) {
        View back = activity.findViewById(R.id.saved_cube_back);
        Rect visible = new Rect();
        assertTrue("Back must be fully visible",
                back.getGlobalVisibleRect(visible) && visible.height() == back.getHeight()
                        && visible.width() == back.getWidth());
        return back;
    }

    private void drag(GLView view) {
        long downTime = SystemClock.uptimeMillis();
        int[] actions = {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP};
        for (int i = 0; i < actions.length; i++) {
            MotionEvent event = MotionEvent.obtain(downTime, downTime + i * 16L, actions[i],
                    view.getWidth() * (0.5f + 0.15f * i), view.getHeight() * 0.5f, 0);
            view.dispatchTouchEvent(event);
            event.recycle();
        }
    }
}

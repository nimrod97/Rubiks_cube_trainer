package com.rubiks.rubikscubetrainer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inspector.WindowInspector;
import android.widget.ListView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitor;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.rubiks.rubikscubetrainer.activities.CubeGLActivity;
import com.rubiks.rubikscubetrainer.activities.MainActivity;
import com.rubiks.rubikscubetrainer.activities.NotationsActivity;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;
import com.rubiks.rubikscubetrainer.db.CubeFromDB;
import com.rubiks.rubikscubetrainer.db.MyLastGames;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import org.junit.After;
import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class VirtualGameTest {
    private static final String SOLVED_FACES =
            "UUUUUUUUURRRRRRRRRFFFFFFFFFDDDDDDDDDLLLLLLLLLBBBBBBBBB";

    @Test
    public void restartOpensANewGameAndInitializesItsCube() throws IOException {
        try (ActivityScenario<CubeGLActivity> scenario = ActivityScenario.launch(CubeGLActivity.class)) {
            String firstGameId = awaitReadyGame(null);
            scenario.onActivity(activity -> {
                int minTouchTarget = (int) (48 * activity.getResources().getDisplayMetrics().density);
                for (int id : new int[] {R.id.solve, R.id.shuffle, R.id.undo_btn, R.id.replay}) {
                    View control = activity.findViewById(id);
                    assertTrue("Game controls should have room to tap", control.getWidth() >= minTouchTarget
                            && control.getHeight() >= minTouchTarget);
                }
                View restart = activity.findViewById(R.id.replay);
                Rect bounds = new Rect();
                assertTrue("Restart must stay completely on-screen",
                        restart.getGlobalVisibleRect(bounds) && bounds.height() == restart.getHeight());
            });
            clickVisibleControl(CubeGLActivity.class, R.id.replay);
            assertNotEquals(firstGameId, awaitReadyGame(firstGameId));
            assertTrue(visibleControl(CubeGLActivity.class, R.id.solve, false));
            if (stagingEnabled()) savePlayScreenshot("virtual-practice", CubeGLActivity.class);
        }
    }

    @Test
    public void offlinePracticeOpensAVirtualCubeFromTheWelcomeScreen() throws IOException {
        Assume.assumeFalse(stagingEnabled());
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            clickVisibleControl(MainActivity.class, R.id.practice_offline);
            clickVisibleControl(PlayingOptionsActivity.class, R.id.play_in_the_app_button);
            assertNotNull(awaitReadyGame(null));
            assertTrue(visibleControl(CubeGLActivity.class, R.id.solve, false));
            savePlayScreenshot("virtual-practice", CubeGLActivity.class);
        }
    }

    @Test
    public void captureCubeNotationForPlay() throws IOException {
        Assume.assumeTrue(capturePlayScreenshots() && !stagingEnabled());
        try (ActivityScenario<NotationsActivity> scenario = ActivityScenario.launch(NotationsActivity.class)) {
            AtomicReference<String> heading = new AtomicReference<>();
            scenario.onActivity(activity -> {
                TextView title = activity.findViewById(R.id.title_notation);
                heading.set(title.getText().toString());
            });
            assertEquals("Cube notation", heading.get());
            savePlayScreenshot("cube-notation", NotationsActivity.class);
        }
    }

    @Test
    public void practiceMenuFitsItsMainActions() throws IOException {
        try (ActivityScenario<PlayingOptionsActivity> scenario =
                     ActivityScenario.launch(PlayingOptionsActivity.class)) {
            long deadline = SystemClock.uptimeMillis() + 10_000;
            while (!visibleControl(PlayingOptionsActivity.class, R.id.scan_button, false)
                    && SystemClock.uptimeMillis() < deadline) {
                SystemClock.sleep(50);
            }
            scenario.onActivity(activity -> {
                int minimum = (int) (48 * activity.getResources().getDisplayMetrics().density);
                for (int id : new int[] {R.id.play_in_the_app_button, R.id.scan_button}) {
                    View button = activity.findViewById(id);
                    Rect bounds = new Rect();
                    assertTrue(button.getGlobalVisibleRect(bounds));
                    assertTrue("The primary action should fit at the current screen size",
                            bounds.width() == button.getWidth() && bounds.height() == button.getHeight()
                                    && bounds.height() >= minimum);
                }
            });
            savePlayScreenshot("practice-menu", PlayingOptionsActivity.class);
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    public void longSolutionKeepsItsLastMoveReachable() {
        try (ActivityScenario<CubeGLActivity> scenario = ActivityScenario.launch(CubeGLActivity.class)) {
            awaitReadyGame(null);
            scenario.onActivity(activity -> {
                String[] moves = new String[130];
                Arrays.fill(moves, "U");
                moves[moves.length - 1] = "R2";
                SolutionSteps steps = new SolutionSteps(activity, () -> {});
                steps.show(moves);
                steps.finish();
            });
            clickVisibleControl(CubeGLActivity.class, R.id.all_solution_steps);
            long deadline = SystemClock.uptimeMillis() + 15_000;
            AtomicReference<TextView> lastMove = new AtomicReference<>();
            while (lastMove.get() == null && SystemClock.uptimeMillis() < deadline) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                    for (View window : WindowInspector.getGlobalWindowViews()) {
                        ArrayList<View> rows = new ArrayList<>();
                        window.findViewsWithText(rows, "130. R2", View.FIND_VIEWS_WITH_TEXT);
                        for (View row : rows) {
                            if (row instanceof TextView && "130. R2".contentEquals(((TextView) row).getText())
                                    && row.getGlobalVisibleRect(new Rect())) {
                                lastMove.set((TextView) row);
                                return;
                            }
                        }
                        rows.clear();
                        window.findViewsWithText(rows, "1. U", View.FIND_VIEWS_WITH_TEXT);
                        for (View row : rows) {
                            if (row.getParent() instanceof ListView && row.isLaidOut()) {
                                ListView list = (ListView) row.getParent();
                                assertEquals(130, list.getCount());
                                list.setSelection(129);
                                break;
                            }
                        }
                    }
                });
                SystemClock.sleep(100);
            }
            assertNotNull("The last move in a long solution must be visible", lastMove.get());
            assertReadableRow(lastMove.get());
        }
    }

    @Test
    public void pausedPlaybackKeepsPlayAndUndoInOneRow() {
        try (ActivityScenario<CubeGLActivity> scenario = ActivityScenario.launch(CubeGLActivity.class)) {
            scenario.onActivity(activity -> {
                activity.findViewById(R.id.solve).setVisibility(View.GONE);
                activity.findViewById(R.id.shuffle).setVisibility(View.GONE);
                activity.findViewById(R.id.play_btn).setVisibility(View.VISIBLE);
                activity.findViewById(R.id.undo_btn).setVisibility(View.VISIBLE);
                activity.findViewById(R.id.playback_speed_controls).setVisibility(View.VISIBLE);
            });
            long deadline = SystemClock.uptimeMillis() + 15_000;
            while (!visibleControl(CubeGLActivity.class, R.id.play_btn, false)
                    && SystemClock.uptimeMillis() < deadline) {
                SystemClock.sleep(50);
            }
            scenario.onActivity(activity -> {
                View play = activity.findViewById(R.id.play_btn);
                View undo = activity.findViewById(R.id.undo_btn);
                Rect playBounds = new Rect();
                Rect undoBounds = new Rect();
                assertTrue(play.getGlobalVisibleRect(playBounds));
                assertTrue(undo.getGlobalVisibleRect(undoBounds));
                assertEquals("Paused controls must share one row", playBounds.top, undoBounds.top);
                assertEquals(play.getHeight(), playBounds.height());
                assertEquals(undo.getHeight(), undoBounds.height());
            });
        }
    }

    @Test
    public void resizingKeepsTheSameCubeAndItsControlsReachable() throws IOException {
        Matcher previousSize = Pattern.compile("Override size: (\\d+x\\d+)").matcher(windowSize("wm size"));
        String restore = previousSize.find() ? previousSize.group(1) : "reset";
        try (ActivityScenario<CubeGLActivity> screen = ActivityScenario.launch(CubeGLActivity.class)) {
            String game = awaitReadyGame(null);
            Rect original = new Rect();
            screen.onActivity(activity -> {
                View root = activity.getWindow().getDecorView();
                original.set(0, 0, root.getWidth(), root.getHeight());
            });
            windowSize("wm size 666x940");
            long deadline = SystemClock.uptimeMillis() + 20_000;
            AtomicBoolean checked = new AtomicBoolean();
            while (!checked.get() && SystemClock.uptimeMillis() < deadline) {
                screen.onActivity(activity -> {
                    View root = activity.getWindow().getDecorView();
                    if (root.getWidth() == original.width() && root.getHeight() == original.height()) return;
                    GLView cube = activity.findViewById(R.id.glview);
                    if (!cube.cubeReady() || cube.getWidth() == 0 || cube.getHeight() == 0) return;
                    assertEquals("Resizing must preserve the current game", game, cube.getGlrenderer().getGameId());
                    int target = Math.round(48 * activity.getResources().getDisplayMetrics().density);
                    for (int id : new int[] {R.id.solve, R.id.shuffle, R.id.replay}) {
                        View action = activity.findViewById(id);
                        Rect visible = new Rect();
                        if (!action.getGlobalVisibleRect(visible)) return;
                        if (visible.width() < target || visible.height() < target) return;
                    }
                    checked.set(true);
                });
                if (!checked.get()) SystemClock.sleep(100);
            }
            assertTrue("Resizing must keep the cube visible and all three controls tappable", checked.get());
        } finally {
            windowSize("wm size " + restore);
        }
    }

    @Test
    public void shortWindowKeepsTheCubeAndAllowsScrollingToTheFooterActions() throws IOException {
        Matcher previousSize = Pattern.compile("Override size: (\\d+x\\d+)").matcher(windowSize("wm size"));
        Matcher previousDensity = Pattern.compile("Override density: (\\d+)").matcher(windowSize("wm density"));
        String restoreSize = previousSize.find() ? previousSize.group(1) : "reset";
        String restoreDensity = previousDensity.find() ? previousDensity.group(1) : "reset";
        try {
            windowSize("wm density 360");
            windowSize("wm size 675x420");
            try (ActivityScenario<CubeGLActivity> screen = ActivityScenario.launch(CubeGLActivity.class)) {
                String game = awaitReadyGame(null);
                screen.onActivity(activity -> activity.findViewById(R.id.back_to_home_screen).setVisibility(View.VISIBLE));
                long deadline = SystemClock.uptimeMillis() + 15_000;
                AtomicBoolean checked = new AtomicBoolean();
                do {
                    screen.onActivity(activity -> {
                        GLView cube = activity.findViewById(R.id.glview);
                        View back = activity.findViewById(R.id.back_to_home_screen);
                        if (!cube.cubeReady() || !back.isLaidOut() || back.getHeight() == 0) return;
                        back.requestRectangleOnScreen(new Rect(0, 0, back.getWidth(), back.getHeight()), true);
                        Rect visible = new Rect();
                        checked.set(cube.getWidth() > 0 && cube.getHeight() > 0
                                && game.equals(cube.getGlrenderer().getGameId())
                                && back.getGlobalVisibleRect(visible) && visible.height() == back.getHeight());
                    });
                    if (!checked.get()) SystemClock.sleep(100);
                } while (!checked.get() && SystemClock.uptimeMillis() < deadline);
                assertTrue("A short window must keep the cube visible and allow scrolling to the bottom action",
                        checked.get());
            }
        } finally {
            windowSize("wm size " + restoreSize);
            windowSize("wm density " + restoreDensity);
        }
    }

    private String windowSize(String command) throws IOException {
        ParcelFileDescriptor output = InstrumentationRegistry.getInstrumentation()
                .getUiAutomation().executeShellCommand(command);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ParcelFileDescriptor.AutoCloseInputStream(output), StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            for (String line; (line = reader.readLine()) != null;) {
                response.append(line).append('\n');
            }
            return response.toString();
        }
    }

    private void assertReadableRow(TextView row) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            assertTrue("The last solution row must still be on screen", row.isShown());
            assertTrue("The solution list uses its own explicit colors",
                    !((ListView) row.getParent()).isForceDarkAllowed());
            Bitmap sample = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            try {
                // Sample the row beyond its short move label.
                int backgroundX = row.getWidth()
                        * (row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? 1 : 3) / 4;
                Canvas canvas = new Canvas(sample);
                canvas.translate(-backgroundX, -row.getHeight() / 2);
                row.draw(canvas);
                int background = sample.getPixel(0, 0);
                double contrast = ColorUtils.calculateContrast(row.getCurrentTextColor(), background);
                assertTrue("Solution moves must contrast with the rendered row background: " + contrast,
                        contrast >= 4.5);
            } finally {
                sample.recycle();
            }
        });
    }

    private boolean capturePlayScreenshots() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                && "true".equals(InstrumentationRegistry.getArguments().getString("trainerPlayScreenshots"));
    }

    private void savePlayScreenshot(String name, Class<? extends Activity> screen) throws IOException {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || !capturePlayScreenshots()) return;
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.waitForIdleSync();
        AtomicReference<Window> appWindow = new AtomicReference<>();
        instrumentation.runOnMainSync(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED)) {
                if (!screen.isInstance(activity) || activity.isFinishing()) continue;
                Window window = activity.getWindow();
                View decor = window.peekDecorView();
                if (decor != null && decor.isAttachedToWindow() && decor.isLaidOut()) {
                    appWindow.set(window);
                    return;
                }
            }
        });
        assertNotNull("The app window should be ready for " + name, appWindow.get());
        Bitmap screenshot = awaitPlayScreenshot(instrumentation, appWindow.get(), screen);
        screenshot.setHasAlpha(false);
        Context context = instrumentation.getTargetContext();
        ContentValues fields = new ContentValues();
        fields.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".png");
        fields.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        fields.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TwistCubeTrainer");
        Uri uri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, fields);
        assertNotNull("The emulator should allocate an image for " + name, uri);
        try (OutputStream output = context.getContentResolver().openOutputStream(uri)) {
            if (output == null || !screenshot.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw new IOException("Could not write " + name + " screenshot");
            }
        } finally {
            screenshot.recycle();
        }
    }

    private Bitmap awaitPlayScreenshot(Instrumentation instrumentation, Window window,
                                        Class<? extends Activity> screen) throws IOException {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        do {
            Bitmap screenshot = instrumentation.getUiAutomation().takeScreenshot(window);
            if (screenshot != null) {
                if (screen != CubeGLActivity.class) return screenshot;
                if (containsCubeStickers(screenshot)) return screenshot;
                screenshot.recycle();
            }
            // The GLSurfaceView can be present on the display but absent from an app-window capture.
            if (screen == CubeGLActivity.class) {
                AccessibilityNodeInfo foreground = instrumentation.getUiAutomation().getRootInActiveWindow();
                if (foreground != null && TextUtils.equals(foreground.getPackageName(),
                        instrumentation.getTargetContext().getPackageName())) {
                    Bitmap display = instrumentation.getUiAutomation().takeScreenshot();
                    if (display != null) {
                        if (containsCubeStickers(display)) return display;
                        display.recycle();
                    }
                }
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new IOException("Could not capture a rendered screenshot of " + screen.getSimpleName());
    }

    private boolean containsCubeStickers(Bitmap screenshot) {
        if (screenshot.getConfig() == Bitmap.Config.HARDWARE) {
            Bitmap pixels = screenshot.copy(Bitmap.Config.ARGB_8888, false);
            if (pixels == null) return false;
            try {
                return containsCubeStickers(pixels);
            } finally {
                pixels.recycle();
            }
        }
        // Check the cube's saturated stickers, ignoring the muted interface colors.
        int stickerSamples = 0;
        for (int y = 0; y < screenshot.getHeight(); y += 12) {
            for (int x = 0; x < screenshot.getWidth(); x += 12) {
                int pixel = screenshot.getPixel(x, y);
                int red = Color.red(pixel);
                int green = Color.green(pixel);
                int blue = Color.blue(pixel);
                int brightest = Math.max(red, Math.max(green, blue));
                int darkest = Math.min(red, Math.min(green, blue));
                if (brightest - darkest > 165) {
                    if (++stickerSamples >= 20) return true;
                }
            }
        }
        return false;
    }

    @Test
    public void measuresVirtualCubeStartupRestartAndTurns() {
        String build = InstrumentationRegistry.getArguments().getString("trainerPerformanceCheck");
        boolean baseline = "baseline".equals(build);
        Assume.assumeTrue(baseline || "candidate".equals(build));
        String[] turns = {"R", "U2", "F", "L2", "D", "B2", "R2", "U", "F2", "L", "D2", "B"};
        List<Long> startupTimes = new ArrayList<>();
        List<Long> restartTimes = new ArrayList<>();
        List<Long> turnTimes = new ArrayList<>();
        int timedOutTurns = 0;
        for (int trial = 0; trial < 4; trial++) {
            long launchStarted = SystemClock.uptimeMillis();
            try (ActivityScenario<CubeGLActivity> scenario = ActivityScenario.launch(CubeGLActivity.class)) {
                String gameId = awaitReadyGame(null);
                if (trial > 0) startupTimes.add(SystemClock.uptimeMillis() - launchStarted);
                AtomicReference<Cube> cubeRef = new AtomicReference<>();
                scenario.onActivity(activity -> {
                    GLView view = activity.findViewById(R.id.glview);
                    cubeRef.set(view.getGlrenderer().getCube());
                });
                Cube cube = cubeRef.get();
                for (String turn : turns) {
                    long turnStarted = SystemClock.uptimeMillis();
                    InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> cube.beginRotate(turn));
                    long deadline = turnStarted + (baseline ? 30_000 : 10_000);
                    while (!cube.isIdle() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(10);
                    if (!cube.isIdle()) {
                        assertTrue("Timed out waiting for turn " + turn, baseline);
                        if (trial > 0) timedOutTurns++;
                        Log.i("CubePerformance", "turn " + turn + " exceeded the 30 s baseline limit");
                        break;
                    }
                    if (trial > 0) turnTimes.add(SystemClock.uptimeMillis() - turnStarted);
                }
                long restartStarted = SystemClock.uptimeMillis();
                clickVisibleControl(CubeGLActivity.class, R.id.replay);
                awaitReadyGame(gameId);
                if (trial > 0) restartTimes.add(SystemClock.uptimeMillis() - restartStarted);
            } finally {
                finishGameActivities();
            }
        }
        logTimings("startup", startupTimes);
        logTimings("restart", restartTimes);
        logTimings("turn", turnTimes);
        Log.i("CubePerformance", "recorded_turns=" + turnTimes.size() + " timed_out_turns=" + timedOutTurns
                + " expected_turns=" + (3 * turns.length));
    }

    private void logTimings(String operation, List<Long> timings) {
        if (timings.isEmpty()) {
            Log.i("CubePerformance", operation + " count=0");
            return;
        }
        Collections.sort(timings);
        int p95Index = (int) Math.ceil(timings.size() * 0.95) - 1;
        Log.i("CubePerformance", operation + " count=" + timings.size()
                + " median_ms=" + timings.get(timings.size() / 2)
                + " p95_ms=" + timings.get(p95Index) + " samples_ms=" + timings);
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    public void stagingBackendRegistersSolvesAndReturnsGameHistory() throws IOException {
        Assume.assumeTrue(stagingEnabled());
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        OkHttpClient client = PlayerApi.client(context);
        String name = PlayerApi.name(context);
        String url = context.getString(R.string.SERVER_URL);
        HttpUrl history = HttpUrl.get(url + "/myLastGames").newBuilder()
                .addQueryParameter("username", name).build();
        Request historyRequest = new Request.Builder().url(history).build();
        // Enter an online flow without first going through the welcome screen.
        assertNotNull(responseBody(client, historyRequest));

        try (ActivityScenario<CubeGLActivity> scenario = ActivityScenario.launch(CubeGLActivity.class)) {
            awaitReadyGame(null);
            AtomicReference<String> faces = new AtomicReference<>();
            AtomicReference<String> colors = new AtomicReference<>();
            scenario.onActivity(activity -> {
                GLView view = activity.findViewById(R.id.glview);
                Cube cube = view.getGlrenderer().getCube();
                faces.set(cube.getCubeRepresentationByFaces());
                colors.set(String.join(",", cube.getColors()));
            });
            assertEquals("ok", post(client, url + "/check_if_valid",
                    new FormBody.Builder().add("cubeString", faces.get())));
            clickVisibleControl(CubeGLActivity.class, R.id.solve);
            chooseKociemba();
            scenario.onActivity(activity -> {
                activity.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                assertEquals("Slow should stay on the left", View.LAYOUT_DIRECTION_LTR,
                        activity.slider.getLayoutDirection());
                activity.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_LOCALE);
                View restart = activity.findViewById(R.id.replay);
                Rect bounds = new Rect();
                assertTrue("Restart should remain available while moves and speed controls are shown",
                        restart.getGlobalVisibleRect(bounds) && bounds.height() == restart.getHeight());
            });
            clickVisibleControl(CubeGLActivity.class, R.id.play_btn);
            clickVisibleControl(CubeGLActivity.class, R.id.pause_btn);
            assertTrue("The cube should stay visible during playback",
                    visibleControl(CubeGLActivity.class, R.id.glview, false));
            savePlayScreenshot("solution-playback", CubeGLActivity.class);
            scenario.onActivity(activity -> activity.slider.setProgress(7));
            clickVisibleControl(CubeGLActivity.class, R.id.play_btn);
            awaitSolvedCube();

            long deadline = SystemClock.uptimeMillis() + 10_000;
            do {
                String games = responseBody(client, historyRequest);
                for (String game : games.split("\n")) {
                    if (game.contains(colors.get()) && game.contains("Kociemba")) {
                        verifyHistoryCanOpenACube();
                        return;
                    }
                }
                SystemClock.sleep(100);
            } while (SystemClock.uptimeMillis() < deadline);
            throw new AssertionError("Expected the solved cube and its method in private game history");
        }
    }

    private void verifyHistoryCanOpenACube() {
        try (ActivityScenario<MyLastGames> screen = ActivityScenario.launch(MyLastGames.class)) {
            clickVisibleControl(MyLastGames.class, R.id.view_saved_cube);
            long deadline = SystemClock.uptimeMillis() + 10_000;
            while (SystemClock.uptimeMillis() < deadline) {
                if (visibleControl(CubeFromDB.class, R.id.glview, false)) return;
                SystemClock.sleep(50);
            }
            throw new AssertionError("Expected the saved cube preview to open");
        }
    }

    private void awaitSolvedCube() {
        long deadline = SystemClock.uptimeMillis() + 100_000;
        long lastMove = SystemClock.uptimeMillis();
        String previousFaces = null;
        AtomicBoolean solved = new AtomicBoolean();
        AtomicReference<String> currentFaces = new AtomicReference<>();
        AtomicReference<String> playbackStatus = new AtomicReference<>("The game activity is not resumed");
        do {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (!(activity instanceof CubeGLActivity) || activity.isFinishing()) continue;
                    GLView view = activity.findViewById(R.id.glview);
                    Cube cube = view.getGlrenderer().getCube();
                    if (cube == null) continue;
                    String faces = cube.getCubeRepresentationByFaces();
                    currentFaces.set(faces);
                    TextView moves = activity.findViewById(R.id.solve_notations);
                    playbackStatus.set("faces=" + faces + ", turnState=" + cube.getStatus()
                            + ", movesVisible=" + moves.isShown() + ", moves=" + moves.getText());
                    solved.set(view.isShown() && view.cubeReady() && SOLVED_FACES.equals(faces));
                }
            });
            if (solved.get()) return;
            String faces = currentFaces.get();
            if (faces != null && !faces.equals(previousFaces)) {
                previousFaces = faces;
                lastMove = SystemClock.uptimeMillis();
            } else if (SystemClock.uptimeMillis() - lastMove > 15_000) {
                throw new AssertionError("No playback progress for 15 seconds. " + playbackStatus.get());
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Playback should solve the displayed cube. " + playbackStatus.get());
    }

    private void chooseKociemba() {
        long deadline = SystemClock.uptimeMillis() + 25_000;
        AtomicBoolean selected = new AtomicBoolean();
        do {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (View window : WindowInspector.getGlobalWindowViews()) {
                    ArrayList<View> options = new ArrayList<>();
                    window.findViewsWithText(options, "Kociemba, steps:", View.FIND_VIEWS_WITH_TEXT);
                    for (View option : options) {
                        if (!option.isShown() || !option.isLaidOut() || !(option.getParent() instanceof ListView)) continue;
                        ListView methods = (ListView) option.getParent();
                        int position = methods.getPositionForView(option);
                        assertEquals("Expected all three solving methods", 3, methods.getCount());
                        selected.set(methods.performItemClick(option, position, methods.getItemIdAtPosition(position)));
                        return;
                    }
                }
            });
            if (selected.get()) return;
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Solve should show the Kociemba method");
    }

    private boolean stagingEnabled() {
        return "true".equals(InstrumentationRegistry.getArguments().getString("trainerBackendIntegration"));
    }

    private String post(OkHttpClient client, String url, FormBody.Builder form) throws IOException {
        return responseBody(client, new Request.Builder().url(url).post(form.build()).build());
    }

    private String responseBody(OkHttpClient client, Request request) throws IOException {
        try (Response response = client.newCall(request).execute()) {
            assertNotNull(response.body());
            return response.body().string();
        }
    }

    @After
    public void finishGameActivities() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
            for (Stage stage : new Stage[]{Stage.RESUMED, Stage.STARTED, Stage.PAUSED, Stage.STOPPED}) {
                for (Activity activity : new ArrayList<>(monitor.getActivitiesInStage(stage))) {
                    if (activity instanceof MainActivity || activity instanceof PlayingOptionsActivity
                            || activity instanceof CubeGLActivity || activity instanceof CubeFromDB
                            || activity instanceof MyLastGames) {
                        activity.finish();
                    }
                }
            }
        });
    }

    private void clickVisibleControl(Class<? extends Activity> screen, int id) {
        long deadline = SystemClock.uptimeMillis() + 15_000;
        do {
            if (visibleControl(screen, id, true)) return;
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Could not click " + screen.getSimpleName() + " control " + id);
    }

    private boolean visibleControl(Class<? extends Activity> screen, int id, boolean click) {
        AtomicBoolean found = new AtomicBoolean();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED)) {
                if (!screen.isInstance(activity) || activity.isFinishing()) continue;
                View control = activity.findViewById(id);
                if (control != null && control.isShown() && control.isLaidOut() && control.isEnabled()) {
                    found.set(!click || control.performClick());
                    return;
                }
            }
        });
        return found.get();
    }

    private String awaitReadyGame(String previousGameId) {
        AtomicReference<String> readyGameId = new AtomicReference<>();
        long deadline = SystemClock.uptimeMillis() + 20_000;
        while (readyGameId.get() == null && SystemClock.uptimeMillis() < deadline) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (!(activity instanceof CubeGLActivity) || activity.isFinishing()) continue;
                    GLView view = activity.findViewById(R.id.glview);
                    String gameId = view.getGlrenderer().getGameId();
                    if (!gameId.equals(previousGameId) && view.isShown() && view.isLaidOut() && view.cubeReady()) {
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

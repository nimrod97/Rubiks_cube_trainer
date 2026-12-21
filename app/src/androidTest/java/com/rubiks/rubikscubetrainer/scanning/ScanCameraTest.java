package com.rubiks.rubikscubetrainer.scanning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.rubiks.rubikscubetrainer.Cube;
import com.rubiks.rubikscubetrainer.GLView;
import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.Rectangle;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.opencv.android.CameraBridgeViewBase;
import org.opencv.android.OpenCVLoader;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 29)
public class ScanCameraTest {
    private static final List<String> SIDES = Arrays.asList(
            "WWOWWOWWO", "BBBBBBBBB", "RYYRYYRYY", "GGGGGGGGG", "RRWRRWRRW", "OOYOOYOOY");
    private static final String STICKERS = "ROYGBW";
    private static final Scalar[] COLORS = {
            new Scalar(237, 47, 43, 255), new Scalar(246, 123, 33, 255),
            new Scalar(238, 216, 39, 255), new Scalar(45, 196, 61, 255),
            new Scalar(40, 72, 221, 255), new Scalar(228, 230, 232, 255)
    };

    @Test
    public void rearCameraRendersOnTheScannerScreen() throws InterruptedException {
        grantCameraPermission();
        try (ActivityScenario<ScanningActivity> scanner = ActivityScenario.launch(ScanningActivity.class)) {
            Handler main = new Handler(Looper.getMainLooper());
            Bitmap frame = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
            boolean rendered = false;
            try {
                long deadline = SystemClock.uptimeMillis() + 15_000;
                do {
                    CountDownLatch copied = new CountDownLatch(1);
                    AtomicInteger result = new AtomicInteger(PixelCopy.ERROR_SOURCE_NO_DATA);
                    scanner.onActivity(activity -> {
                        CameraBridgeViewBase camera = activity.findViewById(R.id.javaCameraView);
                        if (!camera.isShown() || !camera.getHolder().getSurface().isValid()) {
                            copied.countDown();
                            return;
                        }
                        PixelCopy.request(camera, frame, status -> {
                            result.set(status);
                            copied.countDown();
                        }, main);
                    });
                    assertTrue("Camera frame copy should return", copied.await(3, TimeUnit.SECONDS));
                    rendered = result.get() == PixelCopy.SUCCESS;
                    if (!rendered) SystemClock.sleep(150);
                } while (!rendered && SystemClock.uptimeMillis() < deadline);
                assertTrue("OpenCV should draw frames from the emulator camera", rendered);
            } finally {
                frame.recycle();
            }
            expectPrompt(scanner, 1, "front");
            if ("true".equals(InstrumentationRegistry.getArguments().getString("trainerCameraFixture"))) {
                String ready = InstrumentationRegistry.getInstrumentation().getTargetContext().getString(R.string.scan_ready);
                long deadline = SystemClock.uptimeMillis() + 6_000;
                while (!ready.equals(text(scanner, R.id.scan_hint)) && SystemClock.uptimeMillis() < deadline) {
                    SystemClock.sleep(100);
                }
                assertEquals("The rear camera fixture should be recognized", ready, text(scanner, R.id.scan_hint));
                press(scanner, R.id.saveFaceButton);
                expectPrompt(scanner, 2, "left");
            }
        }
    }

    @Test
    public void reviewsSixFacesFromCameraFrames() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        grantCameraPermission();
        assertTrue("OpenCV should load on the device", OpenCVLoader.initLocal());

        try (ActivityScenario<ScanningActivity> scanner = ActivityScenario.launch(ScanningActivity.class)) {
            useSyntheticFrames(scanner);
            expectPrompt(scanner, 1, "front");
            feedStableFace(scanner, "WWWWnWWWW");
            assertEquals(instrumentation.getTargetContext().getString(R.string.scan_hold), text(scanner, R.id.scan_hint));
            feedFrame(scanner, SIDES.get(0));
            press(scanner, R.id.saveFaceButton);
            assertTrue(text(scanner, R.id.scan_hint).contains("Hold still"));
            expectPrompt(scanner, 1, "front");
            feedFrame(scanner, SIDES.get(0));
            press(scanner, R.id.saveFaceButton);
            expectPrompt(scanner, 2, "left");
            scanner.recreate();
            useSyntheticFrames(scanner);
            expectPrompt(scanner, 2, "left");

            feedStableFace(scanner, SIDES.get(0));
            press(scanner, R.id.saveFaceButton);
            assertTrue(text(scanner, R.id.scan_hint).contains("already saved"));
            expectPrompt(scanner, 2, "left");

            capture(scanner, SIDES.get(1));
            expectPrompt(scanner, 3, "back");
            press(scanner, R.id.retake_face);
            expectPrompt(scanner, 2, "left");
            capture(scanner, SIDES.get(1));
            expectPrompt(scanner, 3, "back");
            capture(scanner, SIDES.get(2));
            expectPrompt(scanner, 4, "right");
            capture(scanner, SIDES.get(3));
            expectPrompt(scanner, 5, "top");
            capture(scanner, SIDES.get(4));
            expectPrompt(scanner, 6, "bottom");
            capture(scanner, SIDES.get(5));
            verifyReview(instrumentation);
        }
    }

    private void grantCameraPermission() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        String packageName = instrumentation.getTargetContext().getPackageName();
        instrumentation.getUiAutomation().grantRuntimePermission(packageName, Manifest.permission.CAMERA);
    }

    private void useSyntheticFrames(ActivityScenario<ScanningActivity> scanner) {
        scanner.onActivity(activity -> {
            CameraBridgeViewBase camera = activity.findViewById(R.id.javaCameraView);
            camera.disableView();
            activity.onCameraViewStarted(600, 600);
        });
    }

    private void verifyReview(Instrumentation instrumentation) {
        AtomicReference<List<String>> capturedFaces = new AtomicReference<>();
        AtomicReference<String> renderedFaces = new AtomicReference<>();
        AtomicReference<Activity> originalReview = new AtomicReference<>();
        boolean staging = "true".equals(InstrumentationRegistry.getArguments().getString("trainerBackendIntegration"));
        long deadline = SystemClock.uptimeMillis() + 30_000;
        while (SystemClock.uptimeMillis() < deadline && renderedFaces.get() == null) {
            instrumentation.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (!(activity instanceof PlayingWithScannedCube)) continue;
                    GLView view = activity.findViewById(R.id.glview);
                    View confirm = activity.findViewById(R.id.Continue);
                    if (!view.isShown() || !view.isLaidOut() || !view.cubeReady() || !confirm.isShown()) continue;
                    capturedFaces.set(activity.getIntent().getStringArrayListExtra("faces"));
                    renderedFaces.set(view.getGlrenderer().getCube().getCubeRepresentationByFaces());
                    originalReview.set(activity);
                    changeFirstSticker(activity, 36);
                    activity.recreate();
                    break;
                }
            });
            if (renderedFaces.get() == null) SystemClock.sleep(100);
        }
        assertEquals(SIDES, capturedFaces.get());
        assertEquals("UUFUUFUUFRRRRRRRRRFFDFFDFFDDDBDDBDDBLLLLLLLLLUBBUBBUBB", renderedFaces.get());
        verifyCorrectionSurvivesRecreation(instrumentation, originalReview.get(), staging);
        if (staging) {
            correctStickerAfterValidationError(instrumentation);
            awaitValidatedScan(instrumentation);
        }
    }

    private void verifyCorrectionSurvivesRecreation(Instrumentation instrumentation, Activity original,
                                                    boolean staging) {
        long deadline = SystemClock.uptimeMillis() + 20_000;
        AtomicBoolean restored = new AtomicBoolean();
        do {
            instrumentation.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (activity == original || !(activity instanceof PlayingWithScannedCube)) continue;
                    GLView view = activity.findViewById(R.id.glview);
                    View confirm = activity.findViewById(R.id.Continue);
                    if (!view.cubeReady() || !confirm.isShown()) continue;
                    assertEquals("R", view.getGlrenderer().getCube().getColors().get(0));
                    if (staging) confirm.performClick();
                    restored.set(true);
                }
            });
            if (restored.get()) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Review should restore the corrected sticker when recreated");
    }

    private void correctStickerAfterValidationError(Instrumentation instrumentation) {
        long deadline = SystemClock.uptimeMillis() + 20_000;
        AtomicBoolean rejected = new AtomicBoolean();
        do {
            instrumentation.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (!(activity instanceof PlayingWithScannedCube)) continue;
                    TextView instructions = activity.findViewById(R.id.instructions_text);
                    View confirm = activity.findViewById(R.id.Continue);
                    if (confirm.isEnabled() && instructions.isShown()
                            && activity.getString(R.string.scan_validation_invalid).contentEquals(instructions.getText())) {
                        changeFirstSticker(activity, 1);
                        confirm.performClick();
                        rejected.set(true);
                    }
                }
            });
            if (rejected.get()) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Review should explain the invalid sticker colors and allow a retry");
    }

    private void changeFirstSticker(Activity activity, int colorSource) {
        GLView view = activity.findViewById(R.id.glview);
        Cube cube = view.getGlrenderer().getCube();
        int texture = cube.getParts().get(colorSource).getRectangle().getTextureId();
        cube.getParts().get(0).setRectangle(new Rectangle(cube.getQuad(), texture));
    }

    private void awaitValidatedScan(Instrumentation instrumentation) {
        long deadline = SystemClock.uptimeMillis() + 20_000;
        AtomicBoolean solveVisible = new AtomicBoolean();
        do {
            instrumentation.runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (activity instanceof PlayingWithScannedCube) {
                        solveVisible.set(activity.findViewById(R.id.solve).isShown());
                    }
                }
            });
            if (solveVisible.get()) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("The scanned cube should pass backend validation and show Solve");
    }

    private void capture(ActivityScenario<ScanningActivity> scanner, String stickers) {
        feedStableFace(scanner, stickers);
        press(scanner, R.id.saveFaceButton);
    }

    private void feedStableFace(ActivityScenario<ScanningActivity> scanner, String stickers) {
        feedFrame(scanner, stickers);
        feedFrame(scanner, stickers);
    }

    private void feedFrame(ActivityScenario<ScanningActivity> scanner, String stickers) {
        SystemClock.sleep(230);
        scanner.onActivity(activity -> {
            Mat frame = new Mat(600, 600, CvType.CV_8UC4, new Scalar(21, 25, 29, 255));
            CameraBridgeViewBase.CvCameraViewFrame cameraFrame = new CameraBridgeViewBase.CvCameraViewFrame() {
                @Override public Mat rgba() { return frame; }
                @Override public Mat gray() { throw new UnsupportedOperationException("Uses RGBA frames"); }
                @Override public void release() { frame.release(); }
            };
            try {
                for (int i = 0; i < stickers.length(); i++) {
                    int sticker = STICKERS.indexOf(stickers.charAt(i));
                    if (sticker < 0) continue;
                    int x = 100 + 200 * (i % 3);
                    int y = 100 + 200 * (i / 3);
                    Imgproc.rectangle(frame, new Point(x - 70, y - 70), new Point(x + 70, y + 70),
                            COLORS[sticker], Imgproc.FILLED);
                }
                activity.onCameraFrame(cameraFrame);
            } finally {
                cameraFrame.release();
            }
        });
    }

    private void expectPrompt(ActivityScenario<ScanningActivity> scanner, int number, String side) {
        assertEquals("Face " + number + " of 6 - " + side, text(scanner, R.id.face_text));
        scanner.onActivity(activity -> {
            View capture = activity.findViewById(R.id.saveFaceButton);
            Rect bounds = new Rect();
            assertTrue("Capture must stay completely on-screen",
                    capture.getGlobalVisibleRect(bounds) && bounds.height() == capture.getHeight());
        });
    }

    private String text(ActivityScenario<ScanningActivity> scanner, int id) {
        AtomicReference<String> result = new AtomicReference<>();
        scanner.onActivity(activity -> result.set(((TextView) activity.findViewById(id)).getText().toString()));
        return result.get();
    }

    private void press(ActivityScenario<ScanningActivity> scanner, int id) {
        AtomicBoolean pressed = new AtomicBoolean();
        scanner.onActivity(activity -> {
            View button = activity.findViewById(id);
            pressed.set(button.isShown() && button.isEnabled() && button.performClick());
        });
        assertTrue("The scanner control should accept the click", pressed.get());
    }

    @After
    public void closeReview() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED)) {
                if (activity instanceof PlayingWithScannedCube) activity.finish();
            }
        });
    }
}

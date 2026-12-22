package com.rubiks.rubikscubetrainer.scanning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Instrumentation;
import android.content.pm.PackageManager;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.activities.CubeGLActivity;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 29)
public class CameraPermissionTest {
    private boolean changedPermissionFlags;

    @Test
    public void blockedCameraPermissionStillAllowsVirtualPractice() throws IOException {
        configureDenial("user-set user-fixed");
        try (ActivityScenario<PlayingOptionsActivity> home = ActivityScenario.launch(PlayingOptionsActivity.class)) {
            home.onActivity(activity -> assertTrue(activity.findViewById(R.id.scan_button).performClick()));
            awaitPermissionHint(home, false);
            home.onActivity(activity -> assertTrue(activity.findViewById(R.id.play_in_the_app_button).performClick()));
            Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
            AtomicBoolean practiceOpened = new AtomicBoolean();
            long deadline = SystemClock.uptimeMillis() + 8_000;
            do {
                instrumentation.runOnMainSync(() -> practiceOpened.set(ActivityLifecycleMonitorRegistry
                        .getInstance().getActivitiesInStage(Stage.RESUMED).stream()
                        .anyMatch(activity -> activity instanceof CubeGLActivity)));
                if (!practiceOpened.get()) SystemClock.sleep(100);
            } while (!practiceOpened.get() && SystemClock.uptimeMillis() < deadline);
            assertTrue("Virtual practice should open with camera access blocked", practiceOpened.get());
            instrumentation.runOnMainSync(() -> ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED).stream()
                    .filter(activity -> activity instanceof CubeGLActivity)
                    .forEach(activity -> activity.finish()));
        }
    }

    @Test
    public void explainsCameraAccessBeforeRequestingItAgain() throws IOException {
        configureDenial("user-set");
        try (ActivityScenario<PlayingOptionsActivity> home = ActivityScenario.launch(PlayingOptionsActivity.class)) {
            home.onActivity(activity -> assertTrue(activity.findViewById(R.id.scan_button).performClick()));
            awaitPermissionHint(home, true);
        }
    }

    private void awaitPermissionHint(ActivityScenario<PlayingOptionsActivity> home, boolean canRetry) {
        AtomicBoolean visible = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 8_000;
        do {
            home.onActivity(activity -> visible.set(activity.findViewById(R.id.scan_permission_hint).isShown()
                    && activity.findViewById(R.id.scan_permission_retry).isShown() == canRetry));
            if (!visible.get()) SystemClock.sleep(100);
        } while (!visible.get() && SystemClock.uptimeMillis() < deadline);
        assertTrue("Home should explain the camera permission and offer a retry when Android allows one", visible.get());
    }

    private void configureDenial(String flags) throws IOException {
        assertEquals(PackageManager.PERMISSION_DENIED, InstrumentationRegistry.getInstrumentation()
                .getTargetContext().checkSelfPermission(Manifest.permission.CAMERA));
        changedPermissionFlags = true;
        updatePermissionFlags("set-permission-flags", flags);
    }

    @After
    public void clearTestPermissionFlags() throws IOException {
        if (changedPermissionFlags) updatePermissionFlags("clear-permission-flags", "user-set user-fixed");
    }

    private void updatePermissionFlags(String operation, String flags) throws IOException {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        String packageName = instrumentation.getTargetContext().getPackageName();
        ParcelFileDescriptor output = instrumentation.getUiAutomation().executeShellCommand(
                "pm " + operation + " " + packageName + " " + Manifest.permission.CAMERA + " " + flags);
        try (BufferedReader response = new BufferedReader(new InputStreamReader(
                new ParcelFileDescriptor.AutoCloseInputStream(output), StandardCharsets.UTF_8))) {
            assertEquals("Changing camera permission flags should succeed", null, response.readLine());
        }
    }
}

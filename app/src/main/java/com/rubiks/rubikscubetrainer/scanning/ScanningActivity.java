package com.rubiks.rubikscubetrainer.scanning;

import static org.opencv.core.Core.mean;
import static org.opencv.imgproc.Imgproc.putText;
import static org.opencv.imgproc.Imgproc.rectangle;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.rubiks.rubikscubetrainer.R;

import org.opencv.android.CameraBridgeViewBase;
import org.opencv.android.CameraBridgeViewBase.CvCameraViewListener2;
import org.opencv.android.JavaCameraView;
import org.opencv.android.OpenCVLoader;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;

import java.util.ArrayList;


// This activity is responsible for scanning the cube face after face
// it draws 9 cubbies templates that make it easier for the user to see if he
// scans correctly or needs to be in more light room, etc.
// The suitable layout for it is the 'activity_scanning'

public class ScanningActivity extends Activity implements CvCameraViewListener2 {
    private JavaCameraView camera;
    private Mat mRgba;
    private Scalar colorText = new Scalar(0, 0, 0, 255);
    private Button saveFaceButton;
    private Button retake;
    private TextView hint;
    private TextView guidance;
    private ProgressBar progress;
    private final ScanSession scan = new ScanSession();
    private TextView faceText;

    private int thicknessRect = 13;
    private ArrayList<Square> squares;
    private static final String[] GUIDANCE = {
            "Choose a front and a top. Match the nine stickers to the squares.",
            "Keep the original top up. Turn the whole cube to show its left face.",
            "Keep the same top up. Turn the cube again to show its back.",
            "Keep the same top up. Turn once more to show its right face.",
            "Return to the front, then tip the cube to show the top. Keep the original back at the upper edge.",
            "Return to the front, then tip the cube to show the bottom. Keep the original front at the upper edge."
    };
    private volatile String previousSample;
    private volatile String sampledColors;
    private Point[] squareLocations = {
            new Point(-1, -1), new Point(0, -1), new Point(1, -1),
            new Point(-1, 0), new Point(0, 0), new Point(1, 0),
            new Point(-1, 1), new Point(0, 1), new Point(1, 1)};

    private long timeOffset; // every 200ms we look in new frame for processing colors

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_scanning);
        saveFaceButton = findViewById(R.id.saveFaceButton);
        faceText = findViewById(R.id.face_text);
        hint = findViewById(R.id.scan_hint);
        guidance = findViewById(R.id.scan_guidance);
        progress = findViewById(R.id.scan_progress);
        retake = findViewById(R.id.retake_face);
        ArrayList<String> saved = savedInstanceState == null ? null : savedInstanceState.getStringArrayList("faces");
        if (saved != null) for (String face : saved) scan.capture(face);
        retake.setOnClickListener(view -> {
            scan.back();
            sampledColors = null;
            previousSample = null;
            updatePrompt();
        });
        updatePrompt();
        camera = findViewById(R.id.javaCameraView);
        camera.setCvCameraViewListener(this);
        saveFaceButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveFaceColors();
            }
        });
    }


    @Override
    public Mat onCameraFrame(CameraBridgeViewBase.CvCameraViewFrame inputFrame) {
        mRgba = inputFrame.rgba();
        if (squares == null) {
            Point tempCenter = new Point(mRgba.width() / 2, mRgba.height() / 2);
            int span = Math.min(mRgba.width(), mRgba.height());
            int squareLayoutDistance = Math.min(200, span / 3);
            int sizeRect = Math.max(1, squareLayoutDistance * 5 / 8);
            squares = new ArrayList<>();
            for (Point squareLocation : squareLocations) {
                squares.add(new Square(new Point(squareLocation.x * squareLayoutDistance + tempCenter.x, squareLocation.y * squareLayoutDistance + tempCenter.y), sizeRect));
            }
        }
        if (System.currentTimeMillis() - timeOffset >= 200)
            processColor();
        drawSquares();
        return mRgba;
    }

    private void processColor() {
        StringBuilder colors = new StringBuilder(9);
        for (Square s : squares) {
            Mat rectRgba = mRgba.submat(s.getRect());
            try {
                s.setColorRgb(mean(rectRgba));
                colors.append(s.getColor());
            } finally {
                rectRgba.release();
            }
        }
        String current = colors.toString();
        boolean wasReady = sampledColors != null;
        sampledColors = current.equals(previousSample) && ScanSession.hasRecognizedStickers(current)
                ? current : null;
        previousSample = current;
        timeOffset = System.currentTimeMillis();
        boolean ready = sampledColors != null;
        if (wasReady != ready) {
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed() && ready == (sampledColors != null)) {
                    hint.setText(ready ? R.string.scan_ready : R.string.scan_hold);
                }
            });
        }
    }

    private void drawSquares() {
        // draw 9 cubbies templates on the camera screen
        for (int i = 0; i < squares.size(); i++) {
            Square s = squares.get(i);
            Scalar showColor = charToRGB(s.getColor());
            rectangle(mRgba, s.getTopLeftPoint(), s.getBottomRightPoint(), colorText, thicknessRect + 7);
            rectangle(mRgba, s.getTopLeftPoint(), s.getBottomRightPoint(), showColor, thicknessRect);
            Point textDrawPoint = new Point(s.getTopLeftPoint().x, s.getCenter().y);
            putText(mRgba, s.getColor(), textDrawPoint, 1, Math.max(1, mRgba.height() / 180.0), colorText, 3);
        }

    }

    void saveFaceColors() {
        String colors = sampledColors;
        String issue = scan.capture(colors);
        if (issue != null) {
            hint.setText(issue);
            return;
        }
        sampledColors = null;
        previousSample = null;
        saveFaceButton.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (scan.size() == ScanSession.FACES.length) {
            saveFaceButton.setEnabled(false);
            Intent review = new Intent(this, PlayingWithScannedCube.class);
            review.putStringArrayListExtra("faces", scan.snapshot());
            startActivity(review);
            finish();
        } else {
            updatePrompt();
        }
    }

    private void updatePrompt() {
        int step = scan.size();
        if (step == ScanSession.FACES.length) return;
        faceText.setText(getString(R.string.scan_step, step + 1, ScanSession.FACES[step]));
        guidance.setText(GUIDANCE[step]);
        progress.setProgress(step);
        hint.setText(R.string.scan_hold);
        retake.setVisibility(step == 0 ? View.GONE : View.VISIBLE);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putStringArrayList("faces", scan.snapshot());
    }

    Scalar charToRGB(String color) {
        Scalar showColor;
        switch (color) {
            case "R":
                showColor = new Scalar(255, 0, 0);
                break;
            case "G":
                showColor = new Scalar(0, 255, 0);
                break;
            case "B":
                showColor = new Scalar(0, 0, 255);
                break;
            case "Y":
                showColor = new Scalar(255, 255, 0);
                break;
            case "O":
                showColor = new Scalar(255, 165, 0);
                break;
            case "W":
                showColor = new Scalar(255, 255, 255);
                break;
            default: //case "n" - none
                showColor = new Scalar(0, 0, 0);
                break;
        }
        return showColor;
    }

    @Override
    public void onPause() {
        super.onPause();
        if (camera != null)
            camera.disableView();
    }

    public void onDestroy() {
        super.onDestroy();
        if (camera != null)
            camera.disableView();
    }

    @Override
    public void onCameraViewStarted(int width, int height) {
        squares = null;
        sampledColors = null;
        previousSample = null;
        timeOffset = 0;
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed() && sampledColors == null) {
                hint.setText(R.string.scan_hold);
            }
        });
    }

    public void onCameraViewStopped() {
    }

    @Override
    public void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            hint.setText("Allow camera access to scan. Go back and open the scanner again.");
            saveFaceButton.setEnabled(false);
        } else if (OpenCVLoader.initLocal()) {
            camera.setCameraPermissionGranted();
            saveFaceButton.setEnabled(true);
            camera.enableView();
        } else {
            hint.setText("Camera scanning could not start. Reopen the scanner or practice with a virtual cube.");
            saveFaceButton.setEnabled(false);
        }

    }


}

package com.rubiks.rubikscubetrainer.scanning;

import com.rubiks.rubikscubetrainer.PlayerApi;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;

import com.rubiks.rubikscubetrainer.GLView;
import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.SolutionSteps;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

// This activity is responsible for all the functionalities that related to
// playing with cube that was scanned by the user
// and the suitable layout for it is the 'activity_playing_with_scanned_cube'

public class PlayingWithScannedCube extends FragmentActivity {
    private static final String REVIEW_COLORS = "reviewColors";
    private String[] reviewColors;
    private GLView glview;
    public ImageView undoBtn;
    public Button solveBtn;
    private SolutionSteps solutionSteps;
    public TextView solveAloneGreeting;
    private OkHttpClient okHttpClient;
    private Button continueBtn;
    public Button replayBtn;
    public Button backToHomeBtn;
    public ImageView playBtn;
    public ImageView pauseBtn;
    public SeekBar slider;
    private View playbackSpeed;
    private TextView instructionText;
    private boolean isPaused;
    private String solvingMethod;
    private int rotationSpeed;
    private volatile int stepIndex;
    private String[] steps;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ArrayList<String> captured = getIntent().getStringArrayListExtra("faces");
        if (captured == null || captured.size() != ScanSession.FACES.length) {
            startActivity(new Intent(this, ScanningActivity.class));
            finish();
            return;
        }
        String capturedColors = String.join("", captured);
        if (!capturedColors.matches("[ROYGBW]{54}")) {
            startActivity(new Intent(this, ScanningActivity.class));
            finish();
            return;
        }
        reviewColors = savedInstanceState == null ? null : savedInstanceState.getStringArray(REVIEW_COLORS);
        if (reviewColors == null) {
            reviewColors = new String[54];
            for (int i = 0; i < reviewColors.length; i++) {
                reviewColors[i] = String.valueOf(capturedColors.charAt(i));
            }
        }
        setContentView(R.layout.activity_playing_with_scanned_cube);
        isPaused = true;
        rotationSpeed = 1000;
        glview = findViewById(R.id.glview);
        undoBtn = findViewById(R.id.undo_btn);
        solveBtn = findViewById(R.id.solve);
        solveAloneGreeting = findViewById(R.id.solve_alone_greeting);
        okHttpClient = PlayerApi.client(this);
        continueBtn = findViewById(R.id.Continue);
        replayBtn = findViewById(R.id.replay);
        backToHomeBtn = findViewById(R.id.back_to_home_screen);
        playBtn = findViewById(R.id.play_btn);
        pauseBtn = findViewById(R.id.pause_btn);
        solutionSteps = new SolutionSteps(this, () -> {
            if (pauseBtn.isShown()) pauseBtn.performClick();
        });
        String displayName = PlayerApi.displayName(this);
        if (!displayName.isEmpty()) {
            TextView playerName = findViewById(R.id.player_display_name);
            playerName.setText(getString(R.string.playing_as, displayName));
            playerName.setVisibility(View.VISIBLE);
        }
        slider = findViewById(R.id.slider);
        playbackSpeed = findViewById(R.id.playback_speed_controls);
        instructionText = findViewById(R.id.instructions_text);
        continueBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // check if the cube is valid
                if (!glview.cubeReady()) {
                    Toast.makeText(getApplicationContext(), "Wait for the cube to finish turning", Toast.LENGTH_SHORT).show();
                    return;
                }
                continueBtn.setEnabled(false);
                continueBtn.setText(R.string.scan_validating);
                String cubeString = glview.getGlrenderer().getCube().getCubeRepresentationByFaces();
                List<String> colors = glview.getGlrenderer().getCube().getColors();
                RequestBody formbody = new FormBody.Builder()
                        .add("cubeString", cubeString)
                        .build();
                Request request = new Request.Builder().url(getString(R.string.SERVER_URL) + "/check_if_valid")
                        .post(formbody)
                        .build();
                okHttpClient.newCall(request).enqueue(new Callback() {
                    @Override
                    public void onFailure(@NotNull Call call, @NotNull IOException e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (isDestroyed() || isFinishing()) return;
                                showScanValidationMessage(R.string.scan_validation_unavailable);
                            }
                        });
                    }

                    @Override
                    public void onResponse(@NonNull Call call, @NonNull Response response) {
                        final String result;
                        try (Response reply = response) {
                            result = reply.isSuccessful() && reply.body() != null
                                    ? reply.body().string().trim() : "";
                        } catch (IOException error) {
                            onFailure(call, error);
                            return;
                        }
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (isDestroyed() || isFinishing()) return;
                                if (!glview.cubeReady() || !cubeString.equals(glview.getGlrenderer().getCube().getCubeRepresentationByFaces())) {
                                    showScanValidationMessage(R.string.scan_validation_changed);
                                    return;
                                }
                                if ("ok".equals(result)) {
                                    continueBtn.setEnabled(true);
                                    continueBtn.setText(R.string.Continue);
                                    instructionText.setVisibility(View.GONE);
                                    v.setVisibility(View.GONE);
                                    solveBtn.setVisibility(View.VISIBLE);
                                    undoBtn.setVisibility(View.VISIBLE);
                                    saveCubeState(colors, null);
                                    glview.setMode(3);
                                } else {
                                    showScanValidationMessage("error".equals(result)
                                            ? R.string.scan_validation_invalid : R.string.scan_validation_unavailable);
                                }
                            }
                        });
                    }
                });

            }
        });
        undoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (glview.getGlrenderer().getSolveFlag()) {
                    if (stepIndex >= 1 && glview.cubeReady()) {
                        String s = steps[stepIndex - 1];
                        s = s.replace(" ", "");
                        StringBuilder lastStep = new StringBuilder(s);
                        if (!lastStep.toString().contains("2")) {
                            if (lastStep.substring(lastStep.length() - 1).equals("'"))
                                lastStep.deleteCharAt(lastStep.length() - 1);
                            else
                                lastStep.append("'");
                        }

                        stepIndex--;
                        glview.getGlrenderer().getCube().beginRotate(lastStep.toString());
                        solutionSteps.highlight(stepIndex);

                    }
                } else
                    glview.cancelMove();
            }

        });
        pauseBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isPaused = true;
                v.setVisibility(View.GONE);
                playBtn.setVisibility(View.VISIBLE);
                undoBtn.setVisibility(View.VISIBLE);
            }
        });
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isPaused = false;
                playback.removeCallbacks(nextMove);
                playback.post(nextMove);
                pauseBtn.setVisibility(View.VISIBLE);
                undoBtn.setVisibility(View.GONE);
                v.setVisibility(View.GONE);
            }
        });

        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                switch (progress) {
                    case 1:
                        rotationSpeed = 4000;
                        break;
                    case 2:
                        rotationSpeed = 2000;
                        break;
                    case 3:
                        rotationSpeed = 1500;
                        break;
                    case 4:
                        rotationSpeed = 1000;
                        break;
                    case 5:
                        rotationSpeed = 666;
                        break;
                    case 6:
                        rotationSpeed = 500;
                        break;
                    default: //7
                        rotationSpeed = 350;
                        break;
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {

            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                switch (seekBar.getProgress()) {
                    case 1:
                        rotationSpeed = 4000;
                        break;
                    case 2:
                        rotationSpeed = 2000;
                        break;
                    case 3:
                        rotationSpeed = 1500;
                        break;
                    case 4:
                        rotationSpeed = 1000;
                        break;
                    case 5:
                        rotationSpeed = 666;
                        break;
                    case 6:
                        rotationSpeed = 500;
                        break;
                    default: //7
                        rotationSpeed = 350;
                        break;
                }
            }
        });
        solveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!glview.cubeReady()) {
                    Toast.makeText(getApplicationContext(), "Wait for the cube to finish turning", Toast.LENGTH_SHORT).show();
                    return;
                }
                solveBtn.setEnabled(false);
                solveBtn.setText(R.string.solve_waiting);
                String cubeString = glview.getGlrenderer().getCube().getCubeRepresentationByFaces();
                List<String> colors = glview.getGlrenderer().getCube().getColors();
                RequestBody formbody = new FormBody.Builder()
                        .add("cubeString", cubeString)
                        .add("generatedColors", String.join(",", colors))
                        .build();
                Request request = new Request.Builder().url(getString(R.string.SERVER_URL) + "/solve")
                        .post(formbody)
                        .build();
                okHttpClient.newCall(request).enqueue(new Callback() {
                    @Override
                    public void onFailure(@NotNull Call call, @NotNull IOException e) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (isDestroyed() || isFinishing()) return;
                                solveBtn.setEnabled(true);
                                solveBtn.setText(R.string.solve);
                                Toast.makeText(getApplicationContext(), R.string.solution_unavailable, Toast.LENGTH_LONG).show();
                            }
                        });
                    }

                    @Override
                    public void onResponse(@NotNull Call call, @NotNull Response response) throws IOException {
                        final String body;
                        try (Response reply = response) {
                            body = reply.isSuccessful() && reply.body() != null ? reply.body().string() : "";
                        } catch (IOException error) {
                            onFailure(call, error);
                            return;
                        }
                        final String[] solutions = body.split("\n", -1);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (isDestroyed() || isFinishing()) return;
                                solveBtn.setText(R.string.solve);
                                if (solutions.length == 3) {
                                    String[] numOfSteps = {String.valueOf(solutions[0].isEmpty() ? 0 : solutions[0].split(",").length), String.valueOf(solutions[1].isEmpty() ? 0 : solutions[1].split(",").length), String.valueOf(solutions[2].isEmpty() ? 0 : solutions[2].split(" ").length)};
                                    String[] algorithms = new String[]{"Beginner, steps: " + numOfSteps[0], "CFOP, steps: " + numOfSteps[1], "Kociemba, steps: " + numOfSteps[2]};
                                    new AlertDialog.Builder(PlayingWithScannedCube.this)
                                            .setTitle("Choose a solving method")
                                            .setItems(algorithms, new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(DialogInterface dialog, int which) {
                                                    if (!glview.cubeReady() || !cubeString.equals(glview.getGlrenderer().getCube().getCubeRepresentationByFaces())) {
                                                        Toast.makeText(getApplicationContext(), "Cube changed. Tap Solve again.", Toast.LENGTH_SHORT).show();
                                                        return;
                                                    }
                                                    switch (which) {
                                                        case 0:
                                                            solvingMethod = "Beginner";
                                                            break;
                                                        case 1:
                                                            solvingMethod = "CFOP";
                                                            break;
                                                        default:
                                                            solvingMethod = "Kociemba";
                                                            break;
                                                    }
                                                    glview.getGlrenderer().setSolveFlag(true);
                                                    // The solving scene will be called from saveCubeState
                                                    saveCubeState(colors, solutions);
                                                }
                                            })
                                            .show()
                                            .setOnDismissListener(dialog -> {
                                                if (!glview.getGlrenderer().getSolveFlag()) solveBtn.setEnabled(true);
                                            });
                                } else {
                                    solveBtn.setEnabled(true);
                                    Toast.makeText(getApplicationContext(), "No solution returned. Check the cube and try again.", Toast.LENGTH_SHORT).show();
                                }
                            }
                        });
                    }
                });
            }
        });
        replayBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(PlayingWithScannedCube.this, ScanningActivity.class);
                startActivity(intent);
                finish();
            }
        });

        backToHomeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(PlayingWithScannedCube.this, PlayingOptionsActivity.class);
                startActivity(intent);
                finish();
            }
        });

    }

    private void showScanValidationMessage(int message) {
        continueBtn.setEnabled(true);
        continueBtn.setText(R.string.Continue);
        instructionText.setText(message);
        instructionText.post(() -> instructionText.requestRectangleOnScreen(
                new Rect(0, 0, instructionText.getWidth(), instructionText.getHeight())));
    }

    public void saveCubeState(List<String> colors, String[] solutions) {
        String override = "true";
        if (!glview.getGlrenderer().getSolveFlag())
            override = "false";
        // saving the colors of the faces in the order: front,left,back,right,top,bottom faces in the db
        RequestBody formbody = new FormBody.Builder()
                .add("colorsVector", String.join(",", colors))
                .add("gameId", glview.getGlrenderer().getGameId())
                .add("username", PlayerApi.name(this))
                .add("override", override)
                .build();
        Request request = new Request.Builder().url(getString(R.string.SERVER_URL) + "/save_cube_state")
                .post(formbody)
                .build();
        okHttpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isDestroyed() || isFinishing()) return;
                        Toast.makeText(getApplicationContext(), "This game could not be saved to history.", Toast.LENGTH_SHORT).show();
                        if (solutions != null) startSolving(solutions, false);
                    }
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                response.close();
                if (solutions != null)
                    runOnUiThread(() -> { if (!isFinishing() && !isDestroyed()) startSolving(solutions, true); });

            }
        });
    }

    private void startSolving(String[] solutions, boolean recordHistory) {
        // update db with the chosen algorithm and its steps to solve
        if (solvingMethod.equals("Kociemba"))
            steps = solutions[2].isEmpty() ? new String[0] : solutions[2].split(" ");
        else if (solvingMethod.equals("Beginner"))
            steps = solutions[0].isEmpty() ? new String[0] : solutions[0].split(",");
        else
            steps = solutions[1].isEmpty() ? new String[0] : solutions[1].split(",");
        if (recordHistory) {
            RequestBody formbody = new FormBody.Builder()
                    .add("gameId", glview.getGlrenderer().getGameId())
                    .add("username", PlayerApi.name(this))
                    .add("method", solvingMethod)
                    .add("numOfSteps", String.valueOf(steps.length))
                    .build();
            Request request = new Request.Builder().url(getString(R.string.SERVER_URL) + "/update_solving_method")
                    .post(formbody)
                    .build();
            okHttpClient.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NotNull Call call, @NotNull IOException e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(getApplicationContext(), R.string.server_unreachable, Toast.LENGTH_SHORT).show();
                        }
                    });
                }

                @Override
                public void onResponse(@NotNull Call call, @NotNull Response response) throws IOException {
                    response.close();
                }
            });
        }
        stepIndex = 0;
        isPaused = true;
        playBtn.setVisibility(View.VISIBLE);
        playbackSpeed.setVisibility(View.VISIBLE);
        undoBtn.setVisibility(View.GONE);
        solveBtn.setVisibility(View.GONE);
        solutionSteps.show(steps);
        if (steps.length == 0) finishPlayback();
    }

    private final android.os.Handler playback = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable nextMove = new Runnable() {
        @Override public void run() {
            if (isPaused || isFinishing() || isDestroyed()) return;
            if (!glview.cubeReady()) {
                playback.postDelayed(this, 32);
            } else if (stepIndex == steps.length) {
                finishPlayback();
            } else {
                solutionSteps.highlight(stepIndex);
                glview.getGlrenderer().getCube().beginRotate(steps[stepIndex++].trim());
                playback.postDelayed(this, rotationSpeed);
            }
        }
    };

    private void finishPlayback() {
        isPaused = true;
        solutionSteps.finish();
        replayBtn.setVisibility(View.VISIBLE);
        backToHomeBtn.setVisibility(View.VISIBLE);
        playBtn.setVisibility(View.GONE);
        pauseBtn.setVisibility(View.GONE);
        undoBtn.setVisibility(View.GONE);
        playbackSpeed.setVisibility(View.GONE);
    }

    public String[] getReviewColors() {
        return reviewColors.clone();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        if (glview == null || continueBtn.getVisibility() != View.VISIBLE) return;
        if (glview.getGlrenderer().getCube() == null) {
            state.putStringArray(REVIEW_COLORS, getReviewColors());
        } else {
            List<String> colors = glview.getGlrenderer().getCube().getColors();
            state.putStringArray(REVIEW_COLORS, colors.toArray(new String[0]));
        }
    }

    @Override protected void onPause() {
        playback.removeCallbacks(nextMove);
        if (!isPaused) {
            isPaused = true;
            playBtn.setVisibility(View.VISIBLE);
            pauseBtn.setVisibility(View.GONE);
        }
        if (glview != null) glview.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (glview != null) glview.onResume();
    }
}

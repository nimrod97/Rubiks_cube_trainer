package com.rubiks.rubikscubetrainer;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

/** Keeps the current move visible and presents the whole solution in a scrollable list. */
public final class SolutionSteps {
    private final Activity activity;
    private final TextView currentMove;
    private final Button allSteps;
    private String[] moves = new String[0];
    private int activeMove;

    public SolutionSteps(Activity activity, Runnable onOpen) {
        this.activity = activity;
        currentMove = activity.findViewById(R.id.solve_notations);
        allSteps = activity.findViewById(R.id.all_solution_steps);
        allSteps.setOnClickListener(view -> {
            onOpen.run();
            showList();
        });
    }

    public void show(String[] solution) {
        moves = solution;
        allSteps.setVisibility(moves.length == 0 ? View.GONE : View.VISIBLE);
        if (moves.length > 0) highlight(0);
    }

    public void highlight(int index) {
        if (index < 0 || index >= moves.length) return;
        activeMove = index;
        currentMove.setText(activity.getString(R.string.current_solution_step,
                index + 1, moves.length, moves[index].trim()));
        currentMove.setVisibility(View.VISIBLE);
    }

    public void finish() {
        activeMove = 0;
        currentMove.setText(moves.length == 0 ? activity.getString(R.string.already_solved)
                : activity.getResources().getQuantityString(R.plurals.solution_finished,
                        moves.length, moves.length));
        currentMove.setVisibility(View.VISIBLE);
    }

    public void clear() {
        moves = new String[0];
        activeMove = 0;
        currentMove.setVisibility(View.GONE);
        allSteps.setVisibility(View.GONE);
    }

    private void showList() {
        if (moves.length == 0) return;
        String[] rows = new String[moves.length];
        for (int i = 0; i < moves.length; i++) {
            rows[i] = activity.getString(R.string.solution_step_row, i + 1, moves[i].trim());
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                builder.getContext(), R.layout.solution_step_row, rows);
        AlertDialog dialog = builder
                .setTitle(activity.getResources().getQuantityString(R.plurals.all_steps_title,
                        rows.length, rows.length))
                .setAdapter(adapter, null)
                .setPositiveButton(android.R.string.ok, null)
                .show();
        ListView list = dialog.getListView();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            list.setForceDarkAllowed(false);
        }
        list.setSelection(activeMove);
    }
}

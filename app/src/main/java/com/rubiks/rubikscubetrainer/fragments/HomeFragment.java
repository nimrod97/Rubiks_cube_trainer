package com.rubiks.rubikscubetrainer.fragments;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.PlayerApi;
import com.rubiks.rubikscubetrainer.activities.CubeGLActivity;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;
import com.rubiks.rubikscubetrainer.scanning.ScanningActivity;

// This fragment is responsible for direct users to the playingOptionsActivity activity
// (it's a part of a tool bar)

public class HomeFragment extends Fragment {
    private Button scan;
    private Button play;
    private View view;

    @Override
    @Nullable
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        view = inflater.inflate(R.layout.fragment_home, container, false);
        scan = view.findViewById(R.id.scan_button);
        play = view.findViewById(R.id.play_in_the_app_button);
        PlayingOptionsActivity host = (PlayingOptionsActivity) requireActivity();
        view.findViewById(R.id.home_learn).setOnClickListener(button -> host.openSection(R.id.learn_id));
        view.findViewById(R.id.home_history).setOnClickListener(button -> host.openSection(R.id.stats_id));
        Button nameButton = view.findViewById(R.id.edit_player_name);
        updateNameButton(nameButton);
        nameButton.setOnClickListener(button -> editName(nameButton));
        scan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(getContext(), ScanningActivity.class);
                if (ContextCompat.checkSelfPermission(getActivity(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                    startActivity(intent);
                else
                    requestPermissions(new String[]{Manifest.permission.CAMERA}, 50);
            }
        });
        play.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(getContext(), CubeGLActivity.class);
                startActivity(intent);
            }
        });
        return view;
    }

    private void editName(Button nameButton) {
        EditText name = new EditText(requireContext());
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setFilters(new InputFilter[] {new InputFilter.LengthFilter(32)});
        name.setHint(R.string.player_name_hint);
        name.setText(PlayerApi.displayName(requireContext()));
        name.setSelection(name.length());
        LinearLayout content = new LinearLayout(requireContext());
        int margin = (int) (24 * getResources().getDisplayMetrics().density);
        content.setPadding(margin, 0, margin, 0);
        content.addView(name, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.edit_player_name)
                .setMessage(R.string.player_name_local)
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save_player_name, (dialog, which) -> {
                    PlayerApi.setDisplayName(requireContext(), name.getText().toString());
                    updateNameButton(nameButton);
                }).show();
    }

    private void updateNameButton(Button button) {
        String name = PlayerApi.displayName(requireContext());
        button.setText(name.isEmpty() ? getString(R.string.edit_player_name)
                : getString(R.string.playing_as, name));
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            Intent intent = new Intent(getContext(), ScanningActivity.class);
            startActivity(intent);
        } else {
            Toast.makeText(getActivity(), "You must allow your camera permissions in order to scan your cube!\n " +
                    "change it in your phone settings", Toast.LENGTH_LONG).show();
        }

    }
}

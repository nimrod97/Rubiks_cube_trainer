package com.rubiks.rubikscubetrainer.fragments;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Rect;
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

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.GoogleProfileSignIn;
import com.rubiks.rubikscubetrainer.PlayerApi;
import com.rubiks.rubikscubetrainer.activities.CubeGLActivity;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;
import com.rubiks.rubikscubetrainer.scanning.ScanningActivity;

// This fragment is responsible for direct users to the playingOptionsActivity activity
// (it's a part of a tool bar)

public class HomeFragment extends Fragment {
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), this::onCameraPermissionResult);

    private GoogleProfileSignIn signIn;

    @Override
    @Nullable
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        PlayingOptionsActivity host = (PlayingOptionsActivity) requireActivity();
        view.findViewById(R.id.home_learn).setOnClickListener(button -> host.openSection(R.id.learn_id));
        view.findViewById(R.id.home_history).setOnClickListener(button -> host.openSection(R.id.stats_id));
        Button nameButton = view.findViewById(R.id.edit_player_name);
        updateNameButton(nameButton);
        nameButton.setOnClickListener(button -> editName(nameButton));
        Button account = view.findViewById(R.id.save_progress);
        View delete = view.findViewById(R.id.delete_google_account);
        updateAccountButtons(view, account);
        account.setOnClickListener(button -> changeAccount(view, account, nameButton));
        delete.setOnClickListener(button -> new AlertDialog.Builder(requireContext())
                .setTitle(R.string.google_delete_account)
                .setMessage(R.string.google_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.google_delete_account, (dialog, which) -> {
                    account.setEnabled(false);
                    delete.setEnabled(false);
                    signIn = new GoogleProfileSignIn(requireActivity(), message ->
                            finishAccountChange(view, account, nameButton, message));
                    signIn.startDeletion();
                }).show());
        view.findViewById(R.id.scan_button).setOnClickListener(button -> requestScan());
        view.findViewById(R.id.scan_permission_retry).setOnClickListener(button ->
                cameraPermission.launch(Manifest.permission.CAMERA));
        view.findViewById(R.id.play_in_the_app_button).setOnClickListener(button ->
                startActivity(new Intent(requireContext(), CubeGLActivity.class)));
        return view;
    }

    private void updateAccountButtons(View view, Button account) {
        boolean linked = PlayerApi.isGoogleLinked(requireContext());
        account.setText(linked ? R.string.google_sign_out : R.string.save_progress);
        account.setVisibility(linked || !getString(R.string.GOOGLE_WEB_CLIENT_ID).isEmpty()
                ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.delete_google_account).setVisibility(linked ? View.VISIBLE : View.GONE);
    }

    private void changeAccount(View view, Button account, Button nameButton) {
        account.setEnabled(false);
        view.findViewById(R.id.delete_google_account).setEnabled(false);
        if (PlayerApi.isGoogleLinked(requireContext())) {
            PlayerApi.signOut(requireContext(), success -> finishAccountChange(view, account, nameButton,
                    success ? R.string.google_signed_out : R.string.google_sign_out_failed));
        } else {
            signIn = new GoogleProfileSignIn(requireActivity(), message ->
                    finishAccountChange(view, account, nameButton, message));
            signIn.start();
        }
    }

    private void finishAccountChange(View view, Button account, Button nameButton, int message) {
        if (getView() != view) return;
        signIn = null;
        account.setEnabled(true);
        view.findViewById(R.id.delete_google_account).setEnabled(true);
        updateAccountButtons(view, account);
        updateNameButton(nameButton);
        if (message != 0) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }

    private void requestScan() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            onCameraPermissionResult(true);
        } else if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            onCameraPermissionResult(false);
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void onCameraPermissionResult(boolean granted) {
        View view = getView();
        if (view == null) return;
        View permissionHint = view.findViewById(R.id.scan_permission_hint);
        View retryPermission = view.findViewById(R.id.scan_permission_retry);
        boolean canRetry = !granted && shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
        permissionHint.setVisibility(granted ? View.GONE : View.VISIBLE);
        retryPermission.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        if (granted) {
            startActivity(new Intent(requireContext(), ScanningActivity.class));
        } else {
            View guidance = canRetry ? retryPermission : permissionHint;
            guidance.post(() -> guidance.requestRectangleOnScreen(
                    new Rect(0, 0, guidance.getWidth(), guidance.getHeight())));
        }
    }

    @Override
    public void onDestroyView() {
        if (signIn != null) {
            signIn.cancel();
            signIn = null;
        }
        super.onDestroyView();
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

}

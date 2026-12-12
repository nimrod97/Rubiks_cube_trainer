package com.rubiks.rubikscubetrainer.activities;

import com.rubiks.rubikscubetrainer.PlayerApi;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.rubiks.rubikscubetrainer.R;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {
    private TextView signInMessage;
    private Button signInButton;
    private Call registration;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        signInMessage = findViewById(R.id.signin_text);
        signInButton = findViewById(R.id.signin);
        signInButton.setOnClickListener(view -> register());
        findViewById(R.id.practice_offline).setOnClickListener(view -> openPractice());
        register();
    }

    private void openPractice() {
        startActivity(new Intent(this, PlayingOptionsActivity.class));
        finish();
    }

    private void showRetry(int message) {
        signInMessage.setText(message);
        signInButton.setVisibility(View.VISIBLE);
    }

    private void register() {
        String name = PlayerApi.name(this);
        signInButton.setVisibility(View.INVISIBLE);
        signInMessage.setText(R.string.connecting);
        FormBody form = new FormBody.Builder().add("username", name).build();
        Request request = new Request.Builder()
                .url(getString(R.string.SERVER_URL) + "/register_to_DB").post(form).build();
        if (registration != null) registration.cancel();
        registration = PlayerApi.client(this).newCall(request);
        registration.enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException error) {
                completeRegistration(call, false);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                try (Response reply = response) {
                    String body = reply.isSuccessful() && reply.body() != null ? reply.body().string() : "";
                    completeRegistration(call, body.equals("profile ready"));
                } catch (IOException e) {
                    completeRegistration(call, false);
                }
            }
        });
    }

    private void completeRegistration(Call call, boolean success) {
        runOnUiThread(() -> {
            if (registration != call || isDestroyed() || isFinishing()) return;
            if (success) {
                openPractice();
            } else {
                showRetry(R.string.registration_failed);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (registration != null) registration.cancel();
        super.onDestroy();
    }
}

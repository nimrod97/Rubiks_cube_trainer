package com.rubiks.rubikscubetrainer;

import android.app.Activity;
import android.os.CancellationSignal;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.function.Consumer;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.Request;
import okhttp3.Response;

public final class GoogleProfileSignIn {
    private final Activity activity;
    private final Consumer<Integer> completion;
    private final CancellationSignal cancellation = new CancellationSignal();
    private Call pending;
    private String deletionCredential;
    private boolean deletionSubmitted;

    public GoogleProfileSignIn(Activity activity, Consumer<Integer> completion) {
        this.activity = activity;
        this.completion = completion;
    }

    public void start() {
        requestChallenge("sign_in");
    }

    public void startDeletion() {
        deletionCredential = PlayerApi.accountCredential(activity);
        requestChallenge("delete");
    }

    private void requestChallenge(String purpose) {
        post("/account/google/challenge", new FormBody.Builder().add("purpose", purpose).build(), response -> {
            try {
                openAccountPicker(response.getString("nonce"));
            } catch (JSONException error) {
                complete(failureMessage());
            }
        });
    }

    public void cancel() {
        cancellation.cancel();
        if (pending != null && !deletionSubmitted) pending.cancel();
    }

    private void openAccountPicker(String nonce) {
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(
                activity.getString(R.string.GOOGLE_WEB_CLIENT_ID)).setNonce(nonce).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option).build();
        CredentialManager.create(activity).getCredentialAsync(activity, request, cancellation,
                ContextCompat.getMainExecutor(activity), new CredentialManagerCallback<
                        GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (!(credential instanceof CustomCredential)
                                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                                        .equals(((CustomCredential) credential).getType())) {
                            complete(failureMessage());
                            return;
                        }
                        String token;
                        try {
                            token = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
                        } catch (RuntimeException error) {
                            complete(failureMessage());
                            return;
                        }
                        FormBody form = new FormBody.Builder().add("id_token", token).build();
                        if (deletionCredential == null) {
                            post("/account/google", form, GoogleProfileSignIn.this::saveProfile);
                        } else {
                            deletionSubmitted = true;
                            post("/account/google/delete", form, ignored -> PlayerApi.finishAccountDeletion(
                                    activity, deletionCredential, success -> complete(success
                                            ? R.string.google_account_deleted : R.string.google_delete_failed)));
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException error) {
                        complete(error instanceof GetCredentialCancellationException
                                ? 0 : failureMessage());
                    }
                });
    }

    private void saveProfile(JSONObject reply) {
        try {
            String credential = reply.optString("credential");
            String username = reply.getString("username");
            if (username.isEmpty() || (!credential.isEmpty() && !credential.matches("[0-9a-f]{64}"))) {
                complete(R.string.google_sign_in_failed);
                return;
            }
            PlayerApi.saveGoogleProfile(activity, username, reply.optString("display_name"), credential);
            complete(R.string.google_sign_in_ready);
        } catch (JSONException error) {
            complete(R.string.google_sign_in_failed);
        }
    }

    private void post(String path, FormBody form, Consumer<JSONObject> success) {
        Request.Builder request = new Request.Builder().url(activity.getString(R.string.SERVER_URL) + path).post(form);
        if (deletionCredential != null) request.header("Authorization", "Bearer " + deletionCredential);
        pending = PlayerApi.client(activity).newCall(request.build());
        pending.enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException error) {
                activity.runOnUiThread(() -> complete(failureMessage()));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (Response reply = response) {
                    String body = reply.body() == null ? "" : reply.body().string();
                    if (reply.isSuccessful()) {
                        JSONObject json = reply.code() == 204 ? new JSONObject() : new JSONObject(body);
                        boolean deleted = deletionSubmitted && reply.code() == 204;
                        activity.runOnUiThread(() -> {
                            if (deleted || !cancellation.isCanceled()) success.accept(json);
                        });
                    } else {
                        int message = failureMessage();
                        if (reply.code() == 409 && "guest_history_exists".equals(
                                new JSONObject(body).optString("error"))) {
                            message = R.string.google_sign_in_existing_history;
                        }
                        int result = message;
                        activity.runOnUiThread(() -> complete(result));
                    }
                } catch (IOException | JSONException error) {
                    activity.runOnUiThread(() -> complete(failureMessage()));
                }
            }
        });
    }

    private int failureMessage() {
        return deletionCredential == null ? R.string.google_sign_in_failed : R.string.google_delete_failed;
    }

    private void complete(int message) {
        if (!cancellation.isCanceled()) completion.accept(message);
    }
}

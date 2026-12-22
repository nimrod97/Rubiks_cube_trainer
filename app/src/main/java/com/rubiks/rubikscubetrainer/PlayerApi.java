package com.rubiks.rubikscubetrainer;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.exceptions.ClearCredentialException;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class PlayerApi {
    private static final String PREFS = "player_profile";
    private static OkHttpClient client;

    private PlayerApi() {}

    private static synchronized SharedPreferences profile(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.contains("credential")) {
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            char[] hex = "0123456789abcdef".toCharArray();
            StringBuilder token = new StringBuilder(64);
            for (byte value : bytes) {
                token.append(hex[(value & 255) >>> 4]).append(hex[value & 15]);
            }
            prefs.edit().putString("credential", token.toString())
                    .putString("name", "Player-" + UUID.randomUUID().toString().substring(0, 8)).apply();
        }
        return prefs;
    }

    public static String name(Context context) {
        return profile(context).getString("name", "");
    }

    public static String displayName(Context context) {
        return profile(context).getString("local_display_name", "");
    }

    public static void setDisplayName(Context context, String name) {
        profile(context).edit().putString("local_display_name", name.trim()).apply();
    }

    public static boolean isGoogleLinked(Context context) {
        return profile(context).getBoolean("google_linked", false);
    }

    static synchronized void saveGoogleProfile(Context context, String username, String name, String credential) {
        SharedPreferences prefs = profile(context);
        SharedPreferences.Editor update = prefs.edit().putString("name", username)
                .putBoolean("google_linked", true);
        if (!credential.isEmpty()) update.putString("credential", credential);
        if (prefs.getString("local_display_name", "").isEmpty() && !name.isEmpty()) {
            update.putString("local_display_name", name);
        }
        update.apply();
    }

    public static void signOut(Context context, Consumer<Boolean> completion) {
        Context app = context.getApplicationContext();
        String credential = accountCredential(app);
        Request request = new Request.Builder().url(app.getString(R.string.SERVER_URL) + "/account/logout")
                .header("Authorization", "Bearer " + credential)
                .post(new FormBody.Builder().build()).build();
        client(app).newCall(request).enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException error) {
                ContextCompat.getMainExecutor(app).execute(() -> completion.accept(false));
            }

            @Override public void onResponse(Call call, Response response) {
                try (Response reply = response) {
                    if ((reply.code() != 204 && reply.code() != 401) || !clearProfile(app, credential)) {
                        ContextCompat.getMainExecutor(app).execute(() -> completion.accept(false));
                        return;
                    }
                }
                clearProviderState(app, completion);
            }
        });
    }

    static String accountCredential(Context context) {
        return profile(context).getString("credential", "");
    }

    static void finishAccountDeletion(Context context, String credential, Consumer<Boolean> completion) {
        Context app = context.getApplicationContext();
        if (!clearProfile(app, credential)) {
            completion.accept(false);
            return;
        }
        clearProviderState(app, completion);
    }

    private static void clearProviderState(Context app, Consumer<Boolean> completion) {
        CredentialManager.create(app).clearCredentialStateAsync(new ClearCredentialStateRequest(),
                null, ContextCompat.getMainExecutor(app), new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override public void onResult(Void result) {
                        completion.accept(true);
                    }

                    @Override public void onError(ClearCredentialException error) {
                        Log.w("PlayerApi", "Could not clear the credential provider session");
                        completion.accept(true);
                    }
                });
    }

    private static synchronized boolean clearProfile(Context context, String credential) {
        SharedPreferences prefs = profile(context);
        if (!credential.equals(prefs.getString("credential", ""))) return false;
        prefs.edit().clear().apply();
        return true;
    }

    public static Request registrationRequest(Context context) {
        return new Request.Builder()
                .url(context.getString(R.string.SERVER_URL) + "/register_to_DB")
                .post(new FormBody.Builder().add("username", name(context)).build())
                .build();
    }

    public static synchronized OkHttpClient client(Context context) {
        if (client == null) {
            Context app = context.getApplicationContext();
            client = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(75, TimeUnit.SECONDS)
                    .callTimeout(100, TimeUnit.SECONDS)
                    .followRedirects(false)
                    .addInterceptor(chain -> {
                        SharedPreferences prefs = profile(app);
                        String authorization = chain.request().header("Authorization");
                        if (authorization == null) authorization = "Bearer " + prefs.getString("credential", "");
                        boolean linked = prefs.getBoolean("google_linked", false);
                        Request request = chain.request().newBuilder()
                                .header("Authorization", authorization).build();
                        Response response = chain.proceed(request);
                        if (response.code() == 401 && !linked
                                && !request.url().encodedPath().endsWith("/register_to_DB")
                                && !request.url().encodedPath().endsWith("/account/google")
                                && !request.url().encodedPath().endsWith("/account/logout")) {
                            // A player may start offline, or the server may no longer have this profile.
                            response.close();
                            Request registration = registrationRequest(app).newBuilder()
                                    .header("Authorization", authorization).build();
                            try (Response reply = chain.proceed(registration)) {
                                if (!reply.isSuccessful() || reply.body() == null
                                        || !"profile ready".equals(reply.body().string().trim())) {
                                    throw new IOException("Could not connect the player profile");
                                }
                            }
                            response = chain.proceed(request);
                        }
                        if (!response.isSuccessful() && !request.url().encodedPath().contains("/account/")) {
                            response.close();
                            throw new IOException("Server returned " + response.code());
                        }
                        return response;
                    }).build();
        }
        return client;
    }
}

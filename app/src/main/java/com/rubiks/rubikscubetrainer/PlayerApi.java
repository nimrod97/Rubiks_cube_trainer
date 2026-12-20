package com.rubiks.rubikscubetrainer;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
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

    public static Request registrationRequest(Context context) {
        return new Request.Builder()
                .url(context.getString(R.string.SERVER_URL) + "/register_to_DB")
                .post(new FormBody.Builder().add("username", name(context)).build())
                .build();
    }

    public static synchronized OkHttpClient client(Context context) {
        if (client == null) {
            Context app = context.getApplicationContext();
            String authorization = "Bearer " + profile(app).getString("credential", "");
            Request registration = registrationRequest(app).newBuilder()
                    .header("Authorization", authorization).build();
            client = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(75, TimeUnit.SECONDS)
                    .callTimeout(100, TimeUnit.SECONDS)
                    .followRedirects(false)
                    .addInterceptor(chain -> {
                        Request request = chain.request().newBuilder()
                                .header("Authorization", authorization).build();
                        Response response = chain.proceed(request);
                        if (response.code() == 401 && !request.url().equals(registration.url())) {
                            // A player may start offline, or the server may no longer have this profile.
                            response.close();
                            try (Response reply = chain.proceed(registration)) {
                                if (!reply.isSuccessful() || reply.body() == null
                                        || !"profile ready".equals(reply.body().string().trim())) {
                                    throw new IOException("Could not connect the player profile");
                                }
                            }
                            response = chain.proceed(request);
                        }
                        if (!response.isSuccessful()) {
                            response.close();
                            throw new IOException("Server returned " + response.code());
                        }
                        return response;
                    }).build();
        }
        return client;
    }
}

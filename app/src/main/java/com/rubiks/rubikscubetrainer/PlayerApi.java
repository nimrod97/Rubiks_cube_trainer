package com.rubiks.rubikscubetrainer;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.UUID;
import okhttp3.OkHttpClient;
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

    public static synchronized OkHttpClient client(Context context) {
        if (client == null) {
            String token = profile(context).getString("credential", "");
            client = new OkHttpClient.Builder().followRedirects(false).addInterceptor(chain -> {
                Response response = chain.proceed(chain.request().newBuilder()
                        .header("Authorization", "Bearer " + token).build());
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

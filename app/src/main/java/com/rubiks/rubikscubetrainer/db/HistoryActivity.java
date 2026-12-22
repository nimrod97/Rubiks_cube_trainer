package com.rubiks.rubikscubetrainer.db;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.rubiks.rubikscubetrainer.PlayerApi;
import com.rubiks.rubikscubetrainer.R;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;

abstract class HistoryActivity extends AppCompatActivity {
    private static final Pattern GAME_FIELD = Pattern.compile(
            "['\"]([a-z ]+)['\"]:\\s*(?:'([^']*)'|\"([^\"]*)\"|(\\d+))");

    private TextView status;
    private Button retry;
    private LinearLayout list;
    private Call loading;

    abstract int title();
    abstract HttpUrl url();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_game_history);
        ((TextView) findViewById(R.id.history_title)).setText(title());
        status = findViewById(R.id.history_status);
        retry = findViewById(R.id.history_retry);
        list = findViewById(R.id.history_list);
        retry.setOnClickListener(view -> load());
        load();
    }

    private void load() {
        status.setVisibility(View.VISIBLE);
        status.setText(R.string.history_loading);
        retry.setVisibility(View.GONE);
        list.removeAllViews();
        if (loading != null) loading.cancel();
        HttpUrl endpoint = url();
        loading = PlayerApi.client(this).newCall(new Request.Builder().url(endpoint).build());
        loading.enqueue(new Callback() {
            @Override public void onFailure(@NonNull Call call, @NonNull IOException error) {
                showResult(call, null);
            }

            @Override public void onResponse(@NonNull Call call, @NonNull Response response) {
                try (Response reply = response) {
                    if (!reply.isSuccessful() || reply.body() == null) {
                        showResult(call, null);
                        return;
                    }
                    String body = reply.body().string().trim();
                    List<Entry> entries = parse(endpoint, body);
                    showResult(call, entries.isEmpty() && !body.isEmpty() ? null : entries);
                } catch (IOException error) {
                    onFailure(call, error);
                }
            }
        });
    }

    private void showResult(Call call, List<Entry> entries) {
        runOnUiThread(() -> {
            if (loading != call || isDestroyed() || isFinishing()) return;
            if (entries == null) {
                status.setText(R.string.history_unavailable);
                retry.setVisibility(View.VISIBLE);
                return;
            }
            if (entries.isEmpty()) {
                status.setText(R.string.history_empty);
                return;
            }

            status.setVisibility(View.GONE);
            for (Entry entry : entries) {
                View card = getLayoutInflater().inflate(R.layout.item_game_history, list, false);
                ((TextView) card.findViewById(R.id.game_summary)).setText(entry.summary);
                if (entry.colors != null) {
                    View button = card.findViewById(R.id.view_saved_cube);
                    button.setVisibility(View.VISIBLE);
                    button.setOnClickListener(view -> startActivity(
                            new Intent(this, CubeFromDB.class).putExtra(CubeFromDB.EXTRA_COLORS, entry.colors)));
                }
                list.addView(card);
            }
        });
    }

    private List<Entry> parse(HttpUrl endpoint, String body) {
        List<Entry> entries = new ArrayList<>();
        for (String line : body.split("\\R")) {
            if (line.trim().isEmpty()) continue;
            Entry entry;
            if (endpoint.encodedPath().endsWith("/mostPlay")) {
                int separator = line.lastIndexOf(',');
                if (separator < 0) continue;
                try {
                    int count = Integer.parseInt(line.substring(separator + 1).trim());
                    String name = line.substring(0, separator).trim();
                    if (name.equals(PlayerApi.name(this))) {
                        String localName = PlayerApi.displayName(this);
                        name = localName.isEmpty() ? getString(R.string.history_you)
                                : getString(R.string.named_player_you, localName);
                    }
                    String games = getResources().getQuantityString(R.plurals.history_game_count, count, count);
                    entry = new Entry(name + "\n" + games, null);
                } catch (NumberFormatException ignored) {
                    continue;
                }
            } else if (endpoint.encodedPath().endsWith("/toughest_cubes")) {
                String[] fields = line.split(";", 5);
                if (fields.length != 5) continue;
                entry = new Entry(String.join("\n", fields[1], fields[2], fields[3], fields[4]), colors(fields[0]));
            } else {
                entry = parseGame(line);
            }
            if (entry != null) entries.add(entry);
        }
        return entries;
    }

    private Entry parseGame(String line) {
        Map<String, String> fields = new HashMap<>();
        Matcher matcher = GAME_FIELD.matcher(line);
        while (matcher.find()) {
            String value = matcher.group(2) != null ? matcher.group(2)
                    : matcher.group(3) != null ? matcher.group(3) : matcher.group(4);
            fields.put(matcher.group(1), value);
        }
        if (fields.isEmpty()) return null;

        List<String> summary = new ArrayList<>();
        int start = line.indexOf(", {");
        if (line.startsWith("user: ") && start > 6) summary.add(line.substring(6, start));
        String time = fields.get("game time");
        if (time != null && !time.isEmpty()) summary.add(time);
        String algorithm = fields.get("algorithm");
        if (algorithm != null && !algorithm.equals("-")) summary.add(algorithm);
        String steps = fields.get("number of steps to solve");
        if (steps != null && !steps.equals("-")) summary.add(getString(R.string.history_moves, steps));
        summary.add(getString("yes".equals(fields.get("is scanned"))
                ? R.string.history_physical : R.string.history_virtual));
        return new Entry(String.join("\n", summary), colors(fields.get("colors")));
    }

    private String[] colors(String value) {
        if (value == null) return null;
        String[] stickers = value.split(",", -1);
        for (int index = 0; index < stickers.length; index++) {
            stickers[index] = stickers[index].trim();
        }
        return SavedCube.canDisplay(stickers) ? stickers : null;
    }

    @Override protected void onDestroy() {
        if (loading != null) loading.cancel();
        super.onDestroy();
    }

    private static final class Entry {
        final String summary;
        final String[] colors;

        Entry(String summary, String[] colors) {
            this.summary = summary;
            this.colors = colors;
        }
    }
}

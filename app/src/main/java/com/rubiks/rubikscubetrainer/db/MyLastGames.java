package com.rubiks.rubikscubetrainer.db;

import com.rubiks.rubikscubetrainer.PlayerApi;
import com.rubiks.rubikscubetrainer.R;

import okhttp3.HttpUrl;

public class MyLastGames extends HistoryActivity {
    @Override int title() {
        return R.string.stats_history;
    }

    @Override HttpUrl url() {
        HttpUrl url = HttpUrl.get(getString(R.string.SERVER_URL) + "/myLastGames");
        return url.newBuilder().addQueryParameter("username", PlayerApi.name(this)).build();
    }
}

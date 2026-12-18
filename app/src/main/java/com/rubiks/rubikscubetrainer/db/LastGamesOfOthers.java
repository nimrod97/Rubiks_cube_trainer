package com.rubiks.rubikscubetrainer.db;

import com.rubiks.rubikscubetrainer.PlayerApi;
import com.rubiks.rubikscubetrainer.R;

import okhttp3.HttpUrl;

public class LastGamesOfOthers extends HistoryActivity {
    @Override int title() {
        return R.string.stats_community;
    }

    @Override HttpUrl url() {
        HttpUrl url = HttpUrl.get(getString(R.string.SERVER_URL) + "/lastGamesOfOthers");
        return url.newBuilder().addQueryParameter("username", PlayerApi.name(this)).build();
    }
}

package com.rubiks.rubikscubetrainer.db;

import com.rubiks.rubikscubetrainer.R;

import okhttp3.HttpUrl;

public class MostPlay extends HistoryActivity {
    @Override int title() {
        return R.string.stats_most_played;
    }

    @Override HttpUrl url() {
        HttpUrl url = HttpUrl.get(getString(R.string.SERVER_URL) + "/mostPlay");
        return url;
    }
}

package com.rubiks.rubikscubetrainer.db;

import com.rubiks.rubikscubetrainer.R;

import okhttp3.HttpUrl;

public class ToughestCubes extends HistoryActivity {
    @Override int title() {
        return R.string.stats_toughest;
    }

    @Override HttpUrl url() {
        HttpUrl url = HttpUrl.get(getString(R.string.SERVER_URL) + "/toughest_cubes");
        return url.newBuilder().addQueryParameter("method", getIntent().getStringExtra("method")).build();
    }
}

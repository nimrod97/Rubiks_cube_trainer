package com.rubiks.rubikscubetrainer.db;

import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import com.rubiks.rubikscubetrainer.GLView;
import com.rubiks.rubikscubetrainer.R;

// This activity is responsible for displaying the cube in the order that it is written in the db.
// the cube representation is saved as string of colors in the db.
//The suitable layout for it is the 'activity_cube_from_db'

public class CubeFromDB extends FragmentActivity {
    public static final String EXTRA_COLORS = "colors";

    private GLView glview;
    private String[] savedColors;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        savedColors = getIntent().getStringArrayExtra(EXTRA_COLORS);
        setContentView(R.layout.activity_cube_from_db);
        findViewById(R.id.saved_cube_back).setOnClickListener(view -> finish());
        FrameLayout preview = findViewById(R.id.saved_cube_preview);
        if (!SavedCube.canDisplay(savedColors)) {
            preview.setVisibility(View.GONE);
            TextView hint = findViewById(R.id.saved_cube_hint);
            hint.setText(R.string.saved_cube_unavailable);
            return;
        }

        glview = new GLView(this);
        glview.setId(R.id.glview);
        preview.addView(glview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    public String[] getSavedColors() {
        return savedColors.clone();
    }

    @Override protected void onResume() {
        super.onResume();
        if (glview != null) glview.onResume();
    }

    @Override protected void onPause() {
        if (glview != null) glview.onPause();
        super.onPause();
    }
}

package com.rubiks.rubikscubetrainer.db;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.rubiks.rubikscubetrainer.R;

public class SolvingMethodsList extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_solving_methods_list);
        findViewById(R.id.beginner).setOnClickListener(view -> showCubes("Beginner"));
        findViewById(R.id.cfop).setOnClickListener(view -> showCubes("CFOP"));
        findViewById(R.id.kociemba).setOnClickListener(view -> showCubes("Kociemba"));
    }

    private void showCubes(String method) {
        startActivity(new Intent(this, ToughestCubes.class).putExtra("method", method));
    }
}

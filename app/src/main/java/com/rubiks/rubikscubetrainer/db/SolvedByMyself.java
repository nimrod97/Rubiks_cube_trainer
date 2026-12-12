package com.rubiks.rubikscubetrainer.db;

import com.rubiks.rubikscubetrainer.PlayerApi;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.activities.PlayingOptionsActivity;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

// This activity is responsible for showing the current user the last 5 cubes the were solved
// by himself without getting any help from the app (did not use any solving method).
// Each bullet shows the game time, the cube itself and if the cube was scanned or not.
//The suitable layout for it is the 'activity_solved_by_myself'

public class SolvedByMyself extends AppCompatActivity {
    private TextView first;
    private TextView second;
    private TextView third;
    private TextView fourth;
    private TextView fifth;
    private Button first_btn;
    private Button second_btn;
    private Button third_btn;
    private Button fourth_btn;
    private Button fifth_btn;
    public static String[] colorsFirst;
    public static String[] colorsSecond;
    public static String[] colorsThird;
    public static String[] colorsFourth;
    public static String[] colorsFifth;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_solved_by_myself);
        first = findViewById(R.id.first);
        second = findViewById(R.id.second);
        third = findViewById(R.id.third);
        fourth = findViewById(R.id.fourth);
        fifth = findViewById(R.id.fifth);
        first_btn = findViewById(R.id.button_first);
        second_btn = findViewById(R.id.button_second);
        third_btn = findViewById(R.id.button_third);
        fourth_btn = findViewById(R.id.button_fourth);
        fifth_btn = findViewById(R.id.button_fifth);
        String username = PlayerApi.name(this);
        OkHttpClient okHttpClient = PlayerApi.client(this);
        Request request = new Request.Builder().url(getString(R.string.SERVER_URL) + "/solved_by_myself?username=" + android.net.Uri.encode(username)).build();
        okHttpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NotNull Call call, @NotNull IOException e) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(SolvedByMyself.this, "server down", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onResponse(@NotNull Call call, @NotNull Response response) throws IOException {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            String res = response.body().string();
                            response.close();
                            if (!res.equals("")) {
                                String[] ordered = res.split("\n");
                                for (int i = 0; i < ordered.length; i++) {
                                    if (i == 0) {
                                        first_btn.setVisibility(View.VISIBLE);
                                        colorsFirst = ordered[i].split("colors")[1].split(",");
                                        ordered[i] = ordered[i].replace("'", "");
                                        ordered[i] = ordered[i].replace("{", "");
                                        ordered[i] = ordered[i].replace("}", "");
                                        String[] temp = ordered[i].split(",");
                                        first.setText(temp[0] + '\n' + temp[1] + '\n');
                                    } else if (i == 1) {
                                        second_btn.setVisibility(View.VISIBLE);
                                        colorsSecond = ordered[i].split("colors")[1].split(",");
                                        ordered[i] = ordered[i].replace("'", "");
                                        ordered[i] = ordered[i].replace("{", "");
                                        ordered[i] = ordered[i].replace("}", "");
                                        String[] temp = ordered[i].split(",");
                                        second.setText(temp[0] + '\n' + temp[1] + '\n');
                                    } else if (i == 2) {
                                        third_btn.setVisibility(View.VISIBLE);
                                        colorsThird = ordered[i].split("colors")[1].split(",");
                                        ordered[i] = ordered[i].replace("'", "");
                                        ordered[i] = ordered[i].replace("{", "");
                                        ordered[i] = ordered[i].replace("}", "");
                                        String[] temp = ordered[i].split(",");
                                        third.setText(temp[0] + '\n' + temp[1] + '\n');
                                    } else if (i == 3) {
                                        fourth_btn.setVisibility(View.VISIBLE);
                                        colorsFourth = ordered[i].split("colors")[1].split(",");
                                        ordered[i] = ordered[i].replace("'", "");
                                        ordered[i] = ordered[i].replace("{", "");
                                        ordered[i] = ordered[i].replace("}", "");
                                        String[] temp = ordered[i].split(",");
                                        fourth.setText(temp[0] + '\n' + temp[1] + '\n');
                                    } else {
                                        fifth_btn.setVisibility(View.VISIBLE);
                                        colorsFifth = ordered[i].split("colors")[1].split(",");
                                        ordered[i] = ordered[i].replace("'", "");
                                        ordered[i] = ordered[i].replace("{", "");
                                        ordered[i] = ordered[i].replace("}", "");
                                        String[] temp = ordered[i].split(",");
                                        fifth.setText(temp[0] + '\n' + temp[1] + '\n');
                                    }
                                }

                            } else
                                Toast.makeText(SolvedByMyself.this, "empty list", Toast.LENGTH_SHORT).show();

                        } catch (IOException e) {
                            e.printStackTrace();
                        }

                    }
                });


            }
        });
        first_btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SolvedByMyself.this, CubeFromDB.class);
                intent.putExtra("colors", colorsFirst);
                startActivity(intent);
            }
        });
        second_btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SolvedByMyself.this, CubeFromDB.class);
                intent.putExtra("colors", colorsSecond);
                startActivity(intent);
            }
        });
        third_btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SolvedByMyself.this, CubeFromDB.class);
                intent.putExtra("colors", colorsThird);
                startActivity(intent);

            }
        });
        fourth_btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SolvedByMyself.this, CubeFromDB.class);
                intent.putExtra("colors", colorsFourth);
                startActivity(intent);
            }
        });
        fifth_btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SolvedByMyself.this, CubeFromDB.class);
                intent.putExtra("colors", colorsFifth);
                startActivity(intent);
            }
        });

    }

}
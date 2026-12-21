package com.rubiks.rubikscubetrainer.activities;


import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.navigation.NavigationView;
import com.rubiks.rubikscubetrainer.R;
import com.rubiks.rubikscubetrainer.fragments.HomeFragment;
import com.rubiks.rubikscubetrainer.fragments.LearnFragment;
import com.rubiks.rubikscubetrainer.fragments.StatsFragment;

// This activity is the main menu of the app when the user can decide which type
// of game he wants to play - playing by scanning his own cube or play in the app
// with virtual cube.
//The suitable layout for it is the 'activity_playing_options'

public class PlayingOptionsActivity extends AppCompatActivity
        implements NavigationView.OnNavigationItemSelectedListener {
    private static final String SECTION = "section";

    private androidx.appcompat.widget.Toolbar mToolBar;
    private DrawerLayout mDrawerLayout;
    private NavigationView navigationView;
    private int currentSection = R.id.home_id;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playing_options);

        setUpToolBarMenu();
        setUpNavigationDrawerMenu();
        if (savedInstanceState != null) {
            currentSection = savedInstanceState.getInt(SECTION, R.id.home_id);
        }
        updateSelectedSection();

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction().replace(R.id.fragment_container,
                    new HomeFragment()).commit();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putInt(SECTION, currentSection);
        super.onSaveInstanceState(state);
    }

    private void setUpToolBarMenu() {
        mToolBar = findViewById(R.id.toolbar);
    }

    private void setUpNavigationDrawerMenu() {
        navigationView = findViewById(R.id.navView);
        mDrawerLayout = (DrawerLayout) findViewById(R.id.drawerLayout);
        navigationView.setNavigationItemSelectedListener(this);

        ActionBarDrawerToggle menuToggle = new ActionBarDrawerToggle(this, mDrawerLayout, mToolBar, R.string.open, R.string.close);
        mDrawerLayout.addDrawerListener(menuToggle);
        menuToggle.syncState();
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        openSection(item.getItemId());
        return true;
    }

    public void openSection(int section) {
        closeDrawer();
        if (section == currentSection) return;
        Fragment fragment;
        switch (section) {
            case R.id.home_id:
                fragment = new HomeFragment();
                break;
            case R.id.learn_id:
                fragment = new LearnFragment();
                break;
            case R.id.stats_id:
                fragment = new StatsFragment();
                break;
            case R.id.privacy_policy_id:
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.privacy_policy_url))));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(this, R.string.privacy_policy_open_failed, Toast.LENGTH_LONG).show();
                }
                return;
            case R.id.logout_id:
                finishAffinity();
                return;
            default:
                return;
        }
        currentSection = section;
        updateSelectedSection();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment).commit();
    }

    private void updateSelectedSection() {
        navigationView.setCheckedItem(currentSection);
        mToolBar.setTitle(navigationView.getMenu().findItem(currentSection).getTitle());
    }

    private void closeDrawer() {
        mDrawerLayout.closeDrawer(GravityCompat.START);
    }

    @Override
    public void onBackPressed() {
        if (mDrawerLayout.isDrawerOpen(GravityCompat.START))
            closeDrawer();
        else if (currentSection != R.id.home_id)
            openSection(R.id.home_id);
        else {
            super.onBackPressed();
        }
    }

}

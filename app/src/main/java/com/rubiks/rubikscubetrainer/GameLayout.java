package com.rubiks.rubikscubetrainer;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Fits the cube or camera preview around the controls, within the current window. */
public class GameLayout extends LinearLayout {
    public GameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        ViewCompat.setOnApplyWindowInsetsListener(this, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.max(0, MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight());
        int height = Math.max(0, MeasureSpec.getSize(heightSpec) - getPaddingTop() - getPaddingBottom());
        boolean wide = width > height;
        setOrientation(wide ? HORIZONTAL : VERTICAL);
        LayoutParams preview = (LayoutParams) getChildAt(0).getLayoutParams();
        LayoutParams panel = (LayoutParams) getChildAt(1).getLayoutParams();
        if (wide) {
            preview.width = panel.width = 0;
            preview.height = panel.height = LayoutParams.MATCH_PARENT;
            preview.weight = 3f;
            panel.weight = 2f;
        } else {
            preview.width = panel.width = LayoutParams.MATCH_PARENT;
            preview.height = 0;
            preview.weight = 1f;
            panel.height = measurePortraitPanel(width, height);
            panel.weight = 0f;
        }
        super.onMeasure(widthSpec, heightSpec);
    }

    private int measurePortraitPanel(int width, int height) {
        View footer = findViewById(R.id.game_footer);
        ScrollView scroll = findViewById(R.id.game_control_scroll);
        int availableWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
        int flexibleHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        footer.measure(availableWidth, flexibleHeight);
        View controls = scroll.getChildAt(0);
        controls.measure(availableWidth, flexibleHeight);

        int footerHeight = footer.getMeasuredHeight();
        int touchTarget = Math.round(48 * getResources().getDisplayMetrics().density);
        int reservedForControls = Math.min(height, Math.max(height / 2, footerHeight + touchTarget));
        return Math.min(reservedForControls, footerHeight + controls.getMeasuredHeight());
    }
}

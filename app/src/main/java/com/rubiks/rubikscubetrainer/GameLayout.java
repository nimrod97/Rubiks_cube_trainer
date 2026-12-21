package com.rubiks.rubikscubetrainer;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Fits the cube or camera preview around the controls, within the current window. */
public class GameLayout extends LinearLayout {
    private LinearLayout panel;
    private LinearLayout scrollingControls;
    private View footer;

    public GameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        ViewCompat.setOnApplyWindowInsetsListener(this, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        panel = (LinearLayout) getChildAt(1);
        footer = findViewById(R.id.game_footer);
        ScrollView scroll = findViewById(R.id.game_control_scroll);
        View controls = scroll.getChildAt(0);
        scroll.removeView(controls);
        scrollingControls = new LinearLayout(getContext());
        scrollingControls.setOrientation(VERTICAL);
        scrollingControls.addView(controls, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        scroll.addView(scrollingControls, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = Math.max(0, MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight());
        int height = Math.max(0, MeasureSpec.getSize(heightSpec) - getPaddingTop() - getPaddingBottom());
        int panelMinimum = getResources().getDimensionPixelSize(R.dimen.game_panel_min_width);
        int previewMinimum = getResources().getDimensionPixelSize(R.dimen.game_preview_min_width);
        int touchTarget = Math.round(48 * getResources().getDisplayMetrics().density);
        boolean wide = width > height && width >= panelMinimum + previewMinimum;
        int panelWidth = wide ? Math.max(width * 2 / 5, panelMinimum) : width;
        int panelLimit = wide ? height : height - Math.min(previewMinimum, height / 2);
        int availableWidth = MeasureSpec.makeMeasureSpec(panelWidth, MeasureSpec.EXACTLY);
        int flexibleHeight = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        footer.measure(availableWidth, flexibleHeight);
        int footerHeight = footer.getMeasuredHeight();
        boolean scrollFooter = footerHeight + touchTarget > panelLimit;
        ViewGroup footerParent = scrollFooter ? scrollingControls : panel;
        if (footer.getParent() != footerParent) {
            ((ViewGroup) footer.getParent()).removeView(footer);
            footerParent.addView(footer);
        }

        setOrientation(wide ? HORIZONTAL : VERTICAL);
        LayoutParams preview = (LayoutParams) getChildAt(0).getLayoutParams();
        LayoutParams panelSize = (LayoutParams) panel.getLayoutParams();
        panelSize.weight = 0f;
        if (wide) {
            preview.width = 0;
            panelSize.width = panelWidth;
            preview.height = panelSize.height = LayoutParams.MATCH_PARENT;
            preview.weight = 1f;
        } else {
            preview.width = panelSize.width = LayoutParams.MATCH_PARENT;
            preview.height = 0;
            preview.weight = 1f;
            scrollingControls.measure(availableWidth, flexibleHeight);
            int contentHeight = scrollingControls.getMeasuredHeight() + (scrollFooter ? 0 : footerHeight);
            int reservedForControls = Math.min(panelLimit, Math.max(height / 2, footerHeight + touchTarget));
            panelSize.height = Math.min(reservedForControls, contentHeight);
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}

package com.rubiks.rubikscubetrainer;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

/** Give the preview and its scrollable controls separate parts of the window. */
public class GameLayout extends LinearLayout {
    public GameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        boolean wide = MeasureSpec.getSize(widthSpec) > MeasureSpec.getSize(heightSpec);
        setOrientation(wide ? HORIZONTAL : VERTICAL);
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams params = (LayoutParams) child.getLayoutParams();
            params.width = wide ? 0 : LayoutParams.MATCH_PARENT;
            params.height = wide ? LayoutParams.MATCH_PARENT : 0;
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}

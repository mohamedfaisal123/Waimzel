package com.aftermove.game;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.ScrollView;

/** ScrollView that never takes more than 55% of the screen height, so panel buttons stay on screen with large fonts. */
public class MaxHeightScrollView extends ScrollView {
    public MaxHeightScrollView(Context c) { super(c); }
    public MaxHeightScrollView(Context c, AttributeSet a) { super(c, a); }

    @Override protected void onMeasure(int w, int h) {
        int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.55f);
        super.onMeasure(w, android.view.View.MeasureSpec.makeMeasureSpec(max, android.view.View.MeasureSpec.AT_MOST));
    }
}

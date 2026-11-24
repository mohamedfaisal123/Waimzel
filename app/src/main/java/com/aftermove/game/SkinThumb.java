package com.aftermove.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** One colour skin swatch: four runner colours on the skin's board tones. Lock mark when not owned. */
public class SkinThumb extends View {
    public final int index;
    public boolean locked, selected;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public SkinThumb(Context c, int index) { super(c); this.index = index; setClickable(true); }
    @Override protected void onMeasure(int w, int h) {
        int d = (int) getResources().getDisplayMetrics().density;
        setMeasuredDimension(56 * d, 56 * d);
    }
    @Override protected void onDraw(Canvas c) {
        int[] s = Look.SKINS[index];
        float w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.FILL); p.setColor(s[4]);
        c.drawRoundRect(2, 2, w - 2, h - 2, w * .18f, w * .18f, p);
        for (int i = 0; i < 4; i++) { p.setColor(s[i]); Look.marker(c, i, w * (i % 2 == 0 ? .32f : .68f), h * (i < 2 ? .32f : .68f), w * .14f, p); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(selected ? 5 : 2); p.setColor(selected ? Look.GOLD : 0xFF4A5876);
        c.drawRoundRect(2, 2, w - 2, h - 2, w * .18f, w * .18f, p);
        if (locked) { p.setStyle(Paint.Style.FILL); p.setColor(0xAA000000); c.drawRoundRect(2, 2, w - 2, h - 2, w * .18f, w * .18f, p);
            android.graphics.drawable.Drawable d = getResources().getDrawable(R.drawable.ic_lock, null); d.setBounds((int) (w * .3f), (int) (h * .3f), (int) (w * .7f), (int) (h * .7f)); d.draw(c); }
    }
}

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
        if (locked) {   // premium look: bright content, gold rim, glass sheen, small lock badge
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
            p.setShader(new android.graphics.LinearGradient(0, 0, w, h, new int[]{0xFFFFF1B0, 0xFFE0A526, 0xFFFFF1B0, 0xFFB97A10}, null, android.graphics.Shader.TileMode.CLAMP));
            c.drawRoundRect(3, 3, w - 3, h - 3, w * .18f, w * .18f, p);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new android.graphics.LinearGradient(0, 0, w, h, new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, new float[]{.25f, .45f, .65f}, android.graphics.Shader.TileMode.CLAMP));
            c.drawRoundRect(3, 3, w - 3, h - 3, w * .18f, w * .18f, p);
            p.setShader(null);
            p.setColor(0xFFE0A526); c.drawCircle(w * .8f, h * .8f, w * .15f, p);
            android.graphics.drawable.Drawable d = getResources().getDrawable(R.drawable.ic_lock, null); d.setBounds((int) (w * .7f), (int) (h * .7f), (int) (w * .9f), (int) (h * .9f)); d.draw(c);
        }
    }
}

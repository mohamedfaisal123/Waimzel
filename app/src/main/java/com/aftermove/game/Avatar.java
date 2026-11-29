package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.ImageView;

/** Round player picture: the face and upper body of one of the outfits (0..21). Same art as the hero, no new pictures. */
final class Avatar {
    private Avatar() {}
    static Bitmap portrait(Context c, int outfit) {
        int id = Math.max(0, Math.min(Outfits.COUNT, outfit));
        Bitmap b = InkAvatars.homeFront(c, id);
        if (b == null && id != 0) b = InkAvatars.homeFront(c, 0);
        if (b == null) return null;
        int w = b.getWidth(), top = Math.round(b.getHeight() * 0.03f), side = Math.min(w, Math.round(b.getHeight() * 0.40f));
        side = Math.min(side, b.getHeight() - top);
        return Bitmap.createBitmap(b, Math.max(0, (w - side) / 2), top, side, side);
    }
    static View view(Context c, int outfit, int sizeDp) {
        ImageView v = new ImageView(c); v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap p = portrait(c, outfit); if (p != null) v.setImageBitmap(p);
        final int px = Ui.dp(c, sizeDp);
        v.setBackground(Wz.panel(c, 0xFF2A1466, 0xFFFFE27A, sizeDp / 2));
        v.setClipToOutline(true);
        v.setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View vw, android.graphics.Outline o) { o.setOval(0, 0, vw.getWidth(), vw.getHeight()); } });
        v.setContentDescription("avatar");
        return v;
    }
}

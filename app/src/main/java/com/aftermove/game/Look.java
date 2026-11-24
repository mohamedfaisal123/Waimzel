package com.aftermove.game;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Shared colours and wordless shapes: every runner has its own colour AND its own shape. */
final class Look {
    private Look() {}
    /** Visual skins: runner colours plus the two board tile tones. Index 0 is the free default. */
    static final int[][] SKINS = {
        {0xFF3CE1FF, 0xFFFF465C, 0xFF5CFF8A, 0xFFE080FF, 0xFF111A2E, 0xFF0D1526},   // neon
        {0xFFFFA23C, 0xFFFF4F8B, 0xFFFFE14D, 0xFFB86BFF, 0xFF2A1A22, 0xFF22141C},   // sunset
        {0xFF7CFF6B, 0xFFFF8A4C, 0xFF4CE0B8, 0xFFE8F26A, 0xFF12251A, 0xFF0D1D14},   // forest
        {0xFFFF7AC8, 0xFF7AE0FF, 0xFFFFD77A, 0xFFA9FF7A, 0xFF241A33, 0xFF1C1428},   // candy
        {0xFFF2F2F2, 0xFFB0B8C4, 0xFF8892A0, 0xFFD6DAE0, 0xFF1C1F26, 0xFF15181E},   // mono
        {0xFFFF5252, 0xFF52C8FF, 0xFFFFFFFF, 0xFFFFC84A, 0xFF1A1A1A, 0xFF121212},   // arcade
    };
    static final int[] COLORS = {0xFF3CE1FF, 0xFFFF465C, 0xFF5CFF8A, 0xFFE080FF};
    static final int GOLD = 0xFFFFC84A, BG = 0xFF070B16, WALL = 0xFF3A4660;
    static int TILE = 0xFF111A2E, TILE2 = 0xFF0D1526;
    static void apply(int k) {
        int[] s = SKINS[Math.max(0, Math.min(SKINS.length - 1, k))];
        for (int i = 0; i < 4; i++) COLORS[i] = s[i];
        TILE = s[4]; TILE2 = s[5];
    }

    /** Runner marker: 0 circle, 1 square, 2 triangle, 3 diamond. */
    static void marker(Canvas c, int shape, float x, float y, float r, Paint p) {
        Path path = new Path();
        switch (shape) {
            case 0: c.drawCircle(x, y, r, p); return;
            case 1: c.drawRoundRect(x - r * .85f, y - r * .85f, x + r * .85f, y + r * .85f, r * .25f, r * .25f, p); return;
            case 2: path.moveTo(x, y - r); path.lineTo(x + r * .95f, y + r * .8f); path.lineTo(x - r * .95f, y + r * .8f); path.close(); break;
            default: path.moveTo(x, y - r); path.lineTo(x + r, y); path.lineTo(x, y + r); path.lineTo(x - r, y); path.close(); break;
        }
        c.drawPath(path, p);
    }

    /** Arrow pointing in direction d (0 up, 1 down, 2 left, 3 right) centred at x,y. */
    static void arrow(Canvas c, int d, float x, float y, float r, Paint p) {
        float dx = Game.DIRS[d][0], dy = Game.DIRS[d][1];
        float px = -dy, py = dx;
        Path a = new Path();
        a.moveTo(x + dx * r, y + dy * r);
        a.lineTo(x - dx * r * .6f + px * r * .8f, y - dy * r * .6f + py * r * .8f);
        a.lineTo(x - dx * r * .2f, y - dy * r * .2f);
        a.lineTo(x - dx * r * .6f - px * r * .8f, y - dy * r * .6f - py * r * .8f);
        a.close();
        c.drawPath(a, p);
    }

    static void star(Canvas c, float x, float y, float r, Paint p) {
        Path s = new Path();
        s.moveTo(x, y - r); s.lineTo(x + r * .3f, y - r * .3f); s.lineTo(x + r, y); s.lineTo(x + r * .3f, y + r * .3f);
        s.lineTo(x, y + r); s.lineTo(x - r * .3f, y + r * .3f); s.lineTo(x - r, y); s.lineTo(x - r * .3f, y - r * .3f); s.close();
        c.drawPath(s, p);
    }
}

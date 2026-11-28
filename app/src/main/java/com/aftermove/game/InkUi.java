package com.aftermove.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.Gravity;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * WALL WAR views: a 2.5D board (angled, perspective-like ground, wooden wall blocks, the hero sprites as the moving pieces),
 * a top bar with the seats, and the wordless legend. The rules live in {@link InkGame} and are untouched.
 * Pieces move by sliding between tiles with a small hop and turn to face the way they go (front, back, side). That is a sprite slide, not a walking cycle.
 */
final class InkUi {
    private InkUi() {}

    interface Listener { void onPreview(int action); }

    static final class Board extends View {
        private float ROW = .56f;   // how tall one tile looks (1 = a true square seen from above); grows to use the free height so the tiles look squarer
        private static final float F = .96f, ROW0 = .92f, WALL_H = .52f, WALL_T = .17f, PAWN_H = 1.3f, THICK = .04f;
        private InkGame.State state;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private int preview = -1;
        private boolean selecting, build;
        private java.util.List<Integer> legalWalls = new ArrayList<>();
        private Runnable buildListener;
        private float[][] shown;               // runner positions (tile units) while animating
        private float[] hop = new float[4], lean = new float[4];
        private final int[] face = new int[4];
        private int faceKey = -1;
        private int[] outfits = {1, 2, 6, 3};
        private Listener listener;
        private float tn, cx, y0, K, gN;
        private boolean laid;
        private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());

        Board(Context c) { super(c); init(); }
        Board(Context c, android.util.AttributeSet a) { super(c, a); init(); }
        private void init() { outfits = InkAvatars.outfits(getContext(), 4); }
        void setListener(Listener l) { listener = l; }
        void setState(InkGame.State s) {
            boolean fresh = s != null && (faceKey != s.players * 100 + s.template || (s.round == 0 && s.placed == 0));
            state = s; shown = null; preview = -1; setBuild(false);
            if (fresh && s != null) { faceKey = s.players * 100 + s.template; for (int p = 0; p < s.players; p++) face[p] = towardCentre(s.pos[p][0], s.pos[p][1], s.cols, s.rows); }
            invalidate();
        }
        private static int towardCentre(int c, int r, int cols, int rows) {
            int dx = InkGame.centreC(cols) - c, dy = InkGame.centreR(rows) - r;
            return InkAvatars.facing8(dx, dy);
        }
        void setSelecting(boolean b) { selecting = b; preview = -1; if (!b) setBuild(false); invalidate(); if (buildListener != null) buildListener.run(); }
        boolean isSelecting() { return selecting; }
        void setBuildListener(Runnable r) { buildListener = r; }
        boolean isBuild() { return build; }
        /** Build mode: legal wall spots show as dots in the mover's colour and a tap picks one. Move mode is the normal state. */
        void setBuild(boolean b) {
            if (b && (!selecting || state == null || state.winner >= 0 || state.walls[state.placer()] <= 0)) b = false;
            boolean was = build; build = b; preview = -1; legalWalls.clear();
            if (b) for (int i = 0; i < InkGame.runs(bc(), br()).size(); i++) if (InkGame.legal(state, i)) legalWalls.add(i);
            if (b && legalWalls.isEmpty()) build = false;
            invalidate();
            if (was != build && buildListener != null) buildListener.run();
        }

        // ---- projection: ground (u across, v down the board, tile units) to screen. Far rows are narrower and shorter.
        private float g(float v) { return F + (1 - F) * v / br(); }
        private float G(float v) { return F * v + (1 - F) * v * v / (2f * br()); }
        private float px(float u, float v) { return cx + (u - bc() / 2f) * tn * g(v); }
        private float py(float v, float z) { return y0 + K * G(v) - z * tn * g(v); }
        private float barL, barT, barR, barB;
        /** System bar insets in px: the ground keeps drawing under the bars, only the playable board stays clear of them. */
        void setBarInsets(int l, int t, int r, int b) { barL = l; barT = t; barR = r; barB = b; invalidate(); }
        private void layoutBoard() {
            int n = bc(); gN = G(br());
            float hr = PAWN_H * g(.5f);
            float dpx = getResources().getDisplayMetrics().density;
            float inset = -3 * dpx + barT;   // arena reaches up: only a thin strip of sky and far castle stays above the parapet
            float res = Math.min(86 * dpx, getWidth() * .11f);   // the seats column on the left and the tools on the right: reserved equally so the board stays centred
            float fw = getWidth() * 56f / 1600f;   // the near castle wall along the bottom of the screen
            float w = getWidth() - barL - barR - 2 * res, hgt = getHeight() - inset - barB - fw;
            float tnW = w * .98f / n;
            // the width sets the tile size; the free height makes the tiles taller (squarer) instead of leaving the court short
            float rowFit = (hgt / tnW - hr - THICK - .15f) / gN;
            ROW = Math.max(ROW0, Math.min(1f, rowFit));
            float tnH = hgt / (hr + ROW * gN + THICK + .15f);
            tn = Math.min(tnW, tnH);
            K = ROW * tn;
            float total = hr * tn + K * gN + THICK * tn;
            cx = barL + res + w / 2f; y0 = inset + (hgt - total) / 2f + hr * tn;
            laid = true;
        }
        float[] tileCentre(int c, int r) { layoutBoard(); return new float[]{px(c + .5f, r + .5f), py(r + .5f, 0)}; }
        int legalWallCount() { return legalWalls.size(); }
        int firstLegalWall() { return legalWalls.get(0); }
        void toggleBuild() { setBuild(!build); }
        private boolean sharesVertex(int idx) {
            InkGame.Run w = InkGame.runs(bc(), br()).get(idx);
            for (int j : legalWalls) { InkGame.Run o = InkGame.runs(bc(), br()).get(j); if (o.type != w.type && wallVx(o) == wallVx(w) && wallVy(o) == wallVy(w)) return true; }
            return false;
        }
        private static float wallVx(InkGame.Run w) { return w.type == 0 ? w.c + w.len / 2f : w.c; }
        private static float wallVy(InkGame.Run w) { return w.type == 0 ? w.r : w.r + w.len / 2f; }
        /** Pixel centre of a wall's dot on the ground; a dot shares its vertex with a crossing wall only when both are legal, then both slide along their own wall. */
        float[] wallDot(int idx) {
            layoutBoard();
            InkGame.Run w = InkGame.runs(bc(), br()).get(idx);
            float gx = wallVx(w), gy = wallVy(w);
            if (sharesVertex(idx)) { if (w.type == 0) gx -= .2f; else gy += .2f; }
            return new float[]{px(gx, gy), py(gy, 0)};
        }
        void setLen(int l) { preview = -1; invalidate(); }
        int preview() { return preview; }
        /** Cancel: drop the previewed move or wall so nothing is sent; the player can pick again. */
        void clearPreview() { preview = -1; invalidate(); if (buildListener != null) buildListener.run(); }
        void setPreviewForTest(int p) { preview = p; }

        /** Slides each runner along its steps (a small hop per tile), turning it the way it goes, then calls done. */
        void play(final List<InkGame.Step> steps, final Runnable done) {
            if (state == null || steps == null || steps.isEmpty()) { done.run(); return; }
            shown = new float[4][];
            for (int i = 0; i < state.players; i++) shown[i] = new float[]{-9, -9};
            for (InkGame.Step s : steps) if (shown[s.player][0] == -9) { shown[s.player][0] = s.fromC; shown[s.player][1] = s.fromR; }
            final int FR = 14;
            final int[] k = {0, 0};
            h.post(new Runnable() { public void run() {
                if (k[0] >= steps.size()) { shown = null; hop = new float[4]; lean = new float[4]; invalidate(); done.run(); return; }
                InkGame.Step s = steps.get(k[0]);
                int dx = s.toC - s.fromC, dy = s.toR - s.fromR;
                if (k[1] == 0) face[s.player] = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? InkAvatars.RIGHT : InkAvatars.LEFT) : (dy > 0 ? InkAvatars.FRONT : InkAvatars.BACK);
                k[1]++;
                float f = k[1] / (float) FR, dist = (float) Math.hypot(dx, dy);
                shown[s.player][0] = s.fromC + dx * f; shown[s.player][1] = s.fromR + dy * f;
                hop[s.player] = (float) Math.abs(Math.sin(2 * Math.PI * f * Math.min(2f, Math.max(1f, dist)))) * .13f;   // two strides per tile
                lean[s.player] = (float) Math.sin(2 * Math.PI * f * Math.min(2f, Math.max(1f, dist)) * .5f * 2f) * 6f;
                invalidate();
                if (k[1] >= FR) { k[1] = 0; k[0]++; hop[s.player] = 0; lean[s.player] = 0; shown[s.player][0] = s.toC; shown[s.player][1] = s.toR; }
                h.postDelayed(this, 16);
            }});
        }

        @Override protected void onMeasure(int w, int hh) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(hh)); }

        private int bc() { return state == null ? InkGame.COLS : state.cols; }
        private int br() { return state == null ? InkGame.ROWS : state.rows; }
        private int ownerColor(int o) { return o == InkGame.NEUTRAL ? 0xFFB7C0D2 : Look.COLORS[o - 1]; }

        /** Action for a touch point. Move mode: the tapped tile. Build mode: the nearest legal wall dot. -1 when nothing fits. */
        int actionForTouch(float x, float y) {
            layoutBoard();
            if (build) {
                int best = -1; float bd = 1e9f, minTouch = 44 * getResources().getDisplayMetrics().density;
                for (int i : legalWalls) {
                    float[] d = wallDot(i); InkGame.Run w = InkGame.runs(bc(), br()).get(i);
                    float thr = minTouch;   // the nearest dot wins within a large finger radius, so neighbouring targets never overlap
                    float dd = (float) Math.hypot(d[0] - x, d[1] - y);
                    if (dd < thr && dd < bd) { bd = dd; best = i; }
                }
                return best;
            }
            float[] uv = groundAt(x, y);
            if (uv == null) return -1;
            int n = br();
            if (uv[0] < 0 || uv[1] < 0 || uv[0] >= bc() || uv[1] >= n) return -1;
            int ex = InkGame.MOVE_BASE + (int) Math.floor(uv[0]) * n + (int) Math.floor(uv[1]);
            if (selecting && state != null && state.winner < 0) {   // snap to the nearest legal step when the finger lands close (far tiles are small)
                float minTouch = 40 * getResources().getDisplayMetrics().density, bd = 1e9f; int best = -1;
                for (int m : InkGame.moves(state, state.placer())) {
                    float[] q = tileCentre(m / n, m % n); float dd = (float) Math.hypot(q[0] - x, q[1] - y);
                    if (dd < bd) { bd = dd; best = m; }
                }
                if (InkGame.moves(state, state.placer()).contains(ex - InkGame.MOVE_BASE)) return ex;
                if (best >= 0 && bd < minTouch) return InkGame.MOVE_BASE + best;
            }
            return ex;
        }
        private float[] groundAt(float x, float y) {
            float d = y - y0; if (d < 0) return null;
            int n = br();
            float a = (1 - F) / (2f * n), b = F, c = -d / K;
            float v = (float) ((-b + Math.sqrt(b * b - 4 * a * c)) / (2 * a));
            float u = bc() / 2f + (x - cx) / (tn * g(v));
            return new float[]{u, v};
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!selecting) return false;
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE || e.getAction() == MotionEvent.ACTION_UP) {
                int idx = actionForTouch(e.getX(), e.getY());
                boolean legalPick = idx >= 0 && InkGame.legal(state, idx);
                if (!legalPick) return true;   // taps on tiles or spots that are not legal change nothing, the current selection stays
                if (idx != preview) { preview = idx; invalidate(); if (listener != null) listener.onPreview(idx); if (buildListener != null) buildListener.run(); }
                return true;
            }
            return super.onTouchEvent(e);
        }

        private void quad(Canvas cv, float u0, float v0, float u1, float v1, float z, Paint p) {
            path.reset();
            path.moveTo(px(u0, v0), py(v0, z)); path.lineTo(px(u1, v0), py(v0, z)); path.lineTo(px(u1, v1), py(v1, z)); path.lineTo(px(u0, v1), py(v1, z)); path.close();
            cv.drawPath(path, p);
        }
        private static int mix(int a, int b, float t) {
            int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
            return 0xFF000000 | r << 16 | g << 8 | bl;
        }
        private void poly(Canvas cv, int color, float[] pts) {
            path.reset(); path.moveTo(pts[0], pts[1]);
            for (int i = 2; i < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
            path.close(); fill.setStyle(Paint.Style.FILL); fill.setColor(color); cv.drawPath(path, fill);
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(1f, tn * .018f)); line.setColor(0x55000000); line.setStrokeJoin(Paint.Join.ROUND); cv.drawPath(path, line);
        }

        /** One unit of wall: a wooden block with an owner-coloured top. horiz: along u at line v0; else along v at line u0. */
        private void wallUnit(Canvas cv, boolean horiz, float a, float b, int owner, int alpha, boolean endA, boolean endB) {
            int top = owner == InkGame.NEUTRAL ? 0xFFC9D2E2 : mix(ownerColor(owner), 0xFFFFFFFF, .18f);
            int front = owner == InkGame.NEUTRAL ? 0xFF8A93A6 : 0xFFB9783E, side = owner == InkGame.NEUTRAL ? 0xFF6F788B : 0xFF8F5A2B;
            float t = WALL_T / 2f, hz = WALL_H, e = .004f;
            if (horiz) {   // from column a to b along line r=b-line value stored in field below
                // a = u0, b = u1, line stored in wv
                float v = wv, u0 = a - e, u1 = b + e;
                if (alpha < 255) { front = (alpha << 24) | (front & 0xFFFFFF); side = (alpha << 24) | (side & 0xFFFFFF); top = (alpha << 24) | (top & 0xFFFFFF); }
                if (endA && (u0 + u1) / 2f > bc() / 2f) poly(cv, side, new float[]{px(u0, v - t), py(v - t, 0), px(u0, v + t), py(v + t, 0), px(u0, v + t), py(v + t, hz), px(u0, v - t), py(v - t, hz)});
                if (endB && (u0 + u1) / 2f < bc() / 2f) poly(cv, side, new float[]{px(u1, v - t), py(v - t, 0), px(u1, v + t), py(v + t, 0), px(u1, v + t), py(v + t, hz), px(u1, v - t), py(v - t, hz)});
                poly(cv, front, new float[]{px(u0, v + t), py(v + t, 0), px(u1, v + t), py(v + t, 0), px(u1, v + t), py(v + t, hz), px(u0, v + t), py(v + t, hz)});
                poly(cv, top, new float[]{px(u0, v - t), py(v - t, hz), px(u1, v - t), py(v - t, hz), px(u1, v + t), py(v + t, hz), px(u0, v + t), py(v + t, hz)});
            } else {
                float u = wv, v0 = a - e, v1 = b + e;
                if (alpha < 255) { front = (alpha << 24) | (front & 0xFFFFFF); side = (alpha << 24) | (side & 0xFFFFFF); top = (alpha << 24) | (top & 0xFFFFFF); }
                boolean right = u < bc() / 2f;      // the side facing the middle of the screen is the visible one
                float us = right ? u + t : u - t;
                poly(cv, side, new float[]{px(us, v0), py(v0, 0), px(us, v1), py(v1, 0), px(us, v1), py(v1, hz), px(us, v0), py(v0, hz)});
                if (endB) poly(cv, front, new float[]{px(u - t, v1), py(v1, 0), px(u + t, v1), py(v1, 0), px(u + t, v1), py(v1, hz), px(u - t, v1), py(v1, hz)});
                poly(cv, top, new float[]{px(u - t, v0), py(v0, hz), px(u + t, v0), py(v0, hz), px(u + t, v1), py(v1, hz), px(u - t, v1), py(v1, hz)});
            }
        }
        private float wv;

        private void wallRun(Canvas cv, int type, int c, int r, int len, int owner, int alpha) {
            if (type == 0) { wv = r; for (int i = 0; i < len; i++) wallUnit(cv, true, c + i, c + i + 1, owner, alpha, i == 0, i == len - 1); }
            else { wv = c; for (int i = 0; i < len; i++) wallUnit(cv, false, r + i, r + i + 1, owner, alpha, i == 0, i == len - 1); }
        }

        private void ellipse(Canvas cv, float u, float v, float rad, Paint p) {
            float w = tn * g(v) * rad, hh = w * ROW * 1.15f;
            cv.drawOval(new RectF(px(u, v) - w, py(v, 0) - hh, px(u, v) + w, py(v, 0) + hh), p);
        }

        /** Authored sandstone tile art mapped onto the tile's quad in perspective, tinted by the skin colour so the checker rhythm and cell edges stay clear. */
        private boolean texturedTile(Canvas cv, int c, int r, float gp, int tint, boolean skin0, boolean apron) {
            int h = (c * 92821) ^ (r * 68917); h = (h ^ (h >>> 11)) & 0x7fffffff;
            Bitmap tb = sprite("tile" + h % 6);
            if (tb == null) return false;
            float[] dst = {px(c + gp, r + gp), py(r + gp, 0), px(c + 1 - gp, r + gp), py(r + gp, 0), px(c + 1 - gp, r + 1 - gp), py(r + 1 - gp, 0), px(c + gp, r + 1 - gp), py(r + 1 - gp, 0)};
            float[] src = {0, 0, tb.getWidth(), 0, tb.getWidth(), tb.getHeight(), 0, tb.getHeight()};
            android.graphics.Matrix mx = new android.graphics.Matrix();
            if (!mx.setPolyToPoly(src, 0, dst, 0, 4)) return false;
            Path cp = new Path(); cp.moveTo(dst[0], dst[1]); cp.lineTo(dst[2], dst[3]); cp.lineTo(dst[4], dst[5]); cp.lineTo(dst[6], dst[7]); cp.close();
            cv.save(); cv.clipPath(cp); cv.concat(mx); cv.drawBitmap(tb, 0, 0, null); cv.restore();
            if (apron) { fill.setColor(0x58704818); quad(cv, c + gp, r + gp, c + 1 - gp, r + 1 - gp, 0, fill); return true; }
            fill.setColor((skin0 ? ((((c + r) & 1) == 0) ? 0x14FFFFFF : 0x22A0602A) : (tint & 0xFFFFFF) | 0x70000000));
            quad(cv, c + gp, r + gp, c + 1 - gp, r + 1 - gp, 0, fill);
            return true;
        }

        private int wornTile(int base, int c, int r) {
            int h = (c * 92821) ^ (r * 68917); h = (h ^ (h >>> 11)) & 0x7fffffff;
            float k = ((h % 13) - 6) / 100f;   // some tiles a little lighter, some a little darker
            int rr = (int) Math.min(255, Math.max(0, ((base >> 16) & 255) * (1 + k))), gg = (int) Math.min(255, Math.max(0, ((base >> 8) & 255) * (1 + k * .9f))), bb = (int) Math.min(255, Math.max(0, (base & 255) * (1 + k * .8f)));
            return 0xFF000000 | rr << 16 | gg << 8 | bb;
        }

        /** Imperfect ground: hairline cracks, a few grass tufts in some joints (not all), moss and dirt patches. Purely visual. */
        private void wearDetails(Canvas cv, int n, int rn) {
            float dp = getResources().getDisplayMetrics().density;
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(1f, dp * .8f)); line.setColor(0x44503820);
            for (int c = 0; c < n; c++) for (int r = 0; r < rn; r++) {
                int h = (c * 73856093) ^ (r * 19349663) ^ 0x5bd1e995; h = (h ^ (h >>> 13)) & 0x7fffffff;
                boolean edge = c == 0 || c == n - 1 || r == 0 || r == rn - 1;
                if (edge && h % 4 == 1) {   // moss patch cut from the reference art
                    float v = r + .55f, g0 = tn * g(v);
                    putSprite(cv, (h >>> 3) % 2 == 0 ? "moss1" : "moss2", px(c + .5f, v), py(v, 0), g0 * ((h >>> 3) % 2 == 0 ? .3f : .55f), (h & 2) != 0);
                }
                if (edge && h % 3 == 2 && c > 0 && r > 0) {   // grass tuft sitting in a joint at the wall base
                    float g0 = tn * g(r);
                    putSprite(cv, (h >>> 4) % 2 == 0 ? "tuft2" : "tuft5", px(c, r), py(r, 0) + g0 * .03f, g0 * .3f, (h & 4) != 0);
                }
            }
        }

        /** A crown of many small leaves with dark depth underneath, mid greens, sunlit tips and a few blossoms. No single circle is drawn as the crown. */
        private void leafMass(Canvas cv, float cx, float cy, float R, int seed, float dp) {
            java.util.Random rnd = new java.util.Random(seed);
            int[][] pal = {{0xFF1C4A26, 0xFF24602F}, {0xFF2F7A3A, 0xFF3B8F45}, {0xFF4FA64A, 0xFF69BD58}, {0xFF8FD46A, 0xFFB5E67E}};
            int[] cnt = {26, 34, 30, 16};
            for (int layer = 0; layer < 4; layer++) {
                float spread = R * (1f - layer * .16f);
                for (int i = 0; i < cnt[layer]; i++) {
                    double ang = rnd.nextDouble() * Math.PI * 2, rr = Math.sqrt(rnd.nextDouble()) * spread;
                    float x = cx + (float) Math.cos(ang) * (float) rr * 1.05f - layer * R * .06f;
                    float y = cy + (float) Math.sin(ang) * (float) rr * .85f - layer * R * .08f;
                    float lw = R * (.2f + rnd.nextFloat() * .16f), lh = lw * (.55f + rnd.nextFloat() * .25f);
                    fill.setColor(pal[layer][rnd.nextInt(2)]);
                    cv.save(); cv.rotate(rnd.nextFloat() * 180f, x, y);
                    cv.drawOval(new RectF(x - lw, y - lh, x + lw, y + lh), fill);
                    cv.restore();
                }
            }
            fill.setColor(0xFFFF8FB0);
            for (int i = 0; i < 4; i++) cv.drawCircle(cx + (rnd.nextFloat() - .5f) * R * 1.3f, cy + (rnd.nextFloat() - .3f) * R, Math.max(1.5f, R * .05f), fill);
        }

        /** The whole screen is one walled stone courtyard: sandstone floor to the edges, low parapet walls on the far and side edges, foliage outside. The playable tiles are the lighter ones in the middle. */
        private void drawArena(Canvas cv, int n, int rn) {
            float W = getWidth(), H = getHeight(), dp = getResources().getDisplayMetrics().density;
            float A = (W / 2f - 14 * dp) / tn, uL = n / 2f - A, uR = n / 2f + A, wh = .3f;
            float yH = Math.min(H * .17f, y0);   // the far parapet sits right above the first row, wherever the board starts
            float aq = (1 - F) / (2f * rn), dq = (yH - y0) / K, disc = Math.max(0f, F * F + 4f * aq * dq);
            int vTop = (int) Math.ceil((-F + (float) Math.sqrt(disc)) / (2f * aq));
            fill.setStyle(Paint.Style.FILL);
            // foliage behind everything, outside the walls: irregular clusters of shaded leaves, in two depth rows
            for (int k = 0; k < 14; k++) {
                int side = k % 2;
                float bx = (side == 0 ? 0 : W) + (side == 0 ? 1 : -1) * (((k * 37) % 50) - 10) * dp * .5f;
                float by = H * .16f + ((k * 53) % 300) * dp * .95f;
                if (by > H - 40 * dp) by -= H * .45f;
                leafMass(cv, bx, by, (20 + (k * 7) % 16) * dp, k * 977 + 13, dp);
            }
            for (int side = 0; side < 2; side++) {
                float tx = side == 0 ? 22 * dp : W - 22 * dp;
                for (int k = 0; k < 2; k++) {
                    float ty = H * (.36f + .3f * k) + (side * 17 - 8) * dp, tr = (24 + 5 * ((k + side) % 2)) * dp;
                    fill.setColor(0x33000000); cv.drawOval(new RectF(tx - tr * .9f, ty + tr * 1.2f, tx + tr * .9f, ty + tr * 1.55f), fill);
                    fill.setColor(0xFF5A3A1E); cv.drawRect(tx - tr * .15f, ty + tr * .2f, tx + tr * .15f, ty + tr * 1.4f, fill);
                    fill.setColor(0xFF7A5230); cv.drawRect(tx - tr * .15f, ty + tr * .2f, tx - tr * .03f, ty + tr * 1.4f, fill);
                    fill.setColor(0xFF3E2812); for (int q = 0; q < 4; q++) cv.drawRect(tx + tr * .02f, ty + tr * (.35f + q * .25f), tx + tr * .13f, ty + tr * (.4f + q * .25f), fill);
                    leafMass(cv, tx, ty, tr, k * 311 + side * 71 + 5, dp);
                }
            }
            for (int r = vTop; py(r, 0) < H + tn; r++) {
                int c0 = (int) Math.ceil(uL), c1 = (int) Math.floor(uR);
                for (int c = c0; c < c1; c++) {
                    if (c >= 0 && c < n && r >= 0 && r < rn) continue;
                    boolean a = ((c + r) & 1) == 0;
                    fill.setColor(a ? 0xFFC4A173 : 0xFFB9966A);
                    if (!texturedTile(cv, c, r, -.004f, a ? 0xFFC4A173 : 0xFFB9966A, false, true)) quad(cv, c - .004f, r - .004f, c + 1.004f, r + 1.004f, 0, fill);
                }
            }
            fill.setColor(0x22000000); quad(cv, uL, vTop, uR, vTop + 1.2f, 0, fill);
            // far parapet: front face, top face and block joints
            float[] ff = {px(uL, vTop), py(vTop, 0), px(uR, vTop), py(vTop, 0), px(uR, vTop), py(vTop, 0) - wh * tn * g(vTop), px(uL, vTop), py(vTop, 0) - wh * tn * g(vTop)};
            poly(cv, 0xFFA98457, ff);
            Bitmap mb = sprite("masonry");
            if (mb != null) {
                int k = 0;
                for (float u0 = uL; u0 < uR; u0 += 3f, k++) {
                    float u1 = Math.min(uR, u0 + 3f);
                    float zt = wh * tn * g(vTop);
                    float[] dst = {px(u0, vTop), py(vTop, 0) - zt, px(u1, vTop), py(vTop, 0) - zt, px(u1, vTop), py(vTop, 0), px(u0, vTop), py(vTop, 0)};
                    float sx0 = (k * 310) % 1200;
                    float[] src = {sx0, 0, sx0 + 400 * (u1 - u0) / 3f, 0, sx0 + 400 * (u1 - u0) / 3f, 56, sx0, 56};
                    android.graphics.Matrix mx = new android.graphics.Matrix();
                    if (!mx.setPolyToPoly(src, 0, dst, 0, 4)) continue;
                    Path cp = new Path(); cp.moveTo(dst[0], dst[1]); cp.lineTo(dst[2], dst[3]); cp.lineTo(dst[4], dst[5]); cp.lineTo(dst[6], dst[7]); cp.close();
                    cv.save(); cv.clipPath(cp); cv.concat(mx); cv.drawBitmap(mb, 0, 0, null); cv.restore();
                }
            }
            fill.setColor(0xFFD9BC8A); quad(cv, uL - .4f, vTop - .45f, uR + .4f, vTop, wh, fill);
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(1f, tn * .02f)); line.setColor(0x55000000);
            for (float u = uL; u < uR; u += 1.5f) cv.drawLine(px(u, vTop), py(vTop, 0), px(u, vTop), py(vTop, 0) - wh * tn * g(vTop), line);
            // merlons (battlement blocks) on the far parapet top, and a stone pillar at each far corner
            for (float u = uL + .3f; u < uR - .6f; u += 1.5f) {
                float zb = wh, zt = wh + .16f;
                float[] mf = {px(u, vTop), py(vTop, zb), px(u + .8f, vTop), py(vTop, zb), px(u + .8f, vTop), py(vTop, zt), px(u, vTop), py(vTop, zt)};
                poly(cv, 0xFFBE9A66, mf);
                float[] mt = {px(u, vTop), py(vTop, zt), px(u + .8f, vTop), py(vTop, zt), px(u + .8f, vTop - .25f), py(vTop - .25f, zt), px(u, vTop - .25f), py(vTop - .25f, zt)};
                poly(cv, 0xFFE6CC9C, mt);
            }
            for (int side = 0; side < 2; side++) {
                float u = side == 0 ? uL - .45f : uR - .05f, pz = wh + .55f;
                float[] pf = {px(u, vTop), py(vTop, 0), px(u + .5f, vTop), py(vTop, 0), px(u + .5f, vTop), py(vTop, pz), px(u, vTop), py(vTop, pz)};
                poly(cv, 0xFF9C7745, pf);
                float[] pt = {px(u, vTop), py(vTop, pz), px(u + .5f, vTop), py(vTop, pz), px(u + .5f, vTop - .3f), py(vTop - .3f, pz), px(u, vTop - .3f), py(vTop - .3f, pz)};
                poly(cv, 0xFFE9D3A4, pt);
                fill.setColor(0xFFE8B84A); cv.drawCircle(px(u + .25f, vTop - .15f), py(vTop - .15f, pz) - tn * g(vTop) * .1f, tn * g(vTop) * .1f, fill);   // gold finial
            }
            // side parapets (inner faces seen from the camera) with a lighter top
            for (int side = 0; side < 2; side++) {
                float u = side == 0 ? uL : uR, o = side == 0 ? -.3f : .3f;
                int vb = (int) Math.ceil(vTop + 40);
                float vEnd = vTop; while (py(vEnd, 0) < H + tn) vEnd++;
                float[] sf = {px(u, vTop), py(vTop, 0), px(u, vEnd), py(vEnd, 0), px(u, vEnd), py(vEnd, 0) - wh * tn * g(vEnd), px(u, vTop), py(vTop, 0) - wh * tn * g(vTop)};
                poly(cv, side == 0 ? 0xFF94703F : 0xFF8A6838, sf);
                Bitmap wb = sprite("masonry");   // masonry from the reference art, mapped in perspective onto the wall face
                if (wb != null) {
                    int sx = 0;
                    for (float v0 = vTop; v0 < vEnd; v0 += 2f, sx++) {
                        float v1 = Math.min(vEnd, v0 + 2f);
                        float[] dst = {px(u, v0), py(v0, 0) - wh * tn * g(v0), px(u, v1), py(v1, 0) - wh * tn * g(v1), px(u, v1), py(v1, 0), px(u, v0), py(v0, 0)};
                        float sx0 = (sx * 230) % 1300;
                        float[] src = {sx0, 0, sx0 + 220, 0, sx0 + 220, 56, sx0, 56};
                        android.graphics.Matrix mx = new android.graphics.Matrix();
                        if (!mx.setPolyToPoly(src, 0, dst, 0, 4)) continue;
                        cv.save(); Path cp = new Path(); cp.moveTo(dst[0], dst[1]); cp.lineTo(dst[2], dst[3]); cp.lineTo(dst[4], dst[5]); cp.lineTo(dst[6], dst[7]); cp.close(); cv.clipPath(cp);
                        cv.concat(mx); cv.drawBitmap(wb, 0, 0, null); cv.restore();
                    }
                }
                float[] top = {px(u, vTop), py(vTop, 0) - wh * tn * g(vTop), px(u + o, vTop), py(vTop, 0) - wh * tn * g(vTop), px(u + o, vEnd), py(vEnd, 0) - wh * tn * g(vEnd), px(u, vEnd), py(vEnd, 0) - wh * tn * g(vEnd)};
                poly(cv, 0xFFD9BC8A, top);
                for (float v = vTop + 1; v < vEnd; v += 1.5f) cv.drawLine(px(u, v), py(v, 0), px(u, v), py(v, 0) - wh * tn * g(v), line);
                cv.drawLine(px(u, vTop), py(vTop, 0) - wh * tn * g(vTop) * .5f, px(u, vEnd), py(vEnd, 0) - wh * tn * g(vEnd) * .5f, line);   // stone course, matching the top and front walls
            }
            // props on the floor all around the court (trees, bushes, lamps, barrels, flower beds, rocks), far to near, never on the playable tiles
            int c0p = (int) Math.ceil(uL), c1p = (int) Math.floor(uR);
            for (int r = vTop + 1; py(r, 0) < H + tn * .5f; r++) {
                for (int c = c0p; c < c1p; c++) {
                    if (r >= rn) continue;   // below the court is the front wall: nothing peeks out under it
                    if (c >= 0 && c < n && r >= 0 && r < rn) continue;
                    boolean nearBoard = c >= -1 && c <= n && r >= -1 && r <= rn;
                    int hsh = (c * 73856093) ^ (r * 19349663); hsh = (hsh ^ (hsh >>> 13)) & 0x7fffffff;
                    int kind = hsh % 9;
                    boolean outerRing = c < -1 || c > n || r > rn + 1 || r < -2;
                    if ((hsh >>> 4) % 10 >= (outerRing ? 6 : 4)) continue;   // thin the props out: not every floor tile gets one
                    if (kind <= 2) kind = 6 + (hsh >>> 8) % 3;   // no trees on the courtyard floor: trees stand outside the walls
                    boolean tall = kind == 3;
                    if (nearBoard && (tall && (r >= rn - 0 && c >= 0 && c < n))) kind = 8;   // keep tall things off the row right under the board
                    if (nearBoard && r == -1 && c >= 0 && c < n) kind = hsh % 2 == 0 ? 8 : 6;
                    drawProp(cv, kind, c + .5f, r + .5f, hsh);
                }
            }
            fill.setColor(0xFFB48C55); quad(cv, 0, 0, n, rn, 0, fill);
        }

        private void drawProp(Canvas cv, int kind, float u, float v, int hsh) {
            float sc = tn * g(v), x = px(u, v), y = py(v, 0);
            fill.setStyle(Paint.Style.FILL);
            switch (kind) {
                case 0: case 1: case 2: {   // tree with trunk and layered crown
                    float tr = sc * (.5f + (hsh % 3) * .05f);
                    fill.setColor(0x33000000); cv.drawOval(new RectF(x - tr * .8f, y - tr * .12f, x + tr * .8f, y + tr * .26f), fill);
                    fill.setColor(0xFF6B4423); cv.drawRect(x - tr * .13f, y - tr * 1.0f, x + tr * .13f, y, fill);
                    leafMass(cv, x, y - tr * 1.35f, tr * .95f, hsh * 31 + 7, getResources().getDisplayMetrics().density);
                    break;
                }
                case 3: {   // lamp post with a warm glow
                    fill.setColor(0x33000000); cv.drawOval(new RectF(x - sc * .22f, y - sc * .05f, x + sc * .22f, y + sc * .1f), fill);
                    fill.setColor(0xFF4A3A2A); cv.drawRect(x - sc * .04f, y - sc * 1.15f, x + sc * .04f, y, fill);
                    fill.setColor(0x44FFD86B); cv.drawCircle(x, y - sc * 1.22f, sc * .3f, fill);
                    fill.setColor(0xFFFFE08A); cv.drawCircle(x, y - sc * 1.22f, sc * .13f, fill);
                    break;
                }
                case 4: {   // barrel
                    fill.setColor(0x33000000); cv.drawOval(new RectF(x - sc * .28f, y - sc * .06f, x + sc * .28f, y + sc * .1f), fill);
                    fill.setColor(0xFF8F5A2B); cv.drawRoundRect(new RectF(x - sc * .22f, y - sc * .55f, x + sc * .22f, y), sc * .08f, sc * .08f, fill);
                    fill.setColor(0xFF5E3A1A); cv.drawRect(x - sc * .22f, y - sc * .4f, x + sc * .22f, y - sc * .35f, fill); cv.drawRect(x - sc * .22f, y - sc * .2f, x + sc * .22f, y - sc * .15f, fill);
                    break;
                }
                case 5: {   // crate
                    fill.setColor(0x33000000); cv.drawOval(new RectF(x - sc * .3f, y - sc * .05f, x + sc * .3f, y + sc * .1f), fill);
                    fill.setColor(0xFFB9783E); cv.drawRect(x - sc * .22f, y - sc * .44f, x + sc * .22f, y, fill);
                    fill.setColor(0xFF8F5A2B); cv.drawRect(x - sc * .22f, y - sc * .44f, x + sc * .22f, y - sc * .38f, fill); cv.drawRect(x - sc * .02f, y - sc * .44f, x + sc * .02f, y, fill);
                    break;
                }
                case 6: {   // flower bed
                    putSprite(cv, "bush" + (hsh >>> 6) % 4, x, y, sc * .6f, (hsh & 1) == 1);
                    break;
                }
                case 7: {   // rock
                    putSprite(cv, "rock", x, y, sc * .4f, (hsh & 1) == 0);
                    break;
                }
                default: {   // bush
                    putSprite(cv, "bush" + (hsh >>> 6) % 4, x, y, sc * (.8f + (hsh % 4) * .08f), (hsh & 1) == 0);
                }
            }
        }

        @Override protected void onDraw(Canvas cv) {
            if (state == null) return;
            layoutBoard();
            int n = bc(), rn = br();
            boolean skin0 = Points.skin(getContext()) == 0;
            int tileA = skin0 ? 0xFFE9C894 : mix(Look.TILE, 0xFFFFFFFF, .42f), tileB = skin0 ? 0xFFDDB57C : mix(Look.TILE2, 0xFFFFFFFF, .34f);
            drawArena(cv, n, rn);
            for (int c = 0; c < n; c++) for (int r = 0; r < rn; r++) {
                fill.setStyle(Paint.Style.FILL); fill.setColor(wornTile(((c + r) & 1) == 0 ? tileA : tileB, c, r));
                float gp = .02f;
                if (!texturedTile(cv, c, r, gp, ((c + r) & 1) == 0 ? tileA : tileB, skin0, false)) quad(cv, c + gp, r + gp, c + 1 - gp, r + 1 - gp, 0, fill);
                fill.setColor(0x22FFFFFF); quad(cv, c + gp, r + gp, c + 1 - gp, r + gp + .12f, 0, fill);   // soft light on the far edge of each tile
            }
            wearDetails(cv, n, rn);
            {   // centre goal: gold plate with a star
                int ce = InkGame.centreC(n), cr = InkGame.centreR(rn);
                fill.setColor(0x66FFC84A); ellipse(cv, ce + .5f, cr + .5f, .5f, fill);
                fill.setColor(0xFFFFC93C); ellipse(cv, ce + .5f, cr + .5f, .36f, fill);
                fill.setColor(0xFFFFE9A0); ellipse(cv, ce + .5f, cr + .5f, .27f, fill);
                path.reset();
                float w0 = tn * g(cr + .5f) * .24f, cxs = px(ce + .5f, cr + .5f), cys = py(cr + .5f, 0);
                for (int i = 0; i < 10; i++) { double a = -Math.PI / 2 + i * Math.PI / 5; float rr = (i % 2 == 0) ? w0 : w0 * .45f; float xx = cxs + (float) Math.cos(a) * rr, yy = cys + (float) Math.sin(a) * rr * ROW * 1.15f; if (i == 0) path.moveTo(xx, yy); else path.lineTo(xx, yy); }
                path.close(); fill.setColor(0xFFE08A00); cv.drawPath(path, fill);
            }
            if (selecting && !build && state.winner < 0) {   // legal steps for whoever moves now
                int pc = Look.COLORS[state.placer()];
                for (int m : InkGame.moves(state, state.placer())) { fill.setColor((pc & 0x00FFFFFF) | 0x77000000); ellipse(cv, m / rn + .5f, m % rn + .5f, .34f, fill); }
            }
            if (preview >= InkGame.MOVE_BASE) {
                int m = preview - InkGame.MOVE_BASE; boolean ok = InkGame.legal(state, preview);
                line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(2f, tn * .06f)); line.setColor(ok ? 0xFFFFFFFF : 0xFFFF465C);
                float w = tn * g(m % rn + .5f) * .46f, hh = w * ROW * 1.15f;
                cv.drawOval(new RectF(px(m / rn + .5f, m % rn + .5f) - w, py(m % rn + .5f, 0) - hh, px(m / rn + .5f, m % rn + .5f) + w, py(m % rn + .5f, 0) + hh), line);
            }
            // depth-sorted scene: wall units and runners, far to near
            List<float[]> items = new ArrayList<>();   // {key, kind(0 wall unit,1 pawn), a, b, c, d}
            for (int c = 0; c < n; c++) for (int r = 1; r < rn; r++) if (state.h[c][r] != 0) items.add(new float[]{r, 0, 0, c, r, state.h[c][r]});
            for (int c = 1; c < n; c++) for (int r = 0; r < rn; r++) if (state.v[c][r] != 0) items.add(new float[]{r + .5f, 0, 1, c, r, state.v[c][r]});
            for (int p = 0; p < state.players; p++) {
                float[] ps = shown != null && shown[p] != null && shown[p][0] != -9 ? shown[p] : new float[]{state.pos[p][0], state.pos[p][1]};
                items.add(new float[]{ps[1] + .5f + .01f, 1, p, ps[0], ps[1], hop[p]});
            }
            java.util.Collections.sort(items, (x, y) -> Float.compare(x[0], y[0]));
            for (float[] it : items) {
                if (it[1] == 0) {
                    int c = (int) it[3], r = (int) it[4], own = (int) it[5];
                    if (it[2] == 0) { wv = r; wallUnit(cv, true, c, c + 1, own, 255, isRunEnd(true, c, r, -1), isRunEnd(true, c, r, 1)); }
                    else { wv = c; wallUnit(cv, false, r, r + 1, own, 255, isRunEnd(false, c, r, -1), isRunEnd(false, c, r, 1)); }
                } else drawPawn(cv, (int) it[2], it[3], it[4], it[5]);
            }
            if (build) {
                int pc = Look.COLORS[state.placer()];
                for (int i : legalWalls) {
                    float[] d = wallDot(i);
                    boolean sel = i == preview;
                    float sc = tn * g(wallVy(InkGame.runs(bc(), br()).get(i))), dp = getResources().getDisplayMetrics().density;
                    fill.setStyle(Paint.Style.FILL);
                    if (sel) {   // the chosen spot: a large ringed marker (the wall preview is drawn on the board too)
                        fill.setColor(0xAA000000); cv.drawCircle(d[0], d[1], Math.max(sc * .15f, dp * 11), fill);
                        fill.setColor(pc); cv.drawCircle(d[0], d[1], Math.max(sc * .115f, dp * 8), fill);
                        line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(tn * .03f); line.setColor(0xFFFFFFFF); cv.drawCircle(d[0], d[1], Math.max(sc * .19f, dp * 13), line);
                    } else {   // the other legal spots: small quiet dots, so the board stays readable (a tap still picks the nearest one within a finger)
                        fill.setColor((pc & 0x00FFFFFF) | 0xE6000000); cv.drawCircle(d[0], d[1], Math.max(sc * .022f, dp * 1.5f), fill);
                    }
                }
            }
            if (preview >= 0 && preview < InkGame.MOVE_BASE) {
                InkGame.Run w = InkGame.runs(bc(), br()).get(preview);
                wallRun(cv, w.type, w.c, w.r, w.len, state.placer() + 1, 190);
            }
            drawFrontWall(cv);
            drawEdgeDressing(cv);
        }

        /** Greenery on the near wall, a lantern and low timber fence on the left, flowering bushes in the corners. Placed around the edges, never on the tiles. */
        private void drawEdgeDressing(Canvas cv) {
            float W = getWidth(), H = getHeight();
            float top = H - barB - W * 56f / 1600f;
            float fh = W * 56f / 1600f, wtop = H - barB - fh;
            for (int i = 0; i < 11; i++) { float vx = W * (.04f + i * .092f + ((i * 7) % 5) * .006f), vw = fh * (.34f + (i % 3) * .06f); putSprite(cv, "vine" + i % 5, vx, wtop + fh * .1f + vw * 1.71f, vw, i % 2 == 1); }
            putSprite(cv, "bush2", W * .045f, wtop + fh * .5f, W * .06f, false);
            putSprite(cv, "bush1", W * .955f, wtop + fh * .5f, W * .06f, true);
            putSprite(cv, "lamp2", W * .05f, H * .56f, W * .04f, false);
        }

        /** The near castle wall across the bottom of the screen: it closes the courtyard, so the court sits inside the castle and nothing is layered over it. */
        private void drawFrontWall(Canvas cv) {
            float W = getWidth(), H = getHeight();
            Bitmap bm = sprite("masonry");
            if (bm == null) return;
            float fh = W * 56f / 1600f;
            cv.drawBitmap(bm, null, new RectF(0, H - barB - fh, W, H), null);
        }

        private final java.util.HashMap<String, Bitmap> sprites = new java.util.HashMap<>();

        /** Authored art from assets/arena (cut from the user's reference image). */
        private Bitmap sprite(String name) {
            if (!sprites.containsKey(name)) {
                Bitmap b = null;
                try (java.io.InputStream in = getContext().getAssets().open("arena/" + name + ".png")) { b = android.graphics.BitmapFactory.decodeStream(in); } catch (Exception ignore) { }
                sprites.put(name, b);
            }
            return sprites.get(name);
        }

        /** Draw a sprite with its bottom-centre at (cx, by), scaled to the given width. */
        private void putSprite(Canvas cv, String name, float cx, float by, float w, boolean flip) {
            Bitmap bm = sprite(name);
            if (bm == null) return;
            float h = w * bm.getHeight() / bm.getWidth();
            cv.save();
            if (flip) cv.scale(-1f, 1f, cx, by);
            cv.drawBitmap(bm, null, new RectF(cx - w / 2, by - h, cx + w / 2, by), null);
            cv.restore();
        }

        /** A wall unit is the end of its wall when the next unit of the same owner in that direction is absent. */
        private boolean isRunEnd(boolean horiz, int c, int r, int dir) {
            int n = bc(), rn = br();
            if (horiz) { int c2 = c + dir; return c2 < 0 || c2 >= n || state.h[c2][r] != state.h[c][r]; }
            int r2 = r + dir; return r2 < 0 || r2 >= rn || state.v[c][r2] != state.v[c][r];
        }

        /** The way a piece looks when it stands (or hops) at this spot: always toward the goal star. */
        int facingAt(float tc, float tr) { return towardCentre(Math.round(tc), Math.round(tr), bc(), br()); }
        /** Facing of seat p right now, using the animated spot while it hops. */
        int facingNow(int p) { float[] ps = shown != null && shown[p] != null && shown[p][0] != -9 ? shown[p] : new float[]{state.pos[p][0], state.pos[p][1]}; return facingAt(ps[0], ps[1]); }
        private void drawPawn(Canvas cv, int p, float tc, float tr, float hopH) {
            float u = tc + .5f, v = tr + .5f, sc = tn * g(v);
            float x = px(u, v), y = py(v, 0);
            // shadow and seat ring on the ground
            fill.setStyle(Paint.Style.FILL); fill.setColor(0x55000000);
            float shr = 1f - Math.min(.3f, hopH * 1.2f);
            cv.drawOval(new RectF(x - sc * .34f * shr, y - sc * .12f * shr, x + sc * .34f * shr, y + sc * .12f * shr), fill);
            boolean active = state.placer() == p && state.winner < 0;
            line.setStyle(Paint.Style.STROKE); line.setStrokeWidth(Math.max(2f, sc * (active ? .075f : .05f))); line.setColor(Look.COLORS[p]);
            cv.drawOval(new RectF(x - sc * .42f, y - sc * .15f, x + sc * .42f, y + sc * .15f), line);
            int fc = facingAt(tc, tr);   // always look at the goal star, also while hopping
            Bitmap b = InkAvatars.sprite(getContext(), outfits[p], fc);
            if (b == null) { fill.setColor(Look.COLORS[p]); cv.drawCircle(x, y - sc * .5f, sc * .3f, fill); return; }
            float hgt = PAWN_H * sc, wid = hgt * b.getWidth() / b.getHeight();
            float lift = hopH * sc;
            cv.save();
            cv.rotate(lean[p], x, y);
            if (InkAvatars.mirrored(fc)) cv.scale(-1f, 1f, x, 0);
            cv.drawBitmap(b, null, new RectF(x - wid / 2f, y - hgt + sc * .06f - lift, x + wid / 2f, y + sc * .06f - lift), null);
            cv.restore();
        }
    }

    static final class Hud extends View {
        private InkGame.State state;
        private int[] types = new int[4];
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] outfits;
        Hud(Context c) { super(c); outfits = InkAvatars.outfits(c, 4); }
        Hud(Context c, android.util.AttributeSet a) { super(c, a); outfits = InkAvatars.outfits(c, 4); }
        void set(InkGame.State s, int[] t) { state = s; types = t; invalidate(); }
        private int mine = -1;
        /** The seat that is this phone's player (online and room matches); -1 = same device. */
        void setMine(int seat) { if (seat != mine) { mine = seat; invalidate(); } }
        String label(int p) {
            Context c = getContext(); if (types[p] > 0) return c.getString(R.string.hud_computer);
            int me = mine; if (me < 0) { boolean anyCpu = false; for (int i = 0; i < state.players; i++) if (types[i] > 0) anyCpu = true; if (anyCpu) { for (int i = 0; i < state.players; i++) if (types[i] == 0) { me = i; break; } } }
            if (me >= 0) return p == me ? c.getString(R.string.ww_you) : c.getString(R.string.hud_opponent);
            return c.getString(R.string.player_n, p + 1);
        }
        private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float cardH() { return 38 * getResources().getDisplayMetrics().density; }
        private float gapH() { return 4 * getResources().getDisplayMetrics().density; }
        @Override protected void onMeasure(int w, int h) {
            int n = state == null ? 4 : state.players;
            setMeasuredDimension(MeasureSpec.getSize(w), (int) (n * cardH() + (n - 1) * gapH()));
        }
        @Override protected void onDraw(Canvas cv) {
            if (state == null) return;
            int n = state.players;
            float ch = cardH(), gp = gapH(), w = getWidth(), dp = getResources().getDisplayMetrics().density;
            txt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); txt.setTextAlign(Paint.Align.LEFT); txt.setColor(0xFFFFFFFF); txt.setTextSize(ch * .42f);
            for (int p = 0; p < n; p++) {
                float t = p * (ch + gp), cy = t + ch / 2f;
                boolean active = state.placer() == p && state.winner < 0;
                fill.setStyle(Paint.Style.FILL); fill.setColor(active ? 0xF02A1F6B : 0xB01C1747);
                cv.drawRoundRect(0, t, w, t + ch, ch * .3f, ch * .3f, fill);
                line.setStyle(Paint.Style.STROKE); line.setColor(Look.COLORS[p]);
                line.setStrokeWidth(active ? ch * .075f : ch * .03f); line.setAlpha(active ? 255 : 140);
                cv.drawRoundRect(0, t, w, t + ch, ch * .3f, ch * .3f, line);
                float r = ch * .38f, ax = ch * .5f;
                fill.setColor(0xFF3A2D8A); cv.drawCircle(ax, cy, r, fill);
                Bitmap b = InkAvatars.sprite(getContext(), outfits[p], InkAvatars.FRONT);
                if (b != null) {
                    cv.save(); android.graphics.Path clip = new android.graphics.Path(); clip.addCircle(ax, cy, r, android.graphics.Path.Direction.CW); cv.clipPath(clip);
                    float sw = r * 2.5f, sh = sw * b.getHeight() / b.getWidth();
                    cv.drawBitmap(b, null, new RectF(ax - sw / 2f, cy - r * 1.05f, ax + sw / 2f, cy - r * 1.05f + sh), null);
                    cv.restore();
                }
                line.setStrokeWidth(ch * .06f); line.setAlpha(255); cv.drawCircle(ax, cy, r, line);
                // name label on top, wall plank and the number left underneath
                float wx = ch * 1.05f;
                txt.setTextSize(ch * .29f); txt.setColor(types[p] > 0 ? 0xFF9FE6FF : 0xFFFFE27A); cv.drawText(label(p), wx, t + ch * .42f, txt);
                txt.setTextSize(ch * .36f); txt.setColor(0xFFFFFFFF);
                float wy = t + ch * .72f;
                fill.setColor(0xFFB9783E); cv.drawRoundRect(wx, wy - ch * .17f, wx + ch * .14f, wy + ch * .17f, 3, 3, fill);
                fill.setColor(Look.COLORS[p]); cv.drawRoundRect(wx, wy - ch * .17f, wx + ch * .14f, wy - ch * .05f, 3, 3, fill);
                cv.drawText(String.valueOf(state.walls[p]), wx + ch * .26f, wy + ch * .13f, txt);
                for (int i = 0; i < types[p]; i++) {   // computer level bars
                    fill.setColor(Look.COLORS[p]);
                    float bx = w - ch * .1f - (5 - i) * ch * .09f;
                    cv.drawRect(bx, t + ch - 4 * dp - ch * (.08f + .04f * i), bx + ch * .06f, t + ch - 4 * dp, fill);
                }
            }
        }
    }

    /** Wordless how-to: step one tile or place one wall; jump over runners; first on the centre wins. */
    /** The help card: one icon and one plain sentence per control. */
    static final class Legend extends android.widget.LinearLayout {
        Legend(Context c) {
            super(c); setOrientation(VERTICAL);
            int[] ic = {R.drawable.ic_move, R.drawable.ic_wall, R.drawable.ic_check, R.drawable.ic_star};
            int[] tx = {R.string.lg_move, R.string.lg_wall, R.string.lg_confirm, R.string.lg_win};
            int[] cl = {0xFF4DA3FF, 0xFFFFB347, 0xFF5BD68C, 0xFFFFD84A};
            for (int i = 0; i < 4; i++) {
                android.widget.LinearLayout row = new android.widget.LinearLayout(c); row.setOrientation(HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setTag("lg" + i);
                android.widget.ImageView iv = new android.widget.ImageView(c); iv.setImageResource(ic[i]); iv.setPadding(Wz.dp(c, 6), Wz.dp(c, 6), Wz.dp(c, 6), Wz.dp(c, 6));
                iv.setBackground(Wz.button(c, cl[i], cl[i] & 0xFFBBBBBB, 0xFF202020, 12));
                row.addView(iv, new LayoutParams(Wz.dp(c, 36), Wz.dp(c, 36)));
                android.widget.TextView t = Wz.text(c, c.getString(tx[i]), 13, android.graphics.Color.WHITE); t.setShadowLayer(0, 0, 0, 0);
                LayoutParams tl = new LayoutParams(0, -2, 1f); tl.leftMargin = Wz.dp(c, 10); row.addView(t, tl);
                LayoutParams rl = new LayoutParams(-1, -2); rl.bottomMargin = Wz.dp(c, 6); addView(row, rl);
            }
        }
    }
}

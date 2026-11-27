package com.aftermove.game;

import android.graphics.Canvas;

/**
 * The character on the stage, as a swappable component. The stage owns the slots (where each player stands), the anchor points (feet at
 * footY, centre at cx, height) and the state (turn step 0..10, dance id, time since the dance began); the renderer only draws one avatar there.
 * Today: the original 2D sprites ({@link SpriteAvatars}). A 3D character can implement this later without changing the stage layout,
 * the control of your own character, or the network lines.
 */
interface StageAvatars {
    /** Width over height of one avatar, so the stage can size a row to fit. */
    float aspect();
    /** Load what an outfit needs (off the UI thread is fine); called when a player joins. */
    void prepare(int outfit);
    /** Draw one avatar standing with its feet at (cx, footY) and the given height. Returns true when it is animating and needs another frame. */
    boolean draw(Canvas c, int outfit, int face, int dance, long danceMs, float cx, float footY, float height);
}

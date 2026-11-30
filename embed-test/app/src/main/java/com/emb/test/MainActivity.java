package com.emb.test;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.os.Bundle;

/** Plain Java host screen (stands in for the Waimzel menu). Play opens the embedded Godot scene. */
public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(Color.rgb(30, 20, 50));
        TextView t = new TextView(this);
        t.setText("Embed test (Java host + Godot 4.7.2)"); t.setTextColor(Color.rgb(255, 215, 0)); t.setTextSize(22);
        Button play = new Button(this); play.setText("Play");
        play.setOnClickListener(v -> { android.util.Log.i("EmbTest", "0. Play pressed"); startActivity(new Intent(this, GameActivity.class)); });
        l.addView(t); l.addView(play);
        setContentView(l);
    }
}

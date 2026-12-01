package com.aftermove.hybrid;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;

public class LobbyActivity extends Activity {
  private String selected = "M";
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setBackgroundColor(Color.WHITE);
    TextView t = new TextView(this); t.setText("Native lobby (Java). Pick a character, then Play opens Godot.\nsimulation only (hybrid link test)"); t.setTextSize(18); t.setPadding(40,40,40,40);
    RadioGroup g = new RadioGroup(this);
    RadioButton m = new RadioButton(this); m.setText("Man (char_M)"); m.setId(1); m.setChecked(true);
    RadioButton w = new RadioButton(this); w.setText("Woman (char_W)"); w.setId(2);
    g.addView(m); g.addView(w);
    g.setOnCheckedChangeListener((grp, id) -> selected = (id == 2) ? "W" : "M");
    Button play = new Button(this); play.setText("PLAY");
    play.setOnClickListener(v -> {
      Intent i = new Intent(this, GameActivity.class);
      i.putExtra("command_line_params", new String[]{"--main-pack", "game.pck", "--", "--char=" + selected, "--session=demo-session-1"});
      startActivity(i);
    });
    Button shop = new Button(this); shop.setText("SHOP (3D wardrobe)");
    shop.setOnClickListener(v -> {
      Intent i = new Intent(this, GameActivity.class);
      i.putExtra("command_line_params", new String[]{"--main-pack", "game.pck", "--", "--char=" + selected, "--mode=wardrobe", "--session=demo-session-1"});
      startActivity(i);
    });
    Button pg = new Button(this); pg.setText("PLAYGROUND (man + woman, controls)");
    pg.setOnClickListener(v -> {
      Intent i = new Intent(this, GameActivity.class);
      i.putExtra("command_line_params", new String[]{"--main-pack", "game.pck", "--", "--mode=playground", "--session=demo-session-1"});
      startActivity(i);
    });
    root.addView(t); root.addView(pg); root.addView(g); root.addView(play); root.addView(shop);
    setContentView(root);
  }
}

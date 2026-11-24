package com.aftermove.game;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;

public class MenuActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_menu);
        final RadioGroup diff = findViewById(R.id.difficulty);
        findViewById(R.id.btn_vs_computer).setOnClickListener(v -> {
            int id = diff.getCheckedRadioButtonId();
            int level = id == R.id.diff_easy ? 1 : (id == R.id.diff_hard ? 3 : 2);
            start(false, level);
        });
        findViewById(R.id.btn_two_players).setOnClickListener(v -> start(true, 0));
        findViewById(R.id.btn_continue).setOnClickListener(v ->
                startActivity(new Intent(this, GameActivity.class).putExtra(GameActivity.EXTRA_RESUME, true)));
        findViewById(R.id.btn_rules).setOnClickListener(v -> showRules(this));
    }

    @Override protected void onResume() {
        super.onResume();
        findViewById(R.id.btn_continue).setVisibility(GameActivity.hasSaved(this) ? View.VISIBLE : View.GONE);
    }

    private void start(boolean twoPlayers, int level) {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EXTRA_TWO_PLAYERS, twoPlayers);
        i.putExtra(GameActivity.EXTRA_LEVEL, level);
        startActivity(i);
    }

    static void showRules(Activity a) {
        if (Overlay.isShowing(a)) return;
        Overlay.show(a, a.getString(R.string.rules_title), a.getString(R.string.rules_body), R.string.close, null, 0, null);
    }
}

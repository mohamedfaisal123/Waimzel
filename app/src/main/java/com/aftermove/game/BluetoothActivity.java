package com.aftermove.game;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.aftermove.game.net.BluetoothTransport;
import java.util.Set;

/**
 * Host or join a two-phone AFTERMOVE match over Bluetooth Classic. UNVERIFIED ON REAL DEVICES: needs two paired phones to test.
 * Asks for the BLUETOOTH_CONNECT permission on Android 12+. Connecting runs off the main thread.
 */
public class BluetoothActivity extends BaseActivity implements Ui.Themed {
    private LinearLayout list;
    private TextView status;
    private boolean wantHost, roomMode;
    private android.widget.EditText nameBox;
    private volatile boolean busy;
    private static final int REQ = 7;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Look.apply(Points.skin(this));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView title = new TextView(this);
        title.setText(R.string.bt_title); title.setTextColor(0xFFFFE27A); title.setTextSize(24); title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView hint = new TextView(this);
        hint.setText(R.string.bt_hint); hint.setTextColor(0xFFD6D0F5); hint.setTextSize(14); hint.setPadding(0, dp(10), 0, dp(10));
        root.addView(hint);
        nameBox = new android.widget.EditText(this); nameBox.setText("Player".equals(Points.playerName(this)) ? getString(R.string.player_default) : Points.playerName(this)); nameBox.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); nameBox.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); nameBox.setTextColor(0xFFFFFFFF); nameBox.setSingleLine(true);
        nameBox.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16)});
        nameBox.setBackground(Wz.panel(this, 0xCC0C1446, 0xFF6A5BD8, 14)); nameBox.setPadding(dp(12), 0, dp(12), 0); root.addView(nameBox, new LinearLayout.LayoutParams(-1, dp(52)));
        LinearLayout row = new LinearLayout(this);
        row.addView(button(R.string.bt_host, v -> start(true)), mg(new LinearLayout.LayoutParams(0, dp(64), 1f)));
        row.addView(button(R.string.bt_join, v -> start(false)), mg(new LinearLayout.LayoutParams(0, dp(64), 1f)));
        root.addView(row);
        final ImageButton roomBtn = new ImageButton(this); roomBtn.setImageResource(R.drawable.ic_mic); roomBtn.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF)); roomBtn.setContentDescription(getString(R.string.room_title));
        roomBtn.setBackground(Wz.pbtn(this)); roomBtn.setAlpha(.45f);
        roomBtn.setOnClickListener(v -> { roomMode = !roomMode; roomBtn.setAlpha(roomMode ? 1f : .45f); });
        root.addView(roomBtn, mg(new LinearLayout.LayoutParams(-1, dp(48))));
        root.addView(button(R.string.bt_settings, v -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))), mg(new LinearLayout.LayoutParams(-1, dp(48))));
        status = new TextView(this);
        status.setTextColor(0xFFFFE27A); status.setTextSize(16); status.setPadding(0, dp(12), 0, dp(8));
        root.addView(status);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);
        setContentView(Wz.castle(this, root));
    }

    private LinearLayout.LayoutParams mg(LinearLayout.LayoutParams p) { p.setMargins(dp(3), dp(4), dp(3), dp(4)); return p; }

    private Button button(int label, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(label); x.setAllCaps(false); x.setTextColor(0xFFFFFFFF); x.setBackground(Wz.pbtn(this));
        x.setOnClickListener(l);
        return x;
    }

    private boolean hasPermission() {
        return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private void start(boolean host) {
        if (busy) return;
        { String nm = nameBox.getText().toString().trim(); Points.setPlayerName(this, nm.isEmpty() || nm.equals(getString(R.string.player_default)) ? "Player" : nm); }
        wantHost = host;
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) { status.setText(R.string.bt_none); return; }
        if (!hasPermission()) { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQ); return; }
        go(a);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) start(wantHost);
        else status.setText(R.string.bt_none);
    }

    @android.annotation.SuppressLint("MissingPermission")
    private void go(final BluetoothAdapter a) {
        list.removeAllViews();
        if (wantHost) {
            status.setText(R.string.bt_waiting); busy = true;
            new Thread(() -> {
                try { open(BluetoothTransport.accept(a, 60000), true); }
                catch (java.io.IOException e) { runOnUiThread(() -> { busy = false; status.setText(R.string.bt_failed); }); }
            }).start();
        } else {
            Set<BluetoothDevice> paired = a.getBondedDevices();
            for (final BluetoothDevice d : paired) {
                Button x = button(0, null);
                x.setText(d.getName() == null ? d.getAddress() : d.getName());
                x.setOnClickListener(v -> {
                    if (busy) return;
                    busy = true; status.setText(R.string.bt_waiting);
                    new Thread(() -> {
                        try { open(BluetoothTransport.connect(a, d), false); }
                        catch (java.io.IOException e) { runOnUiThread(() -> { busy = false; status.setText(R.string.bt_failed); }); }
                    }).start();
                });
                list.addView(x, new LinearLayout.LayoutParams(-1, dp(52)));
            }
        }
    }

    private void open(BluetoothTransport t, boolean host) {
        if (roomMode) {
            runOnUiThread(() -> {
                busy = false;
                RoomActivity.pendingHost = host; RoomActivity.pendingName = Points.playerName(this);
                if (host) { RoomActivity.pendingHostLinks.clear(); RoomActivity.pendingHostLinks.add(t); startMoreGuests(); } else RoomActivity.pendingGuest = t;
                startActivity(new Intent(this, RoomActivity.class));
                finish();
            });
            return;
        }
        runOnUiThread(() -> {
            busy = false;
            NetInkActivity.pendingTransport = t; NetInkActivity.pendingHost = host;
            startActivity(new Intent(this, NetInkActivity.class));
            finish();
        });
    }

    /** Room host: keep accepting up to two more phones in the background; each link is handed to the room screen. UNVERIFIED on devices. */
    @android.annotation.SuppressLint("MissingPermission")
    private void startMoreGuests() {
        final BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        new Thread(() -> {
            for (int i = 0; i < 2; i++) {
                try {
                    final BluetoothTransport t = BluetoothTransport.accept(a, 120000);
                    RoomActivity.addLater(t);
                } catch (java.io.IOException e) { return; }
            }
        }, "room-accept").start();
    }
}

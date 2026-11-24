package com.aftermove.game.net;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Bluetooth Classic RFCOMM link. NOT VERIFIED ON ANY DEVICE: it compiles and the protocol above it is tested with FakeTransport only.
 * The caller must already hold the runtime permissions (BLUETOOTH_CONNECT on API 31+, and the user must have paired the phones).
 */
@SuppressLint("MissingPermission")
public final class BluetoothTransport implements Transport {
    public static final UUID SERVICE = UUID.fromString("7d1f6a3e-2b4c-4c6e-9a55-a5f0e0c0a1e1");
    private final BluetoothSocket socket;
    private final OutputStream out;
    private Listener listener;
    private volatile boolean open = true;

    private BluetoothTransport(BluetoothSocket s) throws IOException {
        socket = s; out = s.getOutputStream();
        Thread t = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while (open && (line = in.readLine()) != null) { Listener l = listener; if (l != null) l.onLine(line); }
            } catch (IOException ignored) { }
            open = false;
            Listener l = listener; if (l != null) l.onClosed();
        }, "bt-read");
        t.setDaemon(true); t.start();
    }

    /** Host side: blocks until a paired phone connects (call off the main thread). */
    public static BluetoothTransport accept(BluetoothAdapter a, int timeoutMs) throws IOException {
        BluetoothServerSocket ss = a.listenUsingRfcommWithServiceRecord("AFTERMOVE", SERVICE);
        try { return new BluetoothTransport(ss.accept(timeoutMs)); } finally { ss.close(); }
    }

    /** Guest side: connects to a paired host device (call off the main thread). */
    public static BluetoothTransport connect(BluetoothAdapter a, BluetoothDevice d) throws IOException {
        a.cancelDiscovery();
        BluetoothSocket s = d.createRfcommSocketToServiceRecord(SERVICE);
        s.connect();
        return new BluetoothTransport(s);
    }

    @Override public void setListener(Listener l) { listener = l; }
    @Override public synchronized void send(String line) {
        if (!open) return;
        try { out.write((line.replace('\n', ' ') + "\n").getBytes(StandardCharsets.UTF_8)); out.flush(); } catch (IOException e) { close(); }
    }
    @Override public void close() { open = false; try { socket.close(); } catch (IOException ignored) { } }
    @Override public boolean isOpen() { return open; }
}

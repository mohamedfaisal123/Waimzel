package com.aftermove.game.net;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * Host side of a room for 2 to 4 phones (the host is seat 0; guests get seats 1..3). Pure Java over {@link Transport}.
 * The host is the only relay: it keeps the lobby (names), the chat, the game action relay and the voice routing table.
 * Voice rules are enforced HERE, not on the guests: a frame is delivered only to players the sender chose (one seat or all)
 * who also have their sound on. The host phone itself always receives every frame it routes (it is the relay): say so to players.
 * Not verified on real Bluetooth. Wire lines (guest to host): J|name  C|text  V|target(-1 all, -2 nobody, n seat)  S|0or1  A|payload  F|base64voice
 * Host to guests: W|seat  L|seat:name;...  T|seat|text  B|seat|payload  Y|bits (ready per seat)  G|game|param  F|seat|base64voice  X (room full or bad hello)
 */
public final class RoomHub {
    public static final int MAX_SEATS = 4, MAX_NAME = 16, MAX_CHAT = 200, CHAT_GAP_MS = 400;
    public static final int TO_ALL = -1, TO_NOBODY = -2;

    public interface Clock { long now(); }
    public interface Events {
        void onLobby(String[] names);                 // index = seat, null = empty
        void onChat(int seat, String name, String text);
        void onGuestAction(int seat, String payload);
        void onVoice(int fromSeat, byte[] frame);     // frames that reach the host phone
        void onGuestLeft(int seat);
        default void onHostReady(boolean[] ready) { }
    }

    /** A seat started one of the dance routines (0..DANCES-1). Cosmetic only, never touches rules or currency. */
    public interface DanceListener { void onDance(int seat, int dance); }
    public static final int DANCES = 5, DANCE_GAP_MS = 2500;
    private DanceListener danceListener; private final long[] lastDance = new long[MAX_SEATS];
    public void setDanceListener(DanceListener d) { danceListener = d; }
    /** The host's own dance. Same limits as a guest's. */
    public void dance(int idx) { danceFrom(0, idx); }
    private void danceFrom(int seat, int idx) {
        if (idx < 0 || idx >= DANCES) return;
        long now = clock.now();
        if (lastDance[seat] != 0 && now - lastDance[seat] < DANCE_GAP_MS) return;   // rate limit per seat
        lastDance[seat] = now;
        sendAll("E|" + seat + "|" + idx);
        if (danceListener != null) danceListener.onDance(seat, idx);
    }

    public interface ActionListener { void onAction(int seat, String payload); }
    private Events ev; private final Clock clock; private final int seatLimit;
    private final Transport[] links = new Transport[MAX_SEATS];
    private final String[] names = new String[MAX_SEATS];
    private final int[] micTarget = {TO_NOBODY, TO_NOBODY, TO_NOBODY, TO_NOBODY};
    private final boolean[] soundOn = {true, true, true, true};
    private final long[] lastChat = new long[MAX_SEATS];
    private final boolean[] ready = new boolean[MAX_SEATS];
    private final int[] outfit = {1, 1, 1, 1};   // cosmetic claim sent by each phone, range-checked only (not proof of ownership)
    public static final int OUTFIT_MAX = 6;
    private final int[] level = {-1, -1, -1, -1};   // each phone's own claim of its level, range-checked only; used for rewards on that phone, never trusted for anything else
    public void setHostLevel(int l) { level[0] = cleanLevel(l); broadcastLobby(); }
    static int cleanLevel(int l) { return l >= 1 && l <= 99 ? l : -1; }
    public int[] levels() { int[] a = new int[seatLimit]; for (int i = 0; i < seatLimit; i++) a[i] = level[i]; return a; }
    private boolean started;
    public int rejectedGuests;
    private ActionListener actions;
    public void setHostOutfit(int o) { outfit[0] = cleanOutfit(o); broadcastLobby(); }
    static int cleanOutfit(int o) { return o >= 0 && o <= OUTFIT_MAX ? o : 1; }
    public int[] outfits() { int[] a = new int[seatLimit]; for (int i = 0; i < seatLimit; i++) a[i] = outfit[i]; return a; }
    public void setEvents(Events e) { ev = e; }
    public void setActionListener(ActionListener a) { actions = a; }
    public interface LeaveListener { void onLeave(int seat); }
    private LeaveListener leave;
    public void setLeaveListener(LeaveListener l) { leave = l; }

    public RoomHub(String hostName, int seatLimit, Events ev, Clock clock) {
        this.ev = ev; this.clock = clock; this.seatLimit = Math.max(2, Math.min(MAX_SEATS, seatLimit));
        names[0] = cleanName(hostName, 0);
    }

    static String cleanName(String n, int seat) {
        if (n == null) n = "";
        n = n.replaceAll("[\\p{Cntrl}|;:,]", "").trim();
        if (n.length() > MAX_NAME) n = n.substring(0, MAX_NAME);
        return n.isEmpty() ? "P" + (seat + 1) : n;
    }
    static String cleanText(String t) {
        if (t == null) return "";
        t = t.replaceAll("\\p{Cntrl}", " ").trim();
        return t.length() > MAX_CHAT ? t.substring(0, MAX_CHAT) : t;
    }

    /** A new link arrived (accepted Bluetooth connection). The seat is assigned when its "J|name" line arrives. */
    public void addLink(final Transport t) {
        final int[] seat = {-1};
        t.setListener(new Transport.Listener() {
            @Override public void onLine(String l) { onGuestLine(t, seat, l); }
            @Override public void onClosed() { if (seat[0] > 0 && links[seat[0]] == t) leave(seat[0]); }
        });
    }

    private void onGuestLine(Transport t, int[] seat, String line) {
        try {
            String[] p = line.split("\\|", 2);
            if (seat[0] < 0) {
                if (!p[0].equals("J") || started) { rejectedGuests++; t.send("X"); t.close(); return; }
                int free = -1;
                for (int i = 1; i < seatLimit; i++) if (links[i] == null) { free = i; break; }
                if (free < 0) { rejectedGuests++; t.send("X"); t.close(); return; }
                seat[0] = free; links[free] = t; String[] jp = (p.length > 1 ? p[1] : "").split("\\|", 3);
                names[free] = cleanName(jp[0], free);
                int oc = 1; try { if (jp.length > 1) oc = Integer.parseInt(jp[1].trim()); } catch (NumberFormatException e) { oc = 1; }
                outfit[free] = cleanOutfit(oc);
                int lv = -1; try { if (jp.length > 2) lv = Integer.parseInt(jp[2].trim()); } catch (NumberFormatException e) { lv = -1; }
                level[free] = cleanLevel(lv);
                micTarget[free] = TO_NOBODY; soundOn[free] = true; ready[free] = false;
                t.send("W|" + free);
                broadcastLobby(); broadcastReady();
                return;
            }
            int s = seat[0];
            switch (p[0]) {
                case "C": chatFrom(s, p.length > 1 ? p[1] : ""); break;
                case "V": { int v = Integer.parseInt(p[1]); micTarget[s] = (v == TO_ALL || v == TO_NOBODY || (v >= 0 && v < seatLimit && v != s)) ? v : TO_NOBODY; break; }
                case "R": if (!started) { ready[s] = p[1].equals("1"); broadcastReady(); } break;
                case "E": danceFrom(s, Integer.parseInt(p[1])); break;
                case "S": soundOn[s] = p[1].equals("1"); break;
                case "A": if (started) { String pl = p.length > 1 ? p[1] : ""; ev.onGuestAction(s, pl); if (actions != null) actions.onAction(s, pl); } break;
                case "F": routeVoice(s, java.util.Base64.getDecoder().decode(p[1])); break;
                default: break;
            }
        } catch (RuntimeException e) { /* a bad line from one guest is ignored */ }
    }

    // ---- host's own actions
    public void say(String text) { chatFrom(0, text); }
    public void setMic(int target) { micTarget[0] = (target == TO_ALL || target == TO_NOBODY || (target > 0 && target < seatLimit)) ? target : TO_NOBODY; }
    public void setReady(boolean on) { if (started) return; ready[0] = on; broadcastReady(); }
    /** True when at least two people are present and every present person has pressed ready. */
    public boolean allReady() { int n = 0; String[] nm = names(); for (int i = 0; i < seatLimit; i++) if (nm[i] != null) { n++; if (!ready[i]) return false; } return n >= 1; }
    public boolean[] ready() { boolean[] a = new boolean[seatLimit]; String[] nm = names(); for (int i = 0; i < seatLimit; i++) a[i] = nm[i] != null && ready[i]; return a; }
    private void broadcastReady() { StringBuilder sb = new StringBuilder("Y|"); boolean[] a = ready(); for (boolean b : a) sb.append(b ? '1' : '0'); sendAll(sb.toString()); ev.onHostReady(a); }
    public void setSound(boolean on) { soundOn[0] = on; }
    public void hostVoice(byte[] frame) { routeVoice(0, frame); }
    public void start(String game, String param) { started = true; sendAll("G|" + game + "|" + param); }
    public boolean started() { return started; }
    public void hostAction(String payload) { sendAll("B|0|" + payload); }
    public int seats() { int n = 0; for (int i = 0; i < seatLimit; i++) if (names[i] != null && (i == 0 || links[i] != null)) n++; return n; }
    public String[] names() { String[] a = new String[seatLimit]; for (int i = 0; i < seatLimit; i++) a[i] = i == 0 || links[i] != null ? names[i] : null; return a; }

    /** Relays an applied game action to everyone (host calls this after validating a guest action). */
    public void broadcastAction(int seat, String payload) { sendAll("B|" + seat + "|" + payload); }

    private void chatFrom(int seat, String text) {
        text = cleanText(text);
        if (text.isEmpty()) return;
        long now = clock.now();
        if (lastChat[seat] != 0 && now - lastChat[seat] < CHAT_GAP_MS) return;   // rate limit
        lastChat[seat] = now;
        sendAll("T|" + seat + "|" + text);
        ev.onChat(seat, names[seat], text);
    }

    private void routeVoice(int from, byte[] frame) {
        int target = micTarget[from];
        if (target == TO_NOBODY) return;
        String line = "F|" + from + "|" + java.util.Base64.getEncoder().encodeToString(frame);
        for (int r = 0; r < seatLimit; r++) {
            if (r == from || !soundOn[r] || !(target == TO_ALL || target == r)) continue;
            if (r == 0) ev.onVoice(from, frame);
            else if (links[r] != null) links[r].send(line);
        }
    }

    private void leave(int seat) {
        links[seat] = null; names[seat] = null; outfit[seat] = 1; micTarget[seat] = TO_NOBODY; ready[seat] = false;
        broadcastLobby(); broadcastReady(); ev.onGuestLeft(seat); if (leave != null) leave.onLeave(seat);
    }

    private void broadcastLobby() {
        StringBuilder sb = new StringBuilder("L|");
        for (int i = 0; i < seatLimit; i++) { String n = i == 0 || links[i] != null ? names[i] : null; sb.append(i).append(':').append(n == null ? "" : outfit[i] + ":" + n).append(';'); }
        sendAll(sb.toString());
        StringBuilder lv = new StringBuilder("N|"); for (int i = 0; i < seatLimit; i++) lv.append(i == 0 ? "" : ",").append(i == 0 || links[i] != null ? level[i] : -1);
        sendAll(lv.toString());
        ev.onLobby(names());
    }

    private void sendAll(String line) { for (int i = 1; i < seatLimit; i++) if (links[i] != null) links[i].send(line); }
}

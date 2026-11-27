package com.aftermove.game.net;

/** Guest side of a room: talks only to the host. See {@link RoomHub} for the lines. */
public final class RoomClient {
    public interface Events {
        void onSeat(int seat);
        void onLobby(String[] names);
        void onChat(int seat, String text);
        void onAction(int seat, String payload);
        void onGameStart(String game, String param);
        void onVoice(int fromSeat, byte[] frame);
        void onRejected();
        void onClosed();
        default void onGuestReady(boolean[] ready) { }
        default void onGuestOutfits(int[] outfits) { }
        default void onLevels(int[] levels) { }
    }
    public interface ActionListener { void onAction(int seat, String payload); }
    private final Transport t; private Events ev; private ActionListener actions;
    public void setEvents(Events e) { ev = e; }
    public void setActionListener(ActionListener a) { actions = a; }
    private Runnable closedListener;
    public void setClosedListener(Runnable c) { closedListener = c; }
    public int seat = -1;

    public RoomClient(Transport t, String name, Events ev) { this(t, name, 1, ev); }
    public RoomClient(Transport t, String name, int outfit, Events ev) { this(t, name, outfit, -1, ev); }
    public RoomClient(Transport t, String name, int outfit, int level, Events ev) {
        this.t = t; this.ev = ev;
        t.setListener(new Transport.Listener() {
            @Override public void onLine(String l) { handle(l); }
            @Override public void onClosed() { RoomClient.this.ev.onClosed(); if (closedListener != null) closedListener.run(); }
        });
        t.send("J|" + name.replace("|", "") + "|" + outfit + (level >= 1 ? "|" + level : ""));
    }
    public void say(String text) { t.send("C|" + text); }
    public void setMic(int target) { t.send("V|" + target); }
    public void setReady(boolean on) { t.send("R|" + (on ? 1 : 0)); }
    public void setSound(boolean on) { t.send("S|" + (on ? 1 : 0)); }
    public void sendVoice(byte[] frame) { t.send("F|" + java.util.Base64.getEncoder().encodeToString(frame)); }
    public interface DanceListener { void onDance(int seat, int dance); }
    private DanceListener danceListener;
    public void setDanceListener(DanceListener d) { danceListener = d; }
    /** Asks the host to show this dance for my seat. The host applies limits and relays it. */
    public void dance(int idx) { t.send("E|" + idx); }
    public void action(String payload) { t.send("A|" + payload); }
    public void close() { t.close(); }

    private void handle(String line) {
        try {
            String[] p = line.split("\\|", 3);
            switch (p[0]) {
                case "W": seat = Integer.parseInt(p[1]); ev.onSeat(seat); break;
                case "L": {
                    String body = line.substring(2);
                    String[] parts = body.split(";");
                    String[] names = new String[parts.length - 0]; int[] outs = new int[parts.length]; java.util.Arrays.fill(outs, 1);
                    int n = 0;
                    for (String s : parts) { if (s.isEmpty()) continue; int c = s.indexOf(':'); int i = Integer.parseInt(s.substring(0, c)); String nm = s.substring(c + 1);
                        int c2 = nm.indexOf(':');
                        if (c2 >= 0) { try { outs[i] = RoomHub.cleanOutfit(Integer.parseInt(nm.substring(0, c2))); } catch (NumberFormatException e) { outs[i] = 1; } nm = nm.substring(c2 + 1); }
                        names[i] = nm.isEmpty() ? null : nm; n++; }
                    ev.onLobby(names); ev.onGuestOutfits(outs); break;
                }
                case "N": { String[] a = line.substring(2).split(","); int[] lv = new int[a.length]; for (int i = 0; i < a.length; i++) lv[i] = Integer.parseInt(a[i].trim()); ev.onLevels(lv); break; }
                case "T": ev.onChat(Integer.parseInt(p[1]), p.length > 2 ? p[2] : ""); break;
                case "B": { int s = Integer.parseInt(p[1]); String pl = p.length > 2 ? p[2] : ""; ev.onAction(s, pl); if (actions != null) actions.onAction(s, pl); break; }
                case "E": { int sd = Integer.parseInt(p[1]), d = Integer.parseInt(p[2]); if (d >= 0 && d < RoomHub.DANCES && danceListener != null) danceListener.onDance(sd, d); break; }
                case "G": ev.onGameStart(p[1], p.length > 2 ? p[2] : ""); break;
                case "F": ev.onVoice(Integer.parseInt(p[1]), java.util.Base64.getDecoder().decode(p[2])); break;
                case "Y": { boolean[] r = new boolean[p[1].length()]; for (int i = 0; i < r.length; i++) r[i] = p[1].charAt(i) == '1'; ev.onGuestReady(r); break; }
                case "X": ev.onRejected(); break;
                default: break;
            }
        } catch (RuntimeException e) { /* ignore malformed line */ }
    }
}

package com.aftermove.game;

import java.io.FileWriter;
import java.util.List;
import java.util.Random;
import org.junit.Test;

/** Produces replay fixtures from the Android engine so the server's JS port of the rules can be checked move by move. Plain JVM, no device. */
public class WallWarFixtureTest {
    @Test public void writeFixture() throws Exception {
        StringBuilder sb = new StringBuilder("[");
        Random rng = new Random(20261126L);
        int n = 0;
        for (int players = 2; players <= 4; players++) for (int tpl = 0; tpl < InkGame.TEMPLATE_COUNT; tpl++) for (int rep = 0; rep < 4; rep++) {
            InkGame.State s = InkGame.newGame(players, tpl);
            StringBuilder acts = new StringBuilder();
            int guard = 0;
            while (s.winner < 0 && guard++ < 400) {
                int level = 1 + rng.nextInt(3);
                int a = InkGame.choose(s, level, rng);
                // sprinkle some random legal actions so odd positions (jumps, diagonals, many walls) show up
                if (rng.nextInt(4) == 0) { List<Integer> acts2 = InkGame.legalActions(s); if (!acts2.isEmpty()) a = acts2.get(rng.nextInt(acts2.size())); }
                if (acts.length() > 0) acts.append(',');
                acts.append(a);
                InkGame.place(s, a);
            }
            if (n++ > 0) sb.append(',');
            sb.append("{\"players\":").append(players).append(",\"template\":").append(tpl).append(",\"actions\":[").append(acts).append("],\"winner\":").append(s.winner).append(",\"placed\":").append(s.placed).append(",\"pos\":[");
            for (int i = 0; i < players; i++) sb.append(i > 0 ? "," : "").append('[').append(s.pos[i][0]).append(',').append(s.pos[i][1]).append(']');
            sb.append("],\"walls\":[");
            for (int i = 0; i < players; i++) sb.append(i > 0 ? "," : "").append(s.walls[i]);
            sb.append("]}");
        }
        sb.append(']');
        try (FileWriter w = new FileWriter(System.getProperty("ww.out", "/tmp/ww_fixture.json"))) { w.write(sb.toString()); }
    }
}

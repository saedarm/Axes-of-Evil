package com.saedarm.axesofevil;

import java.util.List;

/**
 * Should you call the killshot? Solved from your own throws.
 * Step 1: take where every logged throw landed compared to where you aimed, and drop that same scatter on the bull and on a killshot.
 * Step 2: work backwards from the last throw to find which choice wins the match more often from every score.
 */
public final class Policy {
    public static final int MIN_THROWS = 20, RECENT = 200;
    static final int SPAN = 81, CALLS = 5; // score gap -81..81, calls left 0..4

    public int samples;
    public final double[] bull = new double[9];
    public double kill, drop, evBull, evKill;
    private final double[][][] v = new double[League.THROWS + 1][CALLS][2 * SPAN + 1];
    private final double[][][] gain = new double[League.THROWS + 1][CALLS][2 * SPAN + 1];

    public Policy(List<League.Throw> log, double[] rival) {
        int from = Math.max(0, log.size() - RECENT);
        samples = log.size() - from;
        if (samples < MIN_THROWS) return;
        // spread each throw into a small 5x5 cloud so 20 throws don't look like 20 exact points
        double[] g = {-1.6, -0.8, 0, 0.8, 1.6}, gw = {.11, .24, .30, .24, .11};
        for (int n = from; n < log.size(); n++) {
            League.Throw t = log.get(n);
            if (!t.stuck()) { bull[0] += 1; drop += 1; continue; }
            for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) {
                double w = gw[i] * gw[j], y = t.dy() + g[i] * Axe.IN, z = t.dz() + g[j] * Axe.IN;
                bull[Axe.Board.score(Axe.Board.BULL_Y + y, z, false)] += w;
                if (Axe.Board.score(Axe.Board.KILL_Y + y, Axe.Board.KILL_Z + z, true) == 8) kill += w;
            }
        }
        for (int i = 0; i < 9; i++) { bull[i] /= samples; evBull += i * bull[i]; }
        kill /= samples; drop /= samples;
        evKill = 8 * kill;
        solve(rival);
    }

    public boolean ready() { return samples >= MIN_THROWS; }
    /** How often a called killshot has to land to beat just throwing at the bull, on points alone. */
    public double breakEven() { return evBull / 8; }

    private void solve(double[] rival) {
        for (int c = 0; c < CALLS; c++) for (int d = 0; d <= 2 * SPAN; d++) v[0][c][d] = d > SPAN ? 1 : d == SPAN ? 0.5 : 0;
        double[] after = new double[2 * SPAN + 1];
        for (int n = 1; n <= League.THROWS; n++) {
            double[][] w = new double[CALLS][]; // value right after your throw, before theirs
            for (int c = 0; c < CALLS; c++) {
                w[c] = new double[2 * SPAN + 1];
                for (int d = 0; d <= 2 * SPAN; d++) for (int s = 0; s < 9; s++) w[c][d] += rival[s] * v[n - 1][c][clamp(d - s)];
            }
            for (int c = 0; c < CALLS; c++) for (int d = 0; d <= 2 * SPAN; d++) {
                int bonus = n > 1 ? 1 : 0;
                double b = drop * w[Math.min(CALLS - 1, c + bonus)][d] + (bull[0] - drop) * w[c][d];
                for (int s = 1; s < 9; s++) b += bull[s] * w[c][clamp(d + s)];
                double k = -1;
                if (c > 0) k = kill * w[c - 1][clamp(d + 8)] + drop * w[Math.min(CALLS - 1, c - 1 + bonus)][d] + (1 - kill - drop) * w[c - 1][d];
                v[n][c][d] = Math.max(b, k);
                gain[n][c][d] = k < 0 ? Double.NaN : k - b;
            }
        }
    }
    private static int clamp(int d) { return Math.max(0, Math.min(2 * SPAN, d)); }

    /** Change in your chance of winning the match if you call it now. Above 0 = call it. NaN = no calls left. left = throws left including this one. */
    public double gain(int left, int calls, int lead) { return gain[left][Math.min(CALLS - 1, calls)][clamp(lead + SPAN)]; }
    public double winChance(int left, int calls, int lead) { return v[left][Math.min(CALLS - 1, calls)][clamp(lead + SPAN)]; }
}

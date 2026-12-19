package com.saedarm.axesofevil;

import java.util.List;

/** The League Night Card: what your throws say about where you should have been standing. */
public final class Card {
    public int throwsN, sticks, bulls, kills, killCalls, points;
    public double avgStance, cluster = Double.NaN, shouldStand = Double.NaN;
    public boolean two;

    /** How far to step back (or closer, if negative) going by the last few throws with the current grip. Assumes a normal axe. */
    public static double move(List<League.Throw> log) {
        if (log.isEmpty()) return Double.NaN;
        League.Throw last = log.get(log.size() - 1);
        double sum = 0; int n = 0;
        for (int i = log.size() - 1; i >= 0 && n < 3; i--) {
            League.Throw t = log.get(i);
            if (t.two() != last.two() || t.hit() == Axe.Hit.FLOOR || t.hit() == Axe.Hit.CEILING) continue;
            if (Math.abs(t.dist() - last.dist()) > 0.3) break; // you've moved since
            sum -= (t.tilt() - 0.1) / (2 * Math.PI) * Axe.feetPerTurn(t.two(), 1); n++;
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    public Card(List<League.Throw> log, double axeScale) {
        int n2 = 0;
        for (League.Throw t : log) if (t.two()) n2++;
        two = n2 * 2 > log.size(); // use whichever grip you threw more
        double perTurn = Axe.feetPerTurn(two, axeScale), sum = 0;
        int same = 0;
        double[] want = new double[log.size()];
        for (League.Throw t : log) {
            throwsN++; points += t.score();
            if (t.stuck()) sticks++;
            if (t.score() == 6) bulls++;
            if (t.called()) killCalls++;
            if (t.score() == 8) kills++;
            if (t.two() != two) continue;
            sum += t.dist();
            // how far you'd have to move for this exact throw to arrive square, ignoring throws that never reached the board
            if (t.hit() != Axe.Hit.FLOOR && t.hit() != Axe.Hit.CEILING) want[same++] = t.dist() - Axe.wrap(t.tilt()) / (2 * Math.PI) * perTurn;
        }
        int g = two ? n2 : log.size() - n2;
        avgStance = g == 0 ? 0 : sum / g;
        if (same > 0) { java.util.Arrays.sort(want, 0, same); shouldStand = want[same / 2]; }
        double best = 0;
        for (double d = League.STANCE_MIN; d <= League.STANCE_MAX; d += 0.05) { // busiest spot among the ones that stuck
            double k = 0;
            for (League.Throw t : log) if (t.stuck() && t.two() == two) { double u = (t.dist() - d) / 0.3; k += Math.exp(-u * u / 2); }
            if (k > best + 1e-9) { best = k; cluster = d; }
        }
    }
}

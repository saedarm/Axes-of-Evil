package com.saedarm.axesofevil;

import java.util.ArrayList;
import java.util.List;

/** A finished league night, small enough to keep. The night card is drawn from one of these, tonight's or an old one. */
public record Night(String date, String axe, double axeScale, String[] rivals, int[] yours, int[] theirs, boolean[] won,
                    double evBull, double evKill, List<League.Throw> log) {

    static Night of(League g, Policy p) {
        String[] names = new String[League.MATCHES];
        for (int i = 0; i < names.length; i++) names[i] = g.rivals[i].name();
        String date = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.US));
        return new Night(date, g.axeName, g.axeScale, names, g.yours.clone(), g.theirs.clone(), g.won.clone(), p.evBull, p.evKill, new ArrayList<>(g.log));
    }
    int wins() { int n = 0; for (boolean b : won) if (b) n++; return n; }

    String encode() {
        StringBuilder b = new StringBuilder(date + "|" + axe + "|" + (float) axeScale + "|" + (float) evBull + "|" + (float) evKill);
        for (int m = 0; m < rivals.length; m++) b.append('|').append(rivals[m]).append('~').append(yours[m]).append('~').append(theirs[m]).append('~').append(won[m] ? 1 : 0);
        for (League.Throw t : log) b.append('|').append(t.match()).append(',').append(t.num()).append(',').append((float) t.dist()).append(',').append(t.two() ? 1 : 0).append(',').append((float) t.phase())
                .append(',').append((float) t.tilt()).append(',').append(t.hit().ordinal()).append(',').append(t.score()).append(',').append(t.running()).append(',').append(t.called() ? 1 : 0);
        return b.toString();
    }
    /** null if it can't be read, so one bad save can't break the rest. */
    static Night decode(String s) {
        try {
            String[] p = s.split("\\|"); int n = League.MATCHES; String[] names = new String[n]; int[] y = new int[n], t = new int[n]; boolean[] w = new boolean[n];
            for (int m = 0; m < n; m++) { String[] c = p[5 + m].split("~"); names[m] = c[0]; y[m] = Integer.parseInt(c[1]); t[m] = Integer.parseInt(c[2]); w[m] = c[3].equals("1"); }
            List<League.Throw> log = new ArrayList<>();
            for (int i = 5 + n; i < p.length; i++) {
                String[] c = p[i].split(",");
                log.add(new League.Throw(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Double.parseDouble(c[2]), c[3].equals("1"), Double.parseDouble(c[4]), Double.parseDouble(c[5]),
                        Axe.Hit.values()[Integer.parseInt(c[6])], Integer.parseInt(c[7]), Integer.parseInt(c[8]), c[9].equals("1"), 0, 0, 0));
            }
            return log.isEmpty() ? null : new Night(p[0], p[1], Double.parseDouble(p[2]), names, y, t, w, Double.parseDouble(p[3]), Double.parseDouble(p[4]), log);
        } catch (RuntimeException e) { return null; }
    }
}

package com.saedarm.axesofevil;

import java.util.Locale;

/** Bots play hundreds of nights with no window and print how it went. */
public final class Sim {
    public static void main(String[] a) {
        Locale.setDefault(Locale.US);
        int runs = a.length > 0 ? Integer.parseInt(a[0]) : 300;
        System.out.printf("%d nights each%n%-46s %8s %7s %7s %7s %9s %8s%n", runs, "Bot", "pts/10", "stick%", "bull%", "match%", "8s/calls", "sweep%");
        row("Good, adjusts stance, water, no killshots", runs, 1.2, Bot.Stance.LEARN, Bot.Kill.NEVER, Bot.Drink.WATER);
        row("Good, never leaves the 12 ft line", runs, 1.2, Bot.Stance.LINE, Bot.Kill.NEVER, Bot.Drink.WATER);
        row("Good, adjusts stance, three beers", runs, 1.2, Bot.Stance.LEARN, Bot.Kill.NEVER, Bot.Drink.BEER);
        row("Good, adjusts stance, one beer before match 3", runs, 1.2, Bot.Stance.LEARN, Bot.Kill.NEVER, Bot.Drink.ONE);
        row("Good, calls every killshot", runs, 1.2, Bot.Stance.LEARN, Bot.Kill.ALWAYS, Bot.Drink.WATER);
        row("Good, calls when the solver says to", runs, 1.2, Bot.Stance.LEARN, Bot.Kill.SOLVER, Bot.Drink.WATER);
        row("Average, adjusts stance, no killshots", runs, 2.2, Bot.Stance.LEARN, Bot.Kill.NEVER, Bot.Drink.WATER);
        row("Average, calls every killshot", runs, 2.2, Bot.Stance.LEARN, Bot.Kill.ALWAYS, Bot.Drink.WATER);
        row("Average, calls when the solver says to", runs, 2.2, Bot.Stance.LEARN, Bot.Kill.SOLVER, Bot.Drink.WATER);
        row("First-timer, stays on the line", runs, 3.5, Bot.Stance.LINE, Bot.Kill.NEVER, Bot.Drink.WATER);
    }

    static void row(String name, int runs, double spread, Bot.Stance st, Bot.Kill k, Bot.Drink d) {
        int pts = 0, n = 0, stick = 0, bull = 0, wins = 0, kills = 0, calls = 0, sweeps = 0;
        java.util.List<League.Throw> history = new java.util.ArrayList<>();
        for (int r = 0; r < runs; r++) {
            League g = new League(1000 + r);
            Bot b = new Bot(r, spread, st, k, d);
            b.history = history; // carries from night to night, like your saved log does
            League.Input in = new League.Input();
            while (g.phase != League.Phase.CARD) { b.think(g, in); g.tick(in); g.events.clear(); if (g.clock > 3600) throw new IllegalStateException("night never ended, seed " + g.seed); }
            Card c = new Card(g.log, g.axeScale);
            n += c.throwsN; stick += c.sticks; bull += c.bulls; kills += c.kills; calls += c.killCalls;
            for (int m = 0; m < League.MATCHES; m++) pts += g.yours[m];
            wins += g.wins(); if (g.wins() == League.MATCHES) sweeps++;
        }
        System.out.printf("%-46s %8.1f %6.0f%% %6.0f%% %6.0f%% %4.1f/%-4.1f %7.0f%%%n", name, pts / (double) (runs * League.MATCHES), 100.0 * stick / n,
                100.0 * bull / n, 100.0 * wins / (runs * League.MATCHES), kills / (double) runs, calls / (double) runs, 100.0 * sweeps / runs);
    }
}

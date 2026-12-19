package com.saedarm.axesofevil;

import java.util.Random;

/** Plays a night by filling in the same Input a person does. */
public final class Bot {
    public enum Stance { LINE, LEARN }       // LINE never leaves 12 ft, LEARN moves after reading the last rotation
    public enum Kill { NEVER, ALWAYS, SOLVER }
    public enum Drink { WATER, BEER, ONE }        // ONE saves a single beer for the last match

    private final Random rnd;
    private final double spread;             // release error in degrees
    private final Stance stance; private final Kill kill; private final Drink drink;
    private double target = 12, goal = Double.NaN, lead;
    private int seen;
    private boolean decided;
    private Policy policy; private int policyMatch = -1;
    public java.util.List<League.Throw> history = new java.util.ArrayList<>();

    public Bot(long seed, double spread, Stance stance, Kill kill, Drink drink) {
        rnd = new Random(seed); this.spread = spread; this.stance = stance; this.kill = kill; this.drink = drink;
    }

    public void think(League g, League.Input in) {
        in.move = 0;
        if (g.log.size() > seen) { // read the last throw
            League.Throw t = g.log.get(seen++);
            history.add(t);
            if (t.hit() != Axe.Hit.FLOOR && t.hit() != Axe.Hit.CEILING) {
                if (stance == Stance.LEARN) target -= 0.5 * (t.tilt() - 0.1) / (2 * Math.PI) * Axe.feetPerTurn(t.two(), 1);
                lead += 0.25 * Math.toDegrees(Math.atan2(-t.dy(), g.dist * Axe.FT)); // landing low? let go sooner
            }
        }
        switch (g.phase) {
            case BAR -> in.presses |= drink == Drink.BEER || (drink == Drink.ONE && g.match == League.MATCHES - 1) ? League.BEER : League.WATER;
            case READY -> {
                in.hold = false;
                double off = target - g.dist;
                if (Math.abs(off) > 0.03) { in.move = Math.signum(off) * Math.min(1, Math.abs(off) * 8); return; }
                if (!decided) {
                    decided = true;
                    boolean call = g.calls > 0 && g.sudden == 0 && switch (kill) { case NEVER -> false; case ALWAYS -> true; case SOLVER -> solver(g); };
                    if (call) { in.presses |= League.CALL; }
                    boolean k = call || g.sudden > 0;
                    in.aimY = k ? Axe.Board.KILL_Y : Axe.Board.BULL_Y; in.aimZ = k ? Axe.Board.KILL_Z : 0;
                    // a person times it off the marker, which uses the book axe, then corrects for what they've been seeing
                    goal = Math.toDegrees(Axe.angleFor(in.aimY, g.dist, g.two, 1)) + rnd.nextGaussian() * spread - lead;
                } else in.hold = true;
            }
            case SWING -> { if (g.arm >= goal) { in.hold = false; decided = false; } }
            case RESULT, SETTLE, THEIRS -> { in.hold = false; in.presses |= League.NEXT; }
            default -> { }
        }
    }

    private boolean solver(League g) {
        if (policyMatch != g.match) { policyMatch = g.match; policy = new Policy(history, g.rivalOdds()); }
        return policy.ready() && policy.gain(League.THROWS - g.num, g.calls, g.you - g.them) > 0;
    }
}

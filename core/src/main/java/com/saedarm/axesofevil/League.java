package com.saedarm.axesofevil;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A league night: three matches of ten throws. Plain Java, no libGDX, fixed tick.
 * Never draws or plays sound. When something happens it adds an Event and the screen reads it.
 */
public final class League {
    // ---- feel numbers ----
    public static final double DT = 1 / 240.0;          // fast tick, because release timing is the whole game
    public static final int MATCHES = 3, THROWS = 10;
    public static final double ARM_BACK = -100, ARM_END = 32; // swing arc in degrees, 0 = straight up
    public static final double ARM_RATE = 80;           // degrees a second. Slowed way down from a real arm so a person can time it
    public static final double STANCE_MIN = 6, STANCE_MAX = 24, WALK = 2.4; // feet, feet a second
    public static final double LATE_MAX = 5.0;          // degrees late with a completely dead arm
    public static final double TIRE_1H = 0.036, TIRE_2H = 0.028; // tiredness per throw, 0..1
    public static final double JITTER = 0.30, JITTER_BEER = 0.45, JITTER_TIRED = 1.8; // degrees of random release error, plus this much per beer, plus this much with a dead arm
    public static final double SWAY = 0.5 * Axe.IN, SWAY_BEER = 0.8 * Axe.IN;
    public static final double BEER_REST = 0.35, WATER_REST = 0.85; // tiredness is multiplied by this between matches
    public static final int KILL_CALLS = 2;             // WATL: two calls a match, plus one for every drop before throw ten
    public static final double SETTLE = 1.3;

    public static final int CALL = 1, GRIP = 2, NEXT = 4, BEER = 8, WATER = 16;

    /** One tick of control. The screen and the bot both fill this in. presses is cleared after each tick. */
    public static final class Input {
        public double move;          // -1 toward the board, +1 away
        public boolean hold;         // held = swinging, let go = release
        public double aimY = Axe.Board.BULL_Y, aimZ;
        public int presses;
    }

    public enum Phase { BAR, READY, SWING, FLIGHT, SETTLE, THEIRS, RESULT, CARD }
    public enum Ev { SWING, RELEASE, STICK, BOUNCE, BULL, KILLSHOT, KILL_MISS, CALLED, UNCALLED, NO_CALLS, GRIP, BEER, WATER, THEIR_STICK, THEIR_BOUNCE, SUDDEN, WIN, LOSE, NIGHT_OVER }
    public record Event(Ev type, int a, double x, double y, double z) {}

    /** Everything worth knowing about one of your throws. */
    public record Throw(int match, int num, double dist, boolean two, double phase, double tilt, Axe.Hit hit, int score, int running,
                        boolean called, double dy, double dz, double late) {
        public boolean stuck() { return hit == Axe.Hit.STICK; }
    }

    /** Someone to throw against. spread = release error in degrees, off = how many feet wrong they stand. */
    public record Rival(String name, String line, double spread, double off, double killRate) {}
    static final Rival[] CAST = {
        new Rival("Splinter Linda", "Brought her own axe. It has a name.", 2.3, 0.25, .05),
        new Rival("Big Doug", "Has never once asked where to stand.", 2.2, 0.60, .30),
        new Rival("Timber Tina", "Corporate team building got out of hand.", 2.8, 0.40, .10),
        new Rival("Dale With The Beard", "The beard is the whole strategy.", 1.9, 0.35, .10),
        new Rival("Hatchet Harriet", "Won this league in 2019. Will mention it.", 1.5, 0.15, .20),
        new Rival("Your Dentist", "Weirdly good at this.", 1.2, 0.10, .10),
    };
    static final String[] AXES = {"Old Reliable", "The Loaner", "Electrical Tape Handle", "Somebody's Camping Axe", "Number 7", "The Heavy One"};

    public final long seed;
    public final Random rnd;
    public final String axeName;
    /** Tonight's house axe turns a little faster or slower than the book says, so the right place to stand moves. */
    public final double axeScale;
    public final Rival[] rivals = new Rival[MATCHES];

    public Phase phase = Phase.BAR;
    public int match, num;                  // match 0..2, throw 0..9
    public int you, them, calls = KILL_CALLS, sudden;
    public final int[] yours = new int[MATCHES], theirs = new int[MATCHES];
    public final boolean[] won = new boolean[MATCHES];
    public double dist = 12;
    public boolean two, called;
    public double tired;
    public int beers;
    public double arm = ARM_BACK, lastRelease = Double.NaN, lastLate;
    public double aimY, aimZ;               // where the crosshair actually is, sway included
    public double t, clock;
    public final Axe axe = new Axe(), theirAxe = new Axe();
    public int theirScore;
    public boolean theirDone, theirCalled;
    public double theirDist = 12;
    private final double square;
    private boolean ready;
    private double yourMiss, throwAimY, throwAimZ, throwLate;
    public final List<Throw> log = new ArrayList<>();
    public final List<Event> events = new ArrayList<>();

    /** Practice: no rival, no tiredness, nothing counts. */
    public final boolean practice;
    public double swayScale = 1;

    public League(long seed) { this(seed, false); }
    public League(long seed, boolean practice) {
        this.seed = seed; this.practice = practice;
        if (practice) phase = Phase.READY;
        rnd = new Random(seed);
        axeName = AXES[rnd.nextInt(AXES.length)];
        axeScale = 0.90 + rnd.nextDouble() * 0.20;
        square = Axe.squareDistance(false, axeScale, 1.265); // only the rivals know this, they've thrown here before
        // easiest rival first, hardest last
        List<Rival> pool = new ArrayList<>(List.of(CAST));
        java.util.Collections.shuffle(pool, rnd);
        pool = new ArrayList<>(pool.subList(0, MATCHES));
        pool.sort((a, b) -> Double.compare(b.spread + b.off, a.spread + a.off));
        for (int i = 0; i < MATCHES; i++) rivals[i] = pool.get(i);
    }

    public Rival rival() { return rivals[Math.min(match, MATCHES - 1)]; }
    public int wins() { int n = 0; for (boolean b : won) if (b) n++; return n; }
    public double lateNow() { return LATE_MAX * tired * tired * (3 - 2 * tired); }
    public double jitterNow() { return (JITTER + JITTER_BEER * beers + JITTER_TIRED * tired * tired) * (two ? 0.8 : 1); }

    private void ev(Ev e, int a, double x, double y, double z) { events.add(new Event(e, a, x, y, z)); }

    public void tick(Input in) {
        clock += DT; t += DT;
        int p = in.presses; in.presses = 0;
        double s = (SWAY + SWAY_BEER * beers) * swayScale;
        aimY = in.aimY + s * (Math.sin(clock * 1.7) * .6 + Math.sin(clock * 2.9 + 1) * .4);
        aimZ = in.aimZ + s * (Math.sin(clock * 1.3 + 2) * .6 + Math.sin(clock * 2.3) * .4);
        switch (phase) {
            case BAR -> {
                if ((p & BEER) != 0) { tired *= BEER_REST; beers++; ev(Ev.BEER, beers, 0, 0, 0); startMatch(); }
                else if ((p & WATER) != 0) { tired *= WATER_REST; beers = Math.max(0, beers - 1); ev(Ev.WATER, beers, 0, 0, 0); startMatch(); }
            }
            case READY -> {
                dist = Math.max(STANCE_MIN, Math.min(STANCE_MAX, dist + in.move * WALK * DT));
                if ((p & GRIP) != 0) { two = !two; ev(Ev.GRIP, two ? 1 : 0, 0, 0, 0); }
                if (practice && (p & BEER) != 0) { beers++; ev(Ev.BEER, beers, 0, 0, 0); }
                if (practice && (p & WATER) != 0) { beers = Math.max(0, beers - 1); ev(Ev.WATER, beers, 0, 0, 0); }
                if ((p & CALL) != 0 && sudden == 0) {
                    if (called) { called = false; ev(Ev.UNCALLED, 0, 0, 0, 0); }
                    else if (calls > 0) { called = true; ev(Ev.CALLED, calls, 0, 0, 0); }
                    else ev(Ev.NO_CALLS, 0, 0, 0, 0);
                }
                if (!in.hold) ready = true; // a fresh press every time, so leaning on the button can't throw for you
                if (in.hold && ready && t > 0.15) { ready = false; go(Phase.SWING); arm = ARM_BACK; ev(Ev.SWING, 0, 0, 0, 0); }
            }
            case SWING -> {
                arm += ARM_RATE * DT;
                if (!in.hold || arm >= ARM_END) release();
            }
            case FLIGHT -> {
                for (int i = 0; i < Axe.SUB && axe.hit == Axe.Hit.NONE; i++) axe.step(Axe.STEP);
                if (axe.hit != Axe.Hit.NONE) landed();
            }
            case SETTLE -> { if (t > SETTLE || ((p & NEXT) != 0 && t > 0.3)) { if (practice) { called = false; calls = KILL_CALLS; go(Phase.READY); } else theirTurn(); } }
            case THEIRS -> {
                if (t > 0.7) for (int i = 0; i < Axe.SUB && theirAxe.hit == Axe.Hit.NONE; i++) theirAxe.step(Axe.STEP);
                if (theirAxe.hit != Axe.Hit.NONE && !theirDone) {
                    theirDone = true; t = 0.7;
                    theirScore = theirAxe.hit == Axe.Hit.STICK ? Axe.Board.score(theirAxe.bitY, theirAxe.bitZ, theirCalled) : 0;
                    them += theirScore;
                    ev(theirAxe.hit == Axe.Hit.STICK ? Ev.THEIR_STICK : Ev.THEIR_BOUNCE, theirScore, theirAxe.x, theirAxe.y, theirAxe.z);
                }
                if (theirDone && (t > 1.5 || ((p & NEXT) != 0 && t > 0.8))) nextThrow();
            }
            case RESULT -> { if ((p & NEXT) != 0 && t > 0.4) { match++; if (match >= MATCHES) { go(Phase.CARD); ev(Ev.NIGHT_OVER, wins(), 0, 0, 0); } else go(Phase.BAR); } }
            case CARD -> { }
        }
    }

    private void go(Phase p) { phase = p; t = 0; ready = false; }

    private void startMatch() {
        num = 0; you = them = 0; calls = KILL_CALLS; called = false; sudden = 0;
        go(Phase.READY);
    }

    private void release() {
        double want = arm;
        throwLate = lateNow() + rnd.nextGaussian() * jitterNow();
        lastLate = throwLate;
        double real = want + throwLate;
        lastRelease = real;
        throwAimY = aimY; throwAimZ = aimZ;
        axe.release(dist, Math.toRadians(real), two, axeScale, aimZ + rnd.nextGaussian() * (0.5 + 0.5 * beers) * Axe.IN, 1);
        go(Phase.FLIGHT);
        ev(Ev.RELEASE, 0, axe.x, axe.y, axe.z);
    }

    private void landed() {
        boolean stick = axe.hit == Axe.Hit.STICK;
        boolean kill = called || sudden > 0;
        int s = stick ? Axe.Board.score(axe.bitY, axe.bitZ, kill) : 0;
        boolean board = axe.hit != Axe.Hit.FLOOR && axe.hit != Axe.Hit.CEILING;
        yourMiss = stick ? Axe.Board.killGap(axe.bitY, axe.bitZ) : 99;
        you += s;
        if (sudden == 0) {
            if (called) calls--;
            if (!stick && num < THROWS - 1) calls++; // WATL: a drop earns an extra call
        }
        log.add(new Throw(match, num, dist, two, axe.phase, axe.tilt, axe.hit, s, you, kill,
                board ? axe.bitY - throwAimY : 9, board ? axe.bitZ - throwAimZ : 9, throwLate));
        if (!practice) tired = Math.min(1, tired + (two ? TIRE_2H : TIRE_1H));
        if (stick) ev(s == 8 ? Ev.KILLSHOT : kill ? Ev.KILL_MISS : s == 6 ? Ev.BULL : Ev.STICK, s, axe.x, axe.bitY, axe.bitZ);
        else ev(Ev.BOUNCE, axe.hit.ordinal(), axe.x, axe.y, axe.z);
        go(Phase.SETTLE);
    }

    private void theirTurn() {
        Rival r = rival();
        theirCalled = sudden > 0 || rnd.nextDouble() < r.killRate * 0.6;
        throwFor(r, rnd, theirCalled, theirAxe);
        theirScore = 0;
        theirDone = false;
        go(Phase.THEIRS);
    }

    /** A rival's throw uses exactly the same axe and the same physics as yours. */
    private void throwFor(Rival r, Random q, boolean kill, Axe a) {
        double d = square + r.off * (r.name.length() % 2 == 0 ? 1 : -1) + q.nextGaussian() * 0.25;
        double ay = kill ? Axe.Board.KILL_Y : Axe.Board.BULL_Y, az = kill ? Axe.Board.KILL_Z : 0;
        double ang = Math.toDegrees(Axe.angleFor(ay, d, false, axeScale)) + q.nextGaussian() * r.spread;
        a.release(d, Math.toRadians(ang), false, axeScale, az + q.nextGaussian() * r.spread * 1.1 * Axe.IN, 1);
        theirDist = d;
    }

    /** What this rival scores per throw, as chances of 0..8. The killshot solver uses it. Doesn't touch the night's dice. */
    public double[] rivalOdds() {
        double[] o = new double[9]; Axe a = new Axe(); Random q = new Random(seed + match);
        int n = 300;
        for (int i = 0; i < n; i++) {
            boolean k = q.nextDouble() < rival().killRate * 0.6;
            throwFor(rival(), q, k, a); a.fly();
            o[a.hit == Axe.Hit.STICK ? Axe.Board.score(a.bitY, a.bitZ, k) : 0] += 1.0 / n;
        }
        return o;
    }
    private void nextThrow() {
        called = false;
        if (sudden > 0) {
            int a = log.get(log.size() - 1).score(), b = theirScore;
            if (a != b) { finish(a > b); return; }
            if (sudden >= 3 && a == 0) { // WATL: from the third miss, measure. Closest axe wins.
                double tm = theirAxe.hit == Axe.Hit.STICK ? Axe.Board.killGap(theirAxe.bitY, theirAxe.bitZ) : 99;
                if (yourMiss != tm) { finish(yourMiss < tm); return; }
            }
            sudden++;
            go(Phase.READY);
            return;
        }
        num++;
        if (num < THROWS) { go(Phase.READY); return; }
        if (you == them) { sudden = 1; num = THROWS; ev(Ev.SUDDEN, 0, 0, 0, 0); go(Phase.READY); return; }
        finish(you > them);
    }

    private void finish(boolean w) {
        yours[match] = you; theirs[match] = them; won[match] = w;
        ev(w ? Ev.WIN : Ev.LOSE, match, 0, 0, 0);
        go(Phase.RESULT);
    }
}

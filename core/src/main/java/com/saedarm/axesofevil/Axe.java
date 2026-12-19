package com.saedarm.axesofevil;

/**
 * One axe in the air. Plain Java, no libGDX. Units are metres, seconds, radians.
 * x points at the board (board face is x = 0, you stand at negative x), y is up, z is right.
 *
 * The arm is a lever of length R turning at w, so the axe leaves with speed v = w * R and keeps spinning at w.
 * Throw harder and both go up together. That's why turns per FOOT barely changes with effort,
 * even though turns per SECOND does.
 *
 * theta is the tilt of the handle: 0 = head up with the blade facing the board, positive = head tipped toward the board.
 * phase is in turns counted from the top of the backswing (axe lying flat behind you), so
 * head-up at release is 0.25 and blade-first at the board is 1.25.
 */
public final class Axe {
    public static final double FT = 0.3048, IN = 0.0254, G = 9.81;

    // ---- feel numbers ----
    public static final double SPEED_1H = 8.2, SPEED_2H = 8.9;      // m/s at release
    public static final double LEVER_1H = 0.5475, LEVER_2H = 0.6205; // m, sets how far the axe travels per turn
    public static final double PIVOT_Y = 1.38, PIVOT_X = 0.15;      // where the arm turns, relative to your toes
    public static final double BITE_OVER = Math.toRadians(32);      // tipped further forward than this, the toe skids off
    public static final double CEILING = 12 * FT;
    public static final int SUB = 4;                                // physics steps per game tick
    public static final double STEP = League.DT / SUB;

    /** Axe outline as {along the handle, toward the blade} from the balance point. The first one to reach the board decides the throw. */
    static final double[][] PTS = {{.065, .10}, {-.035, .10}, {.03, -.05}, {-.015, -.05}, {.045, 0}, {-.30, 0}};
    static final int TOE = 0, HEEL = 1, POLL_A = 2, POLL_B = 3, EYE = 4, BUTT = 5;

    public enum Hit { NONE, STICK, HANDLE, TOE, POLL, FLOOR, CEILING }

    public double x, y, z, vx, vy, vz, theta, w;
    public double time;
    public Hit hit = Hit.NONE;
    /** Set at impact: turns since the top of the backswing, and the middle of the blade on the board. */
    public double phase, bitY, bitZ, tilt;

    public static double lever(boolean two, double axeScale) { return (two ? LEVER_2H : LEVER_1H) * axeScale; }
    /** Feet the axe travels for one full turn (flat throw). */
    public static double feetPerTurn(boolean two, double axeScale) { return 2 * Math.PI * lever(two, axeScale) / FT; }

    /**
     * Let go. arm is the arm angle in radians: 0 = straight up, negative = still behind you.
     * effort scales how hard you throw; the game always uses 1, the sweep uses it to show effort doesn't matter much.
     */
    public Axe release(double distFt, double arm, boolean two, double axeScale, double aimZ, double effort) {
        double r = lever(two, axeScale), v = (two ? SPEED_2H : SPEED_1H) * effort;
        w = v / r;
        x = -distFt * FT + PIVOT_X + r * Math.sin(arm);
        y = PIVOT_Y + r * Math.cos(arm);
        vx = v * Math.cos(arm);
        vy = -v * Math.sin(arm);
        z = two ? 0 : 0.22;
        vz = vx <= 0.01 ? 0 : (aimZ - z) * vx / -x;
        theta = arm;
        time = 0;
        hit = Hit.NONE;
        return this;
    }

    /** One small step. Semi-implicit Euler, spin is constant because nothing in the air slows it. */
    public void step(double dt) {
        if (hit != Hit.NONE) return;
        double sn = Math.sin(theta), cs = Math.cos(theta), ox = x + front(sn, cs);
        vy -= G * dt;
        x += vx * dt; y += vy * dt; z += vz * dt;
        theta += w * dt;
        time += dt;
        sn = Math.sin(theta); cs = Math.cos(theta);
        double nx = x + front(sn, cs);
        if (nx >= 0) {
            double back = nx > ox ? nx / (nx - ox) * dt : 0; // rewind to the moment of contact
            x -= vx * back; y -= vy * back; z -= vz * back; theta -= w * back;
            land();
        } else if (y < 0.35 && y + low(sn, cs) <= 0) { hit = Hit.FLOOR; phase = turns(); }
        else if (y > CEILING) { hit = Hit.CEILING; phase = turns(); }
        else if (vx <= 0.01 && time > 3) { hit = Hit.FLOOR; phase = turns(); }
    }

    public double turns() { return 0.25 + theta / (2 * Math.PI); }

    private void land() {
        phase = turns();
        int lead = lead();
        tilt = wrap(theta);
        double s = Math.sin(theta), c = Math.cos(theta);
        double mu = (PTS[TOE][0] + PTS[HEEL][0]) / 2, mb = PTS[TOE][1];
        bitY = y + mu * c - mb * s;
        bitZ = z;
        if (lead == BUTT) hit = Hit.HANDLE;
        else if (lead == POLL_A || lead == POLL_B) hit = Hit.POLL;
        else if (lead == EYE || tilt > BITE_OVER) hit = Hit.TOE;
        else hit = Hit.STICK;
    }

    private int lead() {
        double s = Math.sin(theta), c = Math.cos(theta); int b = 0;
        for (int i = 1; i < PTS.length; i++) if (PTS[i][0] * s + PTS[i][1] * c > PTS[b][0] * s + PTS[b][1] * c) b = i;
        return b;
    }
    private static double front(double s, double c) { double m = -9; for (double[] p : PTS) m = Math.max(m, p[0] * s + p[1] * c); return m; }
    private static double low(double s, double c) { double m = 9; for (double[] p : PTS) m = Math.min(m, p[0] * c - p[1] * s); return m; }

    static double wrap(double a) { a %= 2 * Math.PI; return a > Math.PI ? a - 2 * Math.PI : a < -Math.PI ? a + 2 * Math.PI : a; }

    /** Fly it to the end in one go. */
    public Axe fly() { while (hit == Hit.NONE) step(STEP); return this; }

    /** The arm angle that puts the middle of the blade at height aimY. Says nothing about whether it sticks. */
    public static double angleFor(double aimY, double distFt, boolean two, double axeScale) {
        Axe a = new Axe();
        double lo = Math.toRadians(-45), hi = Math.toRadians(30); // lo lands high, hi lands low
        for (int i = 0; i < 15; i++) {
            double mid = (lo + hi) / 2;
            a.release(distFt, mid, two, axeScale, 0, 1);
            while (a.hit == Hit.NONE) a.step(League.DT); // coarse steps are plenty here
            boolean high = a.hit == Hit.CEILING || (a.hit != Hit.FLOOR && a.bitY > aimY);
            if (high) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    /** The stance (feet) where a throw at the bull arrives dead square, near a whole number of turns. Physics truth: the game never tells you this. */
    public static double squareDistance(boolean two, double axeScale, double phase) {
        double lo = 3, hi = 26;
        Axe a = new Axe();
        for (int i = 0; i < 16; i++) {
            double mid = (lo + hi) / 2;
            a.release(mid, angleFor(Board.BULL_Y, mid, two, axeScale), two, axeScale, 0, 1).fly();
            if (a.phase < phase) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    /** The target. Classic 6/4/3/2/1 board with two killshots up top. Centre height and killshot height are WATL's. */
    public static final class Board {
        public static final double BULL_Y = 60 * IN, KILL_Y = 72 * IN, KILL_Z = 9.5 * IN, KILL_R = 0.75 * IN;
        public static final double[] R = {1.75 * IN, 5 * IN, 8.5 * IN, 12 * IN, 15.5 * IN};
        public static final int[] PTS = {6, 4, 3, 2, 1};
        /** Half of the blade length that's actually buried in the wood. Any part touching a zone scores it. */
        public static final double EDGE = 1.4 * IN;

        static double gap(double y, double z, double cy, double cz) {
            double dy = Math.max(0, Math.abs(y - cy) - EDGE);
            return Math.hypot(dy, z - cz);
        }
        /** A called throw is 8 or nothing. An uncalled one scores the rings even if it lands on a killshot. */
        public static int score(double y, double z, boolean called) {
            if (called) return killGap(y, z) <= KILL_R ? 8 : 0;
            double g = gap(y, z, BULL_Y, 0);
            for (int i = 0; i < R.length; i++) if (g < R[i]) return PTS[i];
            return 0;
        }
        public static double killGap(double y, double z) {
            return Math.min(gap(y, z, KILL_Y, KILL_Z), gap(y, z, KILL_Y, -KILL_Z));
        }
    }
}

package com.saedarm.axesofevil;

import com.badlogic.gdx.controllers.*;

/** Reads the gamepad once a frame and says what was pressed this frame. Any Xbox, PlayStation or Switch pad that the controller library knows. */
final class Pad {
    /** Set this to use a particular controller. Left null, it's whichever one is plugged in. */
    Controller use;
    boolean a, b, x, y, lb, rb, start, select, up, down, left, right, holdA; // this frame's presses, plus whether A (or RB) is held
    float aimX, aimY, walk;
    /** True while the pad was the last thing touched. */
    boolean active;
    private final boolean[] was = new boolean[8];
    private float repeat; private int dir;

    void poll(float dt) {
        a = b = x = y = lb = rb = start = select = up = down = left = right = holdA = false; aimX = aimY = walk = 0;
        Controller c = use;
        if (c == null) try { c = Controllers.getCurrent(); } catch (RuntimeException | LinkageError e) { return; } // no controller support on this machine
        if (c == null || !c.isConnected()) { active = false; return; }
        ControllerMapping m = c.getMapping();
        a = edge(0, c, m.buttonA); b = edge(1, c, m.buttonB); x = edge(2, c, m.buttonX); y = edge(3, c, m.buttonY);
        lb = edge(4, c, m.buttonL1); rb = edge(5, c, m.buttonR1); start = edge(6, c, m.buttonStart); select = edge(7, c, m.buttonBack);
        holdA = was[0] || was[5];
        float lx = axis(c, m.axisLeftX), ly = axis(c, m.axisLeftY), ry = axis(c, m.axisRightY);
        boolean du = held(c, m.buttonDpadUp), dd = held(c, m.buttonDpadDown), dl = held(c, m.buttonDpadLeft), dr = held(c, m.buttonDpadRight);
        aimX = lx * Math.abs(lx); aimY = -ly * Math.abs(ly); // squared, so small pushes are fine control
        walk = du ? -1 : dd ? 1 : ry;
        int now = du || ly < -.5f ? 1 : dd || ly > .5f ? 2 : dl || lx < -.5f ? 3 : dr || lx > .5f ? 4 : 0;
        boolean fire = now != 0 && now != dir; // first push, then repeats while held
        if (fire) repeat = .35f; else if (now != 0 && (repeat -= dt) <= 0) { fire = true; repeat = .09f; }
        dir = now; up = fire && now == 1; down = fire && now == 2; left = fire && now == 3; right = fire && now == 4;
        if (a || b || x || y || lb || rb || start || select || now != 0 || ry != 0) active = true;
    }
    private static boolean held(Controller c, int i) { return i >= 0 && c.getButton(i); }
    private boolean edge(int slot, Controller c, int i) { boolean h = held(c, i), e = h && !was[slot]; was[slot] = h; return e; }
    private static float axis(Controller c, int i) { float v = i < 0 ? 0 : c.getAxis(i); return Math.abs(v) < .18f ? 0 : Math.signum(v) * (Math.abs(v) - .18f) / .82f; }

    void rumble(int ms, float strength) {
        Controller c = use;
        if (!active) return;
        try { if (c == null) c = Controllers.getCurrent(); if (c != null && c.canVibrate()) c.startVibration(ms, strength); } catch (RuntimeException | LinkageError ignored) { }
    }
}

package com.saedarm.axesofevil;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.util.Locale;

/** Headless rotation-phase map: every stance against every release angle. Also feeds the in-game map. */
public final class Sweep {
    public static final double FROM = 6, TO = 24, STEP_FT = 0.1;
    public static final double ARM_FROM = -60, ARM_TO = 20, ARM_STEP = 0.5;

    public static final int OFF = 0, HANDLE = 1, POLL = 2, TOE = 3, STICK_OFF = 4, STICK = 5;

    public final int nd = (int) Math.round((TO - FROM) / STEP_FT) + 1, na = (int) Math.round((ARM_TO - ARM_FROM) / ARM_STEP) + 1;
    public final byte[][] cell = new byte[nd][na];
    public final float[] bullPhase = new float[nd];
    /** True where no release angle at all both sticks and scores. */
    public final boolean[] dead = new boolean[nd];

    public Sweep(boolean two, double axeScale) {
        Axe a = new Axe();
        for (int d = 0; d < nd; d++) {
            double ft = FROM + d * STEP_FT;
            dead[d] = true;
            for (int i = 0; i < na; i++) {
                a.release(ft, Math.toRadians(ARM_FROM + i * ARM_STEP), two, axeScale, 0, 1).fly();
                int c = OFF;
                if (a.hit != Axe.Hit.FLOOR && a.hit != Axe.Hit.CEILING) {
                    boolean rings = Axe.Board.score(a.bitY, 0, false) > 0;
                    if (a.hit == Axe.Hit.STICK) c = rings ? STICK : STICK_OFF;
                    else if (rings) c = a.hit == Axe.Hit.HANDLE ? HANDLE : a.hit == Axe.Hit.POLL ? POLL : TOE;
                }
                cell[d][i] = (byte) c;
                if (c == STICK) dead[d] = false;
            }
            bullPhase[d] = (float) a.release(ft, Axe.angleFor(Axe.Board.BULL_Y, ft, two, axeScale), two, axeScale, 0, 1).fly().phase;
        }
    }

    /** "6.0-10.9, 13.2-21.3" */
    public String ranges(boolean wantDead) {
        StringBuilder s = new StringBuilder();
        for (int d = 0; d < nd; ) {
            if (dead[d] != wantDead) { d++; continue; }
            int e = d; while (e + 1 < nd && dead[e + 1] == wantDead) e++;
            if (s.length() > 0) s.append(", ");
            s.append(String.format(Locale.US, "%.1f-%.1f", FROM + d * STEP_FT, FROM + e * STEP_FT));
            d = e + 1;
        }
        return s.length() == 0 ? "none" : s.toString();
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);
        Sweep[] s = {new Sweep(false, 1), new Sweep(true, 1)};
        String[] name = {"One hand", "Two hands"};
        for (int g = 0; g < 2; g++) {
            boolean two = g == 1;
            double w = (two ? Axe.SPEED_2H : Axe.SPEED_1H) / Axe.lever(two, 1) / (2 * Math.PI);
            System.out.printf("%n%s: %.2f turns a second, one turn every %.1f ft%n", name[g], w, Axe.feetPerTurn(two, 1));
            System.out.printf("  square at 1.25 turns: %.2f ft    square at 2.25 turns: %.2f ft%n", Axe.squareDistance(two, 1, 1.25), Axe.squareDistance(two, 1, 2.25));
            System.out.println("  distances that can stick and score (ft): " + s[g].ranges(false));
            System.out.println("  dead zones, no release timing works (ft): " + s[g].ranges(true));
        }
        System.out.println("\nEffort check, one hand from 12 ft at the bull:");
        for (double e : new double[]{0.9, 1.0, 1.15, 1.3}) {
            Axe a = new Axe(); double best = 9, phase = 0;
            for (double arm = -45; arm < 30; arm += 0.05) {
                a.release(12, Math.toRadians(arm), false, 1, 0, e).fly();
                if (a.hit == Axe.Hit.FLOOR || a.hit == Axe.Hit.CEILING) continue;
                double miss = Math.abs(a.bitY - Axe.Board.BULL_Y);
                if (miss < best) { best = miss; phase = a.phase; }
            }
            System.out.printf("  %3.0f%% effort: %.2f turns a second, arrives at phase %.3f%n", e * 100, Axe.SPEED_1H * e / Axe.LEVER_1H / (2 * Math.PI), phase);
        }
        try (PrintWriter p = new PrintWriter("phase-map.csv")) {
            p.println("grip,distance_ft,arm_deg,result,bull_phase,dead");
            String[] r = {"off", "handle", "poll", "toe", "stick_off_target", "stick"};
            for (int g = 0; g < 2; g++) for (int d = 0; d < s[g].nd; d++) for (int i = 0; i < s[g].na; i++)
                p.printf("%s,%.1f,%.1f,%s,%.3f,%b%n", g == 0 ? "one" : "two", FROM + d * STEP_FT, ARM_FROM + i * ARM_STEP, r[s[g].cell[d][i]], s[g].bullPhase[d], s[g].dead[d]);
        }
        javax.imageio.ImageIO.write(draw(s, name), "png", new File("phase-map.png"));
        System.out.println("\nWrote phase-map.csv and phase-map.png");
    }

    static final int[] RGB = {0x21160E, 0x6E4A2C, 0x57606B, 0x9A3B2E, 0x4E5E36, 0xA9CC6A};

    private static BufferedImage draw(Sweep[] s, String[] name) {
        int cw = 8, ch = 3, left = 130, top = 90, w = left + s[0].nd * cw + 50, ph = s[0].na * ch, gap = 130;
        BufferedImage im = new BufferedImage(w, top + 2 * ph + gap + 130, BufferedImage.TYPE_INT_RGB);
        Graphics2D q = im.createGraphics();
        q.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        q.setColor(new Color(0x1A120B)); q.fillRect(0, 0, w, im.getHeight());
        Font f = new Font(Font.SANS_SERIF, Font.PLAIN, 20), b = new Font(Font.SANS_SERIF, Font.BOLD, 26);
        for (int g = 0; g < 2; g++) {
            int oy = top + g * (ph + gap);
            q.setFont(b); q.setColor(new Color(0xF3E9DC));
            q.drawString(name[g] + ": which release sticks, by stance", left, oy - 20);
            for (int d = 0; d < s[g].nd; d++) for (int i = 0; i < s[g].na; i++) {
                q.setColor(new Color(RGB[s[g].cell[d][i]]));
                q.fillRect(left + d * cw, oy + i * ch, cw, ch);
            }
            q.setFont(f);
            for (int ft = (int) FROM; ft <= TO; ft += 2) {
                int px = left + (int) ((ft - FROM) / STEP_FT * cw) + cw / 2;
                q.setColor(new Color(0xB8A48E)); q.drawString(ft + " ft", px - 18, oy + ph + 26);
            }
            for (int deg = -60; deg <= 20; deg += 20)
                q.drawString(deg + "\u00b0", left - 56, oy + (int) ((deg - ARM_FROM) / ARM_STEP * ch) + 8);
        }
        String[] k = {"sticks and scores", "sticks outside the rings", "handle first", "back of the head first", "over-rotated, skids off", "floor, ceiling or off target"};
        int[] kc = {STICK, STICK_OFF, HANDLE, POLL, TOE, OFF};
        int x = left, y = im.getHeight() - 46;
        q.setFont(f);
        for (int i = 0; i < k.length; i++) {
            q.setColor(new Color(RGB[kc[i]])); q.fillRect(x, y - 16, 20, 20); q.setColor(new Color(0xB8A48E)); q.drawRect(x, y - 16, 20, 20);
            q.drawString(k[i], x + 28, y); x += q.getFontMetrics().stringWidth(k[i]) + 56;
        }
        q.drawString("Up the chart = let go earlier (arm angle, 0\u00b0 is straight up)", left, im.getHeight() - 12);
        return im;
    }
}

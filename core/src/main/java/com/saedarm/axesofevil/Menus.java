package com.saedarm.axesofevil;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.Align;

import static com.saedarm.axesofevil.Theme.*;

/** Draws every screen and the HUD, and turns clicks into calls on the game. Positions come from mockups/. */
final class Menus {
    private final AxesOfEvil a; private final Ui ui; private final Save save;
    int tab; int binding = -1; // which key is waiting to be set
    private int mapGrip; private Sweep[] maps;
    private int page; private Night lastCardOf; private Card lastCard;
    private float yourPop, theirPop; private int lastYou, lastThem;
    private final Color v = new Color();

    Menus(AxesOfEvil a) { this.a = a; ui = a.ui; save = a.save; }

    void draw(float dt) {
        String modal = a.modal == null ? null : a.modal.name();
        ui.sideways = modal != null || (a.screen == AxesOfEvil.Screen.PLAY && a.g.phase == League.Phase.BAR && !a.paused);
        ui.begin(modal != null ? modal : a.screen + (a.screen == AxesOfEvil.Screen.PLAY ? a.paused ? "paused" : a.g.phase.name() : a.screen == AxesOfEvil.Screen.SETTINGS ? "" + tab : ""), dt);
        ui.active = modal == null;
        switch (a.screen) { case TITLE -> title(); case SETTINGS -> settings(); case MAP -> map(); case HOW -> how(); case NIGHTS -> nights(); case PLAY -> play(dt); }
        if (modal != null) { ui.active = true; modal(); }
        ui.end();
    }

    // ---- menus ----
    private void title() {
        float x = ui.W - 704; ui.shade(ui.W * .38f, ui.W * .28f, 0, .88f); ui.rect(ui.W * .66f, 0, ui.W * .34f + 1, ui.H, BG, .88f);
        ui.text(F.A136, "AXES", x, 122, TEXT, Align.left); ui.text(F.A136, "OF EVIL", x, 274, TEXT, Align.left);
        if (ui.button("night", "League night", x, 456, 608, 88, Ui.Style.HERO)) a.first(a::startNight);
        if (ui.button("practice", "Practice lane", x, 552, 608, 60, Ui.Style.LIST)) a.first(a::startPractice);
        float y = 636;
        if (!save.past.isEmpty()) { if (ui.button("nights", "Past night cards", x, y, 608, 60, Ui.Style.LIST)) { page = 0; a.go(AxesOfEvil.Screen.NIGHTS); } y += 64; }
        if (ui.button("map", "Phase map", x, y, 608, 60, Ui.Style.LIST)) a.go(AxesOfEvil.Screen.MAP);
        if (ui.button("how", "How it works", x, y + 64, 608, 60, Ui.Style.LIST)) a.go(AxesOfEvil.Screen.HOW);
        if (ui.button("settings", "Settings", x, y + 128, 608, 60, Ui.Style.LIST)) a.go(AxesOfEvil.Screen.SETTINGS);
        if (ui.button("quit", "Quit", x, y + 208, 608, 60, Ui.Style.QUIET) || ui.back) a.ask(AxesOfEvil.Modal.QUIT);
        if (!save.past.isEmpty()) {
            Night n = save.past.get(0); if (lastCardOf != n) { lastCardOf = n; lastCard = new Card(n.log(), n.axeScale()); }
            ui.panel(96, ui.H - 216, 560, 152, .92f);
            ui.text(F.P24, "Last night out, " + n.date(), 128, ui.H - 188, MUTED, Align.left);
            ui.text(F.A44, n.wins() + " of 3 matches won", 128, ui.H - 154, TEXT, Align.left);
            ui.text(F.P24, Double.isNaN(lastCard.shouldStand) ? "Nothing reached the board." : String.format("You stood at %.1f ft. You belonged at %.1f.", lastCard.avgStance, lastCard.shouldStand), 128, ui.H - 96, MUTED, Align.left);
        }
        ui.prompts("Enter", "Select", "Esc", "Quit");
    }

    private void pause() {
        League g = a.g; ui.shade(0, ui.W * .4f, .97f, .85f); ui.shade(ui.W * .4f, ui.W * .6f, .85f, .5f);
        ui.text(F.A64, "PAUSED", 176, 134, TEXT, Align.left);
        ui.text(F.P26, g.practice ? "Practice lane" : g.sudden > 0 ? "Match " + (g.match + 1) + ", sudden death" : "Match " + (g.match + 1) + ", throw " + Math.min(10, g.num + 1) + " of 10", 176, 222, MUTED, Align.left);
        if (ui.button("resume", "Keep throwing", 176, 296, 560, 88, Ui.Style.HERO) || ui.back) { a.paused = false; a.sfx.play("ui_close"); }
        if (ui.button("map", "Phase map", 176, 392, 560, 64, Ui.Style.LIST)) a.go(AxesOfEvil.Screen.MAP);
        if (ui.button("settings", "Settings", 176, 464, 560, 64, Ui.Style.LIST)) a.go(AxesOfEvil.Screen.SETTINGS);
        if (ui.button("leave", g.practice ? "Leave practice" : "Leave league night", 176, 560, 560, 64, Ui.Style.QUIET)) { if (g.practice) a.toTitle(); else a.ask(AxesOfEvil.Modal.LEAVE); }
        float x = ui.W - 736; ui.panel(x, 120, 640, g.practice ? 224 : 424, .92f);
        float y = 164;
        if (!g.practice) {
            ui.text(F.P26, "You vs " + g.rival().name(), x + 40, y, MUTED, Align.left);
            ui.text(F.A88, "" + g.you, x + 40, 216, TEXT, Align.left); ui.text(F.A88, "- " + g.them, x + 64 + ui.width(F.A88, "" + g.you), 216, MUTED, Align.left);
            y = 336;
        }
        League.Throw t = g.log.isEmpty() ? null : g.log.get(g.log.size() - 1);
        ui.pair("Stance", String.format("%.1f ft", g.dist), x + 40, y, 560, TEXT);
        ui.pair("Last throw", t == null ? "None yet" : String.format("%.2f turns, %s", t.phase(), t.stuck() ? "stuck" : "bounced"), x + 40, y + 48, 560, t == null ? MUTED : t.stuck() ? SUCCESS : DANGER);
        if (!g.practice) ui.pair("Killshot calls left", "" + g.calls, x + 40, y + 96, 560, TEXT);
        ui.pair("Beers", "" + g.beers, x + 40, y + (g.practice ? 96 : 144), 560, TEXT);
        ui.prompts("Enter", "Select", "Esc", "Resume");
    }

    private static final String[] TABS = {"Game", "Video", "Audio", "Controls"}, ADVICE = {"Off", "After I call it", "Always"};
    private void settings() {
        ui.rect(0, 0, ui.W, ui.H, BG, .88f);
        ui.text(F.A64, "SETTINGS", 176, 86, TEXT, Align.left);
        int t = ui.tabs(TABS, tab, 176, 200);
        if (t != tab) { tab = t; binding = -1; save.flush(); return; }
        float x = 176, y = 296, w = ui.W - 800, h = tab == 3 ? 60 : 72;
        switch (tab) {
            case 0 -> {
                save.marker = ui.toggle("marker", "Release marker", save.marker, x, y, w, h);
                save.advice = Math.floorMod(save.advice + ui.row("advice", "Killshot advice", ADVICE[save.advice], x, y + h, w, h), 3);
                save.sideCam = ui.toggle("side", "Side camera during throws", save.sideCam, x, y + 2 * h, w, h);
                save.slow = ui.slider("slow", "Throw slow motion", save.slow, x, y + 3 * h, w, h);
                save.sway = ui.slider("sway", "Aim sway", save.sway, x, y + 4 * h, w, h);
                save.reduceMotion = ui.toggle("motion", "Reduce motion", save.reduceMotion, x, y + 5 * h, w, h);
                save.rumble = ui.toggle("rumble", "Gamepad vibration", save.rumble, x, y + 6 * h, w, h);
                y += 7 * h;
            }
            case 1 -> {
                boolean full = ui.toggle("full", "Fullscreen", save.fullscreen, x, y, w, h); if (full != save.fullscreen) a.fullscreen(full);
                boolean vs = ui.toggle("vsync", "VSync", save.vsync, x, y + h, w, h); if (vs != save.vsync) { save.vsync = vs; Gdx.graphics.setVSync(vs); }
                save.shake = ui.slider("shake", "Screen shake", save.shake, x, y + 2 * h, w, h);
                y += 3 * h;
            }
            case 2 -> {
                save.master = ui.slider("master", "Master volume", save.master, x, y, w, h);
                save.music = ui.slider("music", "Music", save.music, x, y + h, w, h);
                save.sound = ui.slider("sound", "Sound effects", save.sound, x, y + 2 * h, w, h);
                save.uiSound = ui.slider("uisound", "Menu sounds", save.uiSound, x, y + 3 * h, w, h);
                save.muteAway = ui.toggle("away", "Mute when I switch windows", save.muteAway, x, y + 4 * h, w, h);
                y += 5 * h;
            }
            default -> {
                for (int i = 0; i < Save.KEY_NAMES.length; i++) if (ui.row("key" + i, Save.KEY_NAMES[i], binding == i ? "Press a key" : Input.Keys.toString(save.keys[i]), x, y + i * h, w, h) != 0) binding = i;
                y += Save.KEY_NAMES.length * h;
            }
        }
        if (ui.button("reset", "Reset to defaults", x, y + 24, w, 64, Ui.Style.QUIET)) a.ask(AxesOfEvil.Modal.RESET);
        String[] tip = help(ui.focused());
        if (tip != null) {
            ui.panel(ui.W - 528, 296, 432, 264, .95f); ui.text(F.B32, tip[0], ui.W - 496, 332, TEXT, Align.left); ui.wrap(F.P24, tip[1], ui.W - 496, 388, 368, MUTED);
        }
        if (ui.back) { save.flush(); a.leaveScreen(); }
        ui.prompts("< >", "Change", "Q E", "Tabs", "Esc", "Back");
    }
    private static String[] help(String id) {
        if (id == null) return null;
        if (id.startsWith("key")) return new String[]{"Controls", "Pick one, then press the new key. The mouse always aims and throws, and right click always changes grip. Gamepad buttons are fixed."};
        return switch (id) {
            case "marker" -> new String[]{"Release marker", "Shows where to let go to hit the height you're aiming at. It assumes a normal axe. Tonight's isn't."};
            case "advice" -> new String[]{"Killshot advice", "Tells you whether calling it helps, based on your own throws. Starts after 20 of them."};
            case "side" -> new String[]{"Side camera", "Watch the axe turn from the side while it flies."};
            case "slow" -> new String[]{"Slow motion", "How much to slow the axe down in the air. It doesn't change the throw."};
            case "sway" -> new String[]{"Aim sway", "How much the crosshair drifts. Beer makes it worse. Turning this down makes the game easier."};
            case "motion" -> new String[]{"Reduce motion", "No screen shake, menu slides or side camera."};
            case "vsync" -> new String[]{"VSync", "Turning it off reads your release more often, which makes timing a little sharper."};
            case "away" -> new String[]{"Mute when away", "Goes quiet when another window is in front."};
            default -> null;
        };
    }

    private void modal() {
        ui.rect(0, 0, ui.W, ui.H, BG, .75f);
        String title, body, no, yes;
        boolean mid = a.modal == AxesOfEvil.Modal.LEAVE && a.g.phase != League.Phase.BAR && a.g.phase != League.Phase.RESULT;
        switch (a.modal) {
            case QUIT -> { title = "QUIT?"; body = "The bar will still be here."; no = "Stay"; yes = "Quit"; }
            case RESET -> { title = "RESET SETTINGS?"; body = "Every setting and key goes back to how it started. Your record and throws are kept."; no = "Keep mine"; yes = "Reset"; }
            default -> { title = "LEAVE LEAGUE NIGHT?"; body = mid ? "This match counts as a loss. Your throws still go in the log, so the killshot advice keeps them." : "The night ends here. Finished matches still count."; no = "Stay"; yes = mid ? "Leave and lose" : "Leave"; }
        }
        float x = ui.W / 2 - 384, y = ui.H / 2 - 180; ui.panel(x, y, 768, 328, 1);
        ui.text(F.A56, title, x + 48, y + 56, TEXT, Align.left); ui.wrap(F.P26, body, x + 48, y + 132, 672, MUTED);
        float yw = ui.width(F.B32, yes) + 64, nw = ui.width(F.P32, no) + 64;
        if (ui.button("no", no, x + 720 - yw - 24 - nw, y + 216, nw, 64, Ui.Style.SECOND) || ui.back) a.answer(false);
        else if (ui.button("yes", yes, x + 720 - yw, y + 216, yw, 64, Ui.Style.DANGER)) a.answer(true);
        ui.prompts("Enter", "Select", "Esc", no);
    }

    // ---- play ----
    private void play(float dt) {
        League g = a.g;
        if (a.paused) { pause(); return; }
        switch (g.phase) { case CARD -> card(); case BAR -> bar(); case RESULT -> result(); default -> hud(dt); }
    }

    private void bar() {
        League g = a.g; float x = ui.W / 2 - 560, y = ui.H - 560; ui.panel(x, y, 1120, 424, .94f);
        ui.text(F.A56, (g.match == 0 ? "FIRST UP: " : "NEXT: ") + g.rival().name().toUpperCase(), ui.W / 2, y + 44, TEXT, Align.center);
        ui.text(F.P26, g.rival().line(), ui.W / 2, y + 122, MUTED, Align.center);
        ui.text(F.P26, "House axe tonight: " + g.axeName + ". Nobody knows how it turns.", ui.W / 2, y + 162, MUTED, Align.center);
        if (ui.button("beer", "Beer", x + 48, y + 216, 496, 72, Ui.Style.HERO)) a.in.presses |= League.BEER;
        if (ui.button("water", "Water", x + 576, y + 216, 496, 72, Ui.Style.SECOND)) a.in.presses |= League.WATER;
        ui.text(F.P24, "Big rest for your arm, shakier hands", x + 296, y + 310, TEXT, Align.center); ui.text(F.P24, "Small rest, one beer wears off", x + 824, y + 310, TEXT, Align.center);
        ui.text(F.P24, String.format("Arm %.0f%% tired, %s", g.tired * 100, beers(g.beers)), ui.W / 2, y + 370, MUTED, Align.center);
        ui.prompts("Enter", "Order", "Esc", "Pause");
    }
    private static String beers(int n) { return n + (n == 1 ? " beer" : " beers"); }

    private void result() {
        League g = a.g; boolean w = g.won[g.match]; float x = ui.W / 2 - 420, y = ui.H / 2 - 200; ui.panel(x, y, 840, 392, .95f);
        ui.text(F.A56, w ? "YOU BEAT " + g.rival().name().toUpperCase() : g.rival().name().toUpperCase() + " WINS", ui.W / 2, y + 48, w ? ACCENT : DANGER, Align.center);
        ui.text(F.A136, g.you + " - " + g.them, ui.W / 2, y + 126, TEXT, Align.center);
        if (ui.button("next", g.match == League.MATCHES - 1 ? "See your night card" : "Back to the bar", x + 160, y + 280, 520, 72, Ui.Style.HERO)) a.in.presses |= League.NEXT;
        ui.prompts("Enter", "Continue");
    }

    private void hud(float dt) {
        League g = a.g; boolean aim = g.phase == League.Phase.READY || g.phase == League.Phase.SWING, kill = g.called || g.sudden > 0; float H = ui.H, W = ui.W;
        if (g.you != lastYou) { yourPop = g.you > lastYou ? 1 : 0; lastYou = g.you; } if (g.them != lastThem) { theirPop = g.them > lastThem ? 1 : 0; lastThem = g.them; }
        yourPop = Math.max(0, yourPop - dt * 3); theirPop = Math.max(0, theirPop - dt * 3);
        // score, or how practice is going
        if (g.practice) practicePanel();
        else {
            ui.panel(96, 64, 440, 184, .80f);
            ui.text(F.P24, "Match " + (g.match + 1), 124, 92, MUTED, Align.left); ui.text(F.P24, g.sudden > 0 ? "Sudden death" : "Throw " + Math.min(10, g.num + 1) + " of 10", 508, 92, g.sudden > 0 ? ACCENT : MUTED, Align.right);
            ui.text(F.A72, "" + g.you, 124, 130, v.set(TEXT).lerp(ACCENT, yourPop), Align.left); ui.text(F.A72, "" + g.them, 236, 130, v.set(MUTED).lerp(TEXT, theirPop), Align.left);
            ui.text(F.P24, "You", 124, 212, TEXT, Align.left); ui.text(F.P24, g.rival().name(), 236, 212, MUTED, Align.left);
            ui.text(F.P24, "Calls", 508, 140, TEXT, Align.right);
            ShapeRenderer s = ui.shapes(); for (int i = 0, n = Math.max(2, g.calls); i < n; i++) { ui.col(n - 1 - i < g.calls ? ACCENT : SECONDARY, 1); s.circle(498 - i * 26, H - 182, 8, 20); }
        }
        // swing arc: 0 is straight up, the board is to the right
        float cx = 316, cy = H - 190, r = 150; ui.panel(96, H - 404, 440, 340, .80f);
        double arm = g.phase == League.Phase.SWING ? g.arm : g.phase == League.Phase.READY ? League.ARM_BACK : g.lastRelease;
        for (double d = League.ARM_BACK; d < League.ARM_END; d += 2) arc(cx, cy, r - 9, d, 2.4, 18, d < arm && g.phase == League.Phase.SWING ? PRIMARY : SECONDARY, 1);
        if (aim && save.marker) arc(cx, cy, r - 16, a.marker() - 2, 4, 32, ACCENT, 1);
        if (!Double.isNaN(g.lastRelease)) arc(cx, cy, r - 30, g.lastRelease - .7, 1.4, 18, TEXT, .85f);
        ShapeRenderer s = ui.shapes(); double q = Math.toRadians(arm); ui.col(TEXT, 1); s.rectLine(cx, H - cy, cx + (float) Math.sin(q) * (r + 4), H - cy + (float) Math.cos(q) * (r + 4), 6); s.circle(cx, H - cy, 11, 24);
        ui.textMid(F.P24, "Arm", 128, H - 104, TEXT, Align.left); ui.round(192, H - 109, 210, 10, 5, BG, 1); if (g.tired > .04) ui.round(192, H - 109, 210 * (float) Math.min(1, g.tired), 10, 5, g.tired > .6 ? DANGER : g.tired > .3 ? ACCENT : SUCCESS, 1);
        ui.textMid(F.P24, beers(g.beers), 508, H - 104, MUTED, Align.right);
        // rotation dial: pivots on the end of the handle, so the head points into the green when the blade will bite
        boolean air = g.phase == League.Phase.FLIGHT; League.Throw t = g.log.isEmpty() ? null : g.log.get(g.log.size() - 1);
        if (air || t != null) {
            ui.panel(560, H - 404, 248, 340, .80f); float dx = 684, dy = H - 290; s = ui.shapes();
            ui.col(BG, 1); s.circle(dx, H - dy, 88, 48); ui.col(SUCCESS, .6f); s.arc(dx, H - dy, 88, 90 - 32, 32 + 20.7f, 20);
            float deg = (float) Math.toDegrees(air ? g.axe.theta : t.tilt()), z = 225, up = .30f * z;
            ui.axe(dx + MathUtils.sinDeg(deg) * up, dy - MathUtils.cosDeg(deg) * up, deg, z, 1);
            ui.text(F.B32, String.format("%.2f turns", air ? g.axe.turns() : t.phase()), dx, H - 172, air ? TEXT : t.stuck() ? SUCCESS : DANGER, Align.center);
            ui.text(F.P24, air ? "in the air" : "last throw", dx, H - 122, MUTED, Align.center);
        }
        String dist = String.format("%.1f ft", g.dist), grip = (g.two ? "Two hands, " : "One hand, ") + g.axeName; float pw = Math.max(ui.width(F.A72, dist), ui.width(F.P24, grip)) + 56;
        ui.panel(W - 96 - pw, H - 212, pw, 148, .80f); ui.text(F.A72, dist, W - 124, H - 184, TEXT, Align.right); ui.text(F.P24, grip, W - 124, H - 102, MUTED, Align.right);
        if (aim) {
            Vector3 c = a.crosshair(W, H); s = ui.shapes(); ui.col(kill ? ACCENT : TEXT, 1);
            for (int i = 0; i < 4; i++) { float ax = MathUtils.cosDeg(i * 90), ay = MathUtils.sinDeg(i * 90); s.rectLine(c.x + ax * 7, c.y + ay * 7, c.x + ax * 24, c.y + ay * 24, 3); }
            if (a.noteAge > 2.6f && g.log.size() < 3) ui.text(F.P24, keys(g.practice), (560 + 248 + W - 96 - pw) / 2, H - 92, TEXT, Align.center);
        }
        banner(aim, kill);
    }
    private String k(int i) { return Input.Keys.toString(save.keys[i]); }
    private String keys(boolean p) { if (a.pad.active) return "D-pad walk    X grip    Y call    hold A to swing" + (p ? "    Select new axe" : ""); return k(0) + "/" + k(1) + " walk    " + k(3) + " grip    " + k(4) + " call    hold to swing"; }

    private void practicePanel() {
        League g = a.g; ui.panel(96, 64, 440, 224, .80f); int n = Math.min(10, g.log.size()), stuck = 0;
        ui.text(F.P24, "Practice lane", 124, 92, MUTED, Align.left); ui.text(F.P24, "Doesn't count", 508, 92, MUTED, Align.right);
        for (int i = 0; i < n; i++) if (g.log.get(g.log.size() - 1 - i).stuck()) stuck++;
        ui.text(F.A44, n == 0 ? "Throw one" : stuck + " of last " + n + " stuck", 124, 132, TEXT, Align.left);
        for (int i = 0; i < n; i++) { League.Throw t = g.log.get(g.log.size() - n + i); ui.round(124 + i * 38, 192, 30, 10, 5, t.stuck() ? SUCCESS : DANGER, 1); }
        double m = Card.move(g.log);
        ui.text(F.P24, Double.isNaN(m) ? "I'll tell you where to stand" : Math.abs(m) < .2 ? "Stand right there" : String.format("Try %.1f ft %s", Math.abs(m), m > 0 ? "farther back" : "closer"), 124, 226, ACCENT, Align.left);
        ui.text(F.P24, a.pad.active ? "Select new axe" : k(7) + " new axe    " + k(5) + " beer    " + k(6) + " water", 124, 258, MUTED, Align.left);
    }

    /** One message at the top of the lane at a time. */
    private void banner(boolean aim, boolean kill) {
        League g = a.g; String big, small = ""; Color c;
        if (g.phase == League.Phase.THEIRS) {
            big = g.rival().name() + (g.theirDone ? g.theirAxe.hit == Axe.Hit.STICK ? ": " + g.theirScore : " bounced" : g.theirCalled ? " calls a killshot" : "");
            c = g.theirDone && g.theirScore >= 6 ? DANGER : TEXT;
        } else if (a.noteAge < 2.6f) { big = a.note; small = a.sub; c = a.noteColor; }
        else if (aim && kill) { big = g.sudden > 0 ? "Killshots only" : "Killshot called"; c = ACCENT; small = g.sudden > 0 ? "Hit a blue dot." : advice(); }
        else if (aim && save.advice == 2 && !advice().isEmpty()) { small = advice(); big = null; c = TEXT; }
        else return;
        float W = ui.W, mid = 560 + (W - 96 - 560) / 2, w = Math.max(big == null ? 0 : ui.width(F.A56, big.toUpperCase()), ui.width(F.P26, small)) + 80, h = big == null ? 56 : small.isEmpty() ? 92 : 136;
        ui.panel(mid - w / 2, 64, w, h, .88f);
        if (big != null) ui.text(F.A56, big.toUpperCase(), mid, 84, c, Align.center);
        if (!small.isEmpty()) ui.text(F.P26, small, mid, big == null ? 83 : 162, TEXT, Align.center);
    }
    private String advice() {
        double q = a.coach(); if (Double.isNaN(q) || save.advice == 0) return "";
        String odds = String.format("You land %.0f%%. You need %.0f%%. ", a.policy.kill * 100, a.policy.breakEven() * 100);
        return q > 0 ? String.format("Call it. That adds %.1f%% to your chance of winning.", q * 100) : a.g.called ? odds + "You're showing off." : odds + "Throw at the bull.";
    }
    private void arc(float cx, float cy, float r, double deg, double span, float len, Color c, float al) {
        ShapeRenderer s = ui.shapes(); ui.col(c, al); float y = ui.H - cy;
        for (double d = deg; d < deg + span - .01; d += 2) {
            double e = Math.min(deg + span, d + 2.01); float s0 = (float) Math.sin(Math.toRadians(d)), c0 = (float) Math.cos(Math.toRadians(d)), s1 = (float) Math.sin(Math.toRadians(e)), c1 = (float) Math.cos(Math.toRadians(e)), o = r + len;
            s.triangle(cx + s0 * r, y + c0 * r, cx + s0 * o, y + c0 * o, cx + s1 * o, y + c1 * o); s.triangle(cx + s0 * r, y + c0 * r, cx + s1 * o, y + c1 * o, cx + s1 * r, y + c1 * r);
        }
    }

    // ---- night card ----
    private void card() {
        drawCard(a.night());
        if (ui.button("again", "Another night", 96, ui.H - 112, 320, 64, Ui.Style.SECOND)) { a.startNight(); return; }
        if (ui.button("title", "Title", 440, ui.H - 112, 176, 64, Ui.Style.SECOND) || ui.back) a.toTitle();
        ui.prompts("Enter", "Select", "Esc", "Title");
    }
    private void nights() {
        int n = save.past.size(); drawCard(save.past.get(page));
        ui.text(F.P26, "Night " + (n - page) + " of " + n, ui.W / 2 + 864, 86, MUTED, Align.right);
        if (ui.button("older", "Older", 96, ui.H - 112, 176, 64, Ui.Style.SECOND) || ui.tabPrev) page = Math.min(n - 1, page + 1);
        if (ui.button("newer", "Newer", 296, ui.H - 112, 176, 64, Ui.Style.SECOND) || ui.tabNext) page = Math.max(0, page - 1);
        if (ui.button("back", "Back", 496, ui.H - 112, 176, 64, Ui.Style.SECOND) || ui.back) a.leaveScreen();
        ui.prompts("Q E", "Older, newer", "Esc", "Back");
    }
    private void drawCard(Night g) {
        if (lastCardOf != g) { lastCardOf = g; lastCard = new Card(g.log(), g.axeScale()); }
        Card c = lastCard; ui.rect(0, 0, ui.W, ui.H, BG, .92f); float off = (ui.W - 1920) / 2;
        ui.text(F.A64, "LEAGUE NIGHT CARD", off + 96, 70, TEXT, Align.left); ui.text(F.P26, g.date() + ". " + g.wins() + " of 3 matches won with " + g.axe(), off + 96, 144, MUTED, Align.left);
        // stance across, turns at impact up
        float px = off + 196, py = 208, pw = 800, ph = 380; double d0 = 99, d1 = 0;
        for (League.Throw t : g.log()) { d0 = Math.min(d0, t.dist()); d1 = Math.max(d1, t.dist()); }
        if (!Double.isNaN(c.shouldStand)) { d0 = Math.min(d0, c.shouldStand); d1 = Math.max(d1, c.shouldStand); }
        d0 = Math.floor(d0 - .3); d1 = Math.ceil(d1 + .3);
        double mid = c.avgStance > 17 ? 2.25 : 1.25, lo = mid - .3, hi = mid + .3;
        ui.round(px, py, pw, ph, SURFACE, 1); float by = py + (float) ((hi - (mid + 32 / 360.0)) / (hi - lo)) * ph, bh = (float) (52.7 / 360 / (hi - lo)) * ph;
        ui.rect(px, by, pw, bh, SUCCESS, .28f);
        boolean onRight = c.avgStance < (d0 + d1) / 2 + .01; float lx = onRight ? px + pw - 16 : px + 16; int la = onRight ? Align.right : Align.left; // labels go on the emptier side
        ui.text(F.P24, "skids off", lx, py + 16, DANGER, la); ui.text(F.P24, "blade first", lx, by + 14, SUCCESS, la); ui.text(F.P24, "handle first", lx, py + ph - 36, DANGER, la);
        ui.textMid(F.P24, mid > 2 ? "2\u00bc" : "1\u00bc", px - 14, py + (float) ((hi - mid) / (hi - lo)) * ph, TEXT, Align.right); ui.text(F.P24, "turns", px - 14, py + (float) ((hi - mid) / (hi - lo)) * ph + 18, MUTED, Align.right);
        float ax = px + (float) ((c.avgStance - d0) / (d1 - d0)) * pw; ui.rect(ax - 1, py, 2, ph, MUTED, 1);
        if (!Double.isNaN(c.shouldStand)) ui.rect(px + (float) ((c.shouldStand - d0) / (d1 - d0)) * pw - 2, py, 4, ph, ACCENT, 1);
        ShapeRenderer s = ui.shapes();
        for (League.Throw t : g.log()) {
            float x = px + (float) ((t.dist() - d0) / (d1 - d0)) * pw, y = ui.H - py - (float) MathUtils.clamp((hi - t.phase()) / (hi - lo), .03, .97) * ph; ui.col(t.stuck() ? SUCCESS : DANGER, 1);
            if (t.stuck()) s.circle(x, y, 9, 20); else { s.rectLine(x - 8, y - 8, x + 8, y + 8, 5); s.rectLine(x - 8, y + 8, x + 8, y - 8, 5); }
        }
        int every = (int) Math.max(1, Math.ceil((d1 - d0) / 10));
        for (double d = d0; d <= d1; d += every) ui.text(F.P24, (int) d + " ft", px + (float) ((d - d0) / (d1 - d0)) * pw, py + ph + 14, MUTED, d == d0 ? Align.left : d == d1 ? Align.right : Align.center);
        float x = off + 1096;
        ui.text(F.P26, "You stood at", x, 218, MUTED, Align.left); ui.text(F.A88, String.format("%.1f ft", c.avgStance), x, 264, TEXT, Align.left);
        ui.text(F.P26, "Your throws belong at", x + 340, 218, MUTED, Align.left); ui.text(F.A88, Double.isNaN(c.shouldStand) ? "?" : String.format("%.1f ft", c.shouldStand), x + 340, 264, ACCENT, Align.left);
        ui.pair("Most of your sticks came from", Double.isNaN(c.cluster) ? "nowhere" : String.format("%.1f ft", c.cluster), x, 376, 728, TEXT);
        ui.pair("Stuck", c.sticks + " of " + c.throwsN, x, 418, 728, TEXT); ui.pair("Bullseyes", "" + c.bulls, x, 460, 728, TEXT); ui.pair("Killshots", c.killCalls == 0 ? "none called" : c.kills + " of " + c.killCalls + " called", x, 502, 728, TEXT);
        if (g.evBull() > 0) { ui.pair("Worth of a throw at the bull", String.format("%.1f points", g.evBull()), x, 544, 728, TEXT); ui.pair("Worth of a called killshot", String.format("%.1f points", g.evKill()), x, 586, 728, TEXT); ui.text(F.P26, g.evKill() > g.evBull() ? "Call every one you're given." : "Calling one early is showing off.", x, 628, ACCENT, Align.left); }
        for (int m = 0; m < 3; m++) {
            float y = 688 + m * 88; ui.text(F.P26, g.rivals()[m].replace("Dale With The Beard", "Beard Dale"), off + 96, y + 12, TEXT, Align.left); ui.text(F.P26, g.yours()[m] + " - " + g.theirs()[m] + (g.yours()[m] == g.theirs()[m] ? " tiebreak" : ""), off + 96, y + 48, g.won()[m] ? ACCENT : MUTED, Align.left);
        }
        for (League.Throw t : g.log()) if (t.num() < 10) {
            float cw = 148, x0 = off + 344 + t.num() * cw, y = 688 + t.match() * 88; boolean good = t.score() >= 6;
            ui.round(x0, y, cw - 8, 80, good ? PRIMARY : SURFACE, 1); ui.rect(x0 + 4, y + 75, cw - 16, 5, t.stuck() ? SUCCESS : DANGER, 1);
            ui.text(F.B32, "" + t.score(), x0 + 12, y + 12, TEXT, Align.left); ui.text(F.P24, "" + t.running(), x0 + cw - 20, y + 14, good ? TEXT : MUTED, Align.right); ui.text(F.P24, String.format("%.2f", t.phase()), x0 + 12, y + 48, t.stuck() ? TEXT : DANGER, Align.left);
        }
    }

    // ---- how it works ----
    private void how() {
        ui.rect(0, 0, ui.W, ui.H, BG, .93f); float o = (ui.W - 1920) / 2;
        ui.text(F.A64, "HOW IT WORKS", o + 96, 70, TEXT, Align.left);
        ui.text(F.P26, "The axe makes one full turn about every 11 feet. Your distance decides what reaches the wood first.", o + 96, 160, MUTED, Align.left);
        double[] ft = {10, 12, 14}; String[] head = {"Handle first. It bounces.", "Blade first. It sticks.", "Too far round. It skids off."}, fix = {"Step back.", "Stand here.", "Step closer."};
        for (int i = 0; i < 3; i++) {
            float y = 224 + i * 240; Color c = i == 1 ? SUCCESS : DANGER; ui.panel(o + 96, y, 1056, 224, .95f);
            ui.text(F.A44, (int) ft[i] + " ft", o + 128, y + 28, TEXT, Align.left);
            float px = 165, wall = o + 1096, floor = y + 224 + 148; ui.rect(wall, y + 16, 16, 192, HANDLE, 1);
            if (flights[i] == null) flights[i] = fly(ft[i]);
            for (int k = 0; k < flights[i].length; k++) { float[] q = flights[i][k]; boolean end = k == flights[i].length - 1; ui.axe(wall + q[0] * px, floor - q[1] * px, q[2], 250, end ? 1 : .28f); }
            ui.text(F.P24, head[i], o + 128, y + 176, c, Align.left); ui.text(F.B24, fix[i], o + 128 + ui.width(F.P24, head[i]) + 12, y + 176, TEXT, Align.left);
        }
        float x = o + 1200; ui.panel(x, 224, 624, 704, .95f); boolean p = a.pad.active;
        String[] t = {"Find your distance", "Let go on the marker", "Read the dial", "Call a killshot"};
        String[] s = {(p ? "D-pad" : k(0) + " and " + k(1)) + " to walk. The bar's axe turns a bit fast or slow, and it's a new one every night, so 12 ft is only a first guess.",
            "Hold " + (p ? "A" : "the mouse button") + " to swing and let go to throw. Early lands high, late lands low. A tired arm lets go late.",
            "After each throw it shows how the axe landed. Head in the green means it bit.",
            "Press " + (p ? "Y" : k(4)) + " before you swing. The blue dots are worth 8, but miss and you get nothing."};
        float y = 256; for (int i = 0; i < 4; i++) { ui.text(F.B32, t[i], x + 32, y, ACCENT, Align.left); y += 44 + ui.wrap(F.P24, s[i], x + 32, y + 44, 560, TEXT) + 34; }
        if (ui.button("ok", "Got it", o + 96, ui.H - 124, 320, 72, Ui.Style.HERO) || ui.back) a.doneHow();
        ui.prompts("Enter", "Got it");
    }
    private final float[][][] flights = new float[3][][];
    /** A real throw at the bull from this far, caught every eighth of a turn. {x, y, degrees} */
    private static float[][] fly(double ft) {
        java.util.List<float[]> l = new java.util.ArrayList<>(); Axe q = new Axe().release(ft, Axe.angleFor(Axe.Board.BULL_Y, ft, false, 1), false, 1, 0, 1); double next = q.turns();
        while (q.hit == Axe.Hit.NONE) { if (q.turns() >= next) { l.add(new float[]{(float) q.x, (float) q.y, (float) Math.toDegrees(q.theta)}); next += .125; } q.step(Axe.STEP); }
        l.add(new float[]{(float) q.x, (float) q.y, (float) Math.toDegrees(q.theta)}); return l.toArray(new float[0][]);
    }

    // ---- phase map ----
    private void map() {
        if (maps == null) maps = new Sweep[]{new Sweep(false, 1), new Sweep(true, 1)};
        ui.rect(0, 0, ui.W, ui.H, BG, 1); Sweep s = maps[mapGrip];
        ui.text(F.A64, "PHASE MAP", 176, 86, TEXT, Align.left); mapGrip = ui.tabs(new String[]{"One hand", "Two hands"}, mapGrip, 176, 200);
        ui.text(F.P24, "Every distance against every release. Where the bar underneath is red, no timing can save you. Drawn for a normal axe.", 176, 276, MUTED, Align.left);
        float x0 = 248, y0 = 328, w = ui.W - 344, h = ui.H - 600, cw = w / s.nd, ch = h / s.na;
        ui.round(x0 - 8, y0 - 8, w + 16, h + 16, SURFACE, .6f);
        for (int d = 0; d < s.nd; d++) for (int i = 0; i < s.na; i++) if (s.cell[d][i] != Sweep.OFF) ui.rect(x0 + d * cw, y0 + i * ch, cw + .5f, ch + .5f, rgb(s.cell[d][i]), 1);
        for (int d = 0; d < s.nd; d++) ui.rect(x0 + d * cw, y0 + h + 16, cw + .5f, 10, s.dead[d] ? DANGER : SUCCESS, 1);
        if (a.g != null) { float x = x0 + (float) ((a.g.dist - Sweep.FROM) / (Sweep.TO - Sweep.FROM)) * w; ui.rect(x - 2, y0, 3, h, TEXT, 1); ui.text(F.P24, "you", x + 10, y0 + 12, TEXT, Align.left); }
        for (int ft = 6; ft <= 24; ft += 2) ui.text(F.P24, ft + " ft", x0 + (float) ((ft - Sweep.FROM) / (Sweep.TO - Sweep.FROM)) * w, y0 + h + 40, MUTED, Align.center);
        ui.text(F.P24, "early", x0 - 24, y0, MUTED, Align.right); ui.text(F.P24, "late", x0 - 24, y0 + h - 18, MUTED, Align.right);
        String[] k = {"Sticks and scores", "Sticks outside the rings", "Handle first", "Back of the head first", "Skids off"}; int[] kc = {5, 4, 1, 2, 3}; float x = x0;
        for (int i = 0; i < 5; i++) { ui.round(x, ui.H - 182, 24, 24, 4, rgb(kc[i]), 1); ui.textMid(F.P24, k[i], x + 36, ui.H - 170, TEXT, Align.left); x += ui.width(F.P24, k[i]) + 84; }
        if (ui.back) a.leaveScreen();
        ui.prompts("Q E", "Other grip", "Esc", "Back");
    }
    private Color rgb(int cell) { Color.rgba8888ToColor(v, (Sweep.RGB[cell] << 8) | 0xFF); return v; }
}

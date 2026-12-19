package com.saedarm.axesofevil;

import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.utils.*;

import java.util.Locale;

/** The window: which screen is up, the camera, the lane, and what each rule event looks and sounds like. The rules live in League, the menus and HUD in Menus. */
public final class AxesOfEvil extends ApplicationAdapter {
    public boolean solo, autoplay, jumpToCard, clean;
    /** For screenshots: open this screen at startup. */
    public String openAt;
    public String shotFile; public float shotAt;

    enum Screen { TITLE, PLAY, SETTINGS, MAP, HOW, NIGHTS }
    enum Modal { QUIT, LEAVE, RESET }

    Screen screen = Screen.TITLE; private Screen back = Screen.TITLE;
    Modal modal; boolean paused;
    private boolean cursorHidden;
    final Pad pad = new Pad(); private Runnable afterHow;
    Save save; Sfx sfx; Ui ui; private Art art; private Menus menus;
    private PerspectiveCamera cam;
    private final Vector3 camPos = new Vector3(), camAt = new Vector3(), wantPos = new Vector3(), wantAt = new Vector3(), v3 = new Vector3();

    League g; Policy policy; private Bot bot; private Night night;
    final League.Input in = new League.Input();
    private double acc, walked; private float cheering; private float time, shake, freeze;
    String note = "", sub = ""; Color noteColor = Theme.TEXT; float noteAge = 99;
    private double marker; private int markerKey;

    // bounced axes are only for show, the score is already settled
    private static final class Tumble { double x, y, z, th, vx, vy, vz, w; boolean on; int hits; }
    private final Tumble mine = new Tumble(), other = new Tumble();
    private final float[][] ghosts = new float[40][4]; private int ghostN; private double ghostNext;
    private final float[][] chips = new float[40][7];

    @Override public void create() {
        Locale.setDefault(Locale.US);
        cam = new PerspectiveCamera(32, 1, 1); cam.near = .05f; cam.far = 40;
        save = new Save(); sfx = new Sfx(save); art = new Art(); ui = new Ui(save, sfx, pad); menus = new Menus(this);
        Gdx.graphics.setVSync(save.vsync);
        if (save.fullscreen && shotFile == null) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override public boolean keyDown(int k) { key(k); return true; }
            @Override public boolean touchDown(int x, int y, int p, int b) {
                if (b == Input.Buttons.LEFT) { ui.click = true; if (throwing()) in.presses |= League.NEXT; }
                else if (b == Input.Buttons.RIGHT && throwing()) in.presses |= League.GRIP;
                return true;
            }
        });
        if (solo || autoplay || jumpToCard) startNight();
        if (jumpToCard) { Bot b = new Bot(5, 1.9, Bot.Stance.LINE, Bot.Kill.SOLVER, Bot.Drink.BEER); while (g.phase != League.Phase.CARD) { b.think(g, in); g.tick(in); g.events.clear(); } }
        if (openAt != null) switch (openAt) {
            case "practice" -> startPractice();
            case "pause" -> { startNight(); in.presses = League.BEER; g.tick(in); paused = true; }
            case "leave" -> { startNight(); in.presses = League.BEER; g.tick(in); paused = true; ask(Modal.LEAVE); }
            case "quit" -> ask(Modal.QUIT);
            case "map" -> go(Screen.MAP);
            case "how" -> go(Screen.HOW);
            case "nights" -> { save.locked = true; for (int i = 0; i < 3 && save.past.size() < 3; i++) { League q = new League(20 + i); Bot b = new Bot(i, 2.2, Bot.Stance.LINE, Bot.Kill.SOLVER, Bot.Drink.BEER); League.Input u = new League.Input(); while (q.phase != League.Phase.CARD) { b.think(q, u); q.tick(u); } save.past.add(Night.of(q, new Policy(q.log, q.rivalOdds()))); } go(Screen.NIGHTS); }
            default -> { go(Screen.SETTINGS); menus.tab = Math.max(0, java.util.List.of("settings", "video", "audio", "controls").indexOf(openAt)); }
        }
        snapCamera();
    }
    @Override public void resize(int w, int h) { if (w > 0 && h > 0) ui.resize(w, h); }
    @Override public void pause() { if (g != null && screen == Screen.PLAY && bot == null && g.phase != League.Phase.CARD && shotFile == null) { paused = true; in.hold = false; } }

    // ---- moving between screens ----
    /** The first time anyone plays, explain how the axe turns before starting. */
    void first(Runnable then) { if (save.seenHow) then.run(); else { go(Screen.HOW); afterHow = then; } }
    void doneHow() { Runnable r = afterHow; afterHow = null; save.seenHow = true; save.flush(); leaveScreen(); if (r != null) r.run(); }
    void startNight() { start(new League(shotFile != null ? 11 : System.nanoTime())); bot = autoplay ? new Bot(3, 1.4, Bot.Stance.LEARN, Bot.Kill.SOLVER, Bot.Drink.BEER) : null; }
    void startPractice() { start(new League(shotFile != null ? 11 : System.nanoTime(), true)); say("Practice lane", "Nothing here counts. Find your distance.", Theme.TEXT); }
    private void start(League l) {
        g = l; bot = null; night = null; policy = null; ghostN = 0; mine.on = other.on = false; noteAge = 99; paused = false; markerKey = 0;
        in.hold = false; in.presses = 0; in.move = 0; in.aimY = Axe.Board.BULL_Y; in.aimZ = 0;
        screen = Screen.PLAY; sfx.track = 1;
        snapCamera();
    }
    void go(Screen s) { back = screen; screen = s; sfx.play("ui_open"); }
    void leaveScreen() { screen = back; sfx.play("ui_back"); }
    void toTitle() { screen = Screen.TITLE; paused = false; g = null; bot = null; sfx.track = 0; snapCamera(); }
    void ask(Modal m) { modal = m; ui.forget(m.name()); sfx.play("ui_open"); }
    void answer(boolean yes) {
        Modal m = modal; modal = null; sfx.play("ui_close");
        if (yes) switch (m) {
            case QUIT -> Gdx.app.exit();
            case RESET -> { save.defaults(); Gdx.graphics.setVSync(save.vsync); save.flush(); }
            case LEAVE -> {
                if (g.phase != League.Phase.BAR && g.phase != League.Phase.RESULT) save.matchesLost++;
                save.history.addAll(g.log); save.flush(); toTitle();
            }
        }
    }
    void fullscreen(boolean on) {
        save.fullscreen = on; save.flush();
        if (on) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode()); else Gdx.graphics.setWindowedMode(1600, 900);
    }
    /** Tonight, worked out once. This is also where the night's throws go into your log and the card gets saved. */
    Night night() {
        if (night == null) {
            boolean real = bot == null && !jumpToCard;
            if (real) save.history.addAll(g.log);
            night = Night.of(g, new Policy(real ? save.history : g.log, g.rivalOdds()));
            if (real) { save.past.add(0, night); save.nights++; save.flush(); }
        }
        return night;
    }

    private boolean throwing() { return screen == Screen.PLAY && !paused && modal == null && g.phase != League.Phase.BAR && g.phase != League.Phase.RESULT && g.phase != League.Phase.CARD; }

    private void openPause() { paused = true; in.hold = false; in.move = 0; ui.forget(Screen.PLAY + "paused"); sfx.play("ui_open"); }

    private void key(int k) {
        pad.active = false;
        if (menus.binding >= 0 && screen == Screen.SETTINGS) {
            if (k != Input.Keys.ESCAPE) { for (int i = 0; i < save.keys.length; i++) if (save.keys[i] == k) save.keys[i] = save.keys[menus.binding]; save.keys[menus.binding] = k; save.flush(); sfx.play("ui_select"); }
            menus.binding = -1; return;
        }
        if (k == Input.Keys.F11 || (k == Input.Keys.ENTER && Gdx.input.isKeyPressed(Input.Keys.ALT_LEFT))) { fullscreen(!save.fullscreen); return; }
        if (throwing()) {
            if (k == Input.Keys.ESCAPE) { openPause(); return; }
            if (k == save.keys[2] || k == Input.Keys.ENTER) in.presses |= League.NEXT;
            if (k == save.keys[3]) in.presses |= League.GRIP;
            if (k == save.keys[4]) in.presses |= League.CALL;
            if (g.practice && g.phase == League.Phase.READY) {
                if (k == save.keys[5]) in.presses |= League.BEER;
                if (k == save.keys[6]) in.presses |= League.WATER;
                if (k == save.keys[7]) newAxe();
            }
            if (k == save.keys[8]) go(Screen.MAP);
            return;
        }
        switch (k) {
            case Input.Keys.UP, Input.Keys.W -> ui.up = true;
            case Input.Keys.DOWN, Input.Keys.S -> ui.down = true;
            case Input.Keys.LEFT, Input.Keys.A -> ui.left = true;
            case Input.Keys.RIGHT, Input.Keys.D -> ui.right = true;
            case Input.Keys.ENTER, Input.Keys.NUMPAD_ENTER, Input.Keys.SPACE -> ui.confirm = true;
            case Input.Keys.ESCAPE, Input.Keys.BACKSPACE -> {
                if (screen == Screen.PLAY && !paused && modal == null && g.phase != League.Phase.CARD) openPause(); else ui.back = true;
            }
            case Input.Keys.Q -> ui.tabPrev = true;
            case Input.Keys.E -> ui.tabNext = true;
            default -> { if (k == save.keys[8] && screen == Screen.MAP) ui.back = true; }
        }
    }

    @Override public void render() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), .05f);
        time += dt; noteAge += dt; shake = Math.max(0, shake - dt * 3); cheering = Math.max(0, cheering - dt);
        sfx.quiet = save.muteAway && !focusedWindow ? 0 : 1;
        sfx.update(dt);
        pad.poll(dt); if (pad.active) padButtons();
        if (screen == Screen.PLAY && !paused && modal == null) update(dt);
        boolean hide = throwing() || pad.active;
        if (hide != cursorHidden) { cursorHidden = hide; Gdx.graphics.setSystemCursor(hide ? Cursor.SystemCursor.None : Cursor.SystemCursor.Arrow); }
        camera(dt);
        ScreenUtils.clear(Theme.BG, true);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        world(dt);
        if (!clean) menus.draw(dt);
        if (shotFile != null && time >= shotAt) {
            Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            Pixmap flat = new Pixmap(p.getWidth(), p.getHeight(), Pixmap.Format.RGB888); p.setBlending(Pixmap.Blending.None); flat.setBlending(Pixmap.Blending.None); flat.drawPixmap(p, 0, 0); // drop the alpha channel
            PixmapIO.writePNG(Gdx.files.absolute(shotFile), flat, 6, true); p.dispose(); flat.dispose(); Gdx.app.exit(); shotFile = null;
        }
    }
    private void padButtons() {
        if (throwing()) {
            if (pad.start) { openPause(); return; }
            if (pad.a) in.presses |= League.NEXT;
            if (pad.x) in.presses |= League.GRIP;
            if (pad.y) in.presses |= League.CALL;
            if (pad.select) { if (g.practice) newAxe(); else go(Screen.MAP); }
            return;
        }
        if (screen == Screen.PLAY && !paused && modal == null && g.phase != League.Phase.CARD && (pad.start || pad.b)) { openPause(); return; }
        ui.up |= pad.up; ui.down |= pad.down; ui.left |= pad.left; ui.right |= pad.right; ui.tabPrev |= pad.lb; ui.tabNext |= pad.rb; ui.confirm |= pad.a; ui.back |= pad.b || (pad.start && paused && screen == Screen.PLAY);
    }
    private void newAxe() {
        if (g.phase != League.Phase.READY) return;
        double d = g.dist; boolean two = g.two; int beers = g.beers; startPractice(); g.dist = d; g.two = two; g.beers = beers; say(g.axeName, "New axe. It turns differently.", Theme.ACCENT);
    }
    /** The launcher keeps this up to date. */
    public volatile boolean focusedWindow = true;

    /** Where the crosshair is on a W by H screen, measured from the bottom left. */
    Vector3 crosshair(float W, float H) { v3.set(0, (float) g.aimY, (float) g.aimZ); return cam.project(v3, 0, 0, W, H); }
    /** Where to let go for the height you're aiming at. Uses the book axe, not tonight's, so it's a starting point and not the answer. */
    double marker() {
        int key = Float.floatToIntBits((float) (in.aimY + g.dist * 100 + (g.two ? 1e4 : 0)));
        if (key != markerKey) { markerKey = key; marker = Math.toDegrees(Axe.angleFor(in.aimY, g.dist, g.two, 1)); }
        return marker;
    }

    // ---- game loop ----
    private void update(float dt) {
        if (bot == null) {
            boolean up = Gdx.input.isKeyPressed(save.keys[0]) || Gdx.input.isKeyPressed(Input.Keys.UP), dn = Gdx.input.isKeyPressed(save.keys[1]) || Gdx.input.isKeyPressed(Input.Keys.DOWN);
            in.move = (dn ? 1 : 0) - (up ? 1 : 0);
            if (Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)) in.move *= .25;
            in.hold = throwing() && (Gdx.input.isButtonPressed(Input.Buttons.LEFT) || Gdx.input.isKeyPressed(save.keys[2]));
            if (pad.active) {
                in.move = pad.walk; in.hold = throwing() && pad.holdA;
                in.aimZ = MathUtils.clamp(in.aimZ + pad.aimX * .9 * dt, -.8, .8); in.aimY = MathUtils.clamp(in.aimY + pad.aimY * .9 * dt, .6, 2.4);
            } else if (g.phase == League.Phase.READY || g.phase == League.Phase.SWING) {
                Ray r = cam.getPickRay(Gdx.input.getX(), Gdx.input.getY());
                if (r.direction.x > .01f) {
                    float k = -r.origin.x / r.direction.x;
                    in.aimY = MathUtils.clamp(r.origin.y + r.direction.y * k, .6f, 2.4f); in.aimZ = MathUtils.clamp(r.origin.z + r.direction.z * k, -.8f, .8f);
                }
            }
        }
        g.swayScale = save.sway;
        if (g.phase == League.Phase.READY && Math.abs(in.move) > .05) { if ((walked += dt * Math.max(.5, Math.abs(in.move))) > .32) { walked = 0; sfx.play("step"); } }
        if (freeze > 0) { freeze -= dt; return; }
        boolean flying = g.phase == League.Phase.FLIGHT;
        acc += dt * (flying ? Math.max(.15, 1 - 1.034 * save.slow) : 1); // the throw itself plays in slow motion so you can see the turn
        while (acc >= League.DT) {
            acc -= League.DT;
            if (bot != null) bot.think(g, in);
            g.tick(in);
            if (g.phase == League.Phase.FLIGHT && g.axe.turns() >= ghostNext && ghostN < ghosts.length) {
                ghosts[ghostN++] = new float[]{(float) g.axe.x, (float) g.axe.y, (float) g.axe.z, (float) g.axe.theta}; ghostNext += .125;
            }
            if (!g.events.isEmpty()) { for (League.Event e : g.events) handle(e); g.events.clear(); if (freeze > 0) break; }
        }
        bounce(mine, dt); bounce(other, dt);
    }

    private void say(String a, String b, Color c) { note = a; sub = b; noteColor = c; noteAge = 0; }

    private void handle(League.Event e) {
        switch (e.type()) {
            case SWING -> { sfx.play("swing"); ghostN = 0; mine.on = false; }
            case RELEASE -> { sfx.play("tumble"); ghostN = 0; ghostNext = Math.ceil(g.axe.turns() * 8) / 8; }
            case STICK, BULL, KILLSHOT, KILL_MISS -> {
                if (e.a() >= 6) cheering = 1.4f; if (save.rumble) pad.rumble(e.a() >= 6 ? 260 : 110, e.a() >= 6 ? .9f : .5f); sfx.play(e.a() >= 6 ? "stick2" : "stick"); chips(e); shake = .5f; freeze = .06f;
                String t = turns(g.axe.phase) + ", blade first";
                if (e.type() == League.Ev.BULL) { sfx.play("bull"); sfx.play("cheer", .6f, 1); say("BULLSEYE  6", t, Theme.ACCENT); }
                else if (e.type() == League.Ev.KILLSHOT) { sfx.play("killshot"); sfx.play("cheer"); say("KILLSHOT  8", t, Theme.ACCENT); shake = 1; }
                else if (e.type() == League.Ev.KILL_MISS) { sfx.play("aww"); say("Missed the killshot  0", String.format("It stuck, %.1f inches off. A called miss is worth nothing.", Axe.Board.killGap(g.axe.bitY, g.axe.bitZ) / Axe.IN), Theme.DANGER); }
                else say(e.a() == 0 ? "Outside the rings  0" : "Stuck  " + e.a(), t, e.a() == 0 ? Theme.MUTED : Theme.SUCCESS);
            }
            case BOUNCE -> {
                Axe.Hit h = g.axe.hit;
                sfx.play(h == Axe.Hit.HANDLE ? "handle" : h == Axe.Hit.TOE ? "toe" : h == Axe.Hit.FLOOR ? "floor" : "poll"); sfx.play("aww", .7f, 1);
                String why = switch (h) { case HANDLE -> "Handle got there first"; case TOE -> "Over-rotated, the tip skidded off"; case POLL -> "Back of the head got there first"; case CEILING -> "You hit the ceiling"; default -> "It hit the floor"; };
                say("Bounced  0", turns(g.axe.phase) + ". " + why + ".", Theme.DANGER);
                drop(mine, g.axe, 0);
            }
            case CALLED -> { sfx.play("called"); double q = coach(); say("KILLSHOT CALLED", Double.isNaN(q) ? "Hit the blue dot for 8. Anything else is 0." : q > 0 ? "The numbers agree with you." : "The numbers say you're showing off.", Theme.ACCENT); }
            case UNCALLED -> { sfx.play("ui_back"); say("Call withdrawn", "Back to the bull.", Theme.MUTED); }
            case NO_CALLS -> { sfx.play("denied"); say("No calls left", "Two a match, plus one for every bounce.", Theme.DANGER); }
            case GRIP -> { sfx.play("ui_toggle"); say(e.a() == 1 ? "Two hands" : "One hand", e.a() == 1 ? "Steadier and slower to turn. The axe needs more room." : "Quicker turn. Stand closer.", Theme.TEXT); markerKey = 0; }
            case BEER -> { sfx.play("beer"); if (!g.practice) newMatch(); say("That's beer number " + e.a(), "Arm feels better. Hands feel worse.", Theme.ACCENT); }
            case WATER -> { sfx.play("water"); if (!g.practice) newMatch(); say("Water", "Responsible. Boring. Responsible.", Theme.TEXT); }
            case THEIR_STICK -> sfx.play(e.a() >= 6 ? "bull" : "their_stick", .6f, 1);
            case THEIR_BOUNCE -> { sfx.play("floor", .6f, 1); drop(other, g.theirAxe, Art.THEIR_Z); }
            case SUDDEN -> { sfx.play("called"); say("TIED. SUDDEN DEATH", "Killshots only. Closest wins from the third round.", Theme.ACCENT); }
            case WIN -> { sfx.play("win"); sfx.play("cheer"); endMatch(); }
            case LOSE -> { sfx.play("lose"); endMatch(); }
            case NIGHT_OVER -> { sfx.play("ui_reward"); sfx.track = 0; }
        }
    }
    private static String turns(double p) { return String.format("%.2f turns", p); }
    private void newMatch() { policy = new Policy(all(), g.rivalOdds()); mine.on = other.on = false; ghostN = 0; }
    private void endMatch() { if (bot != null) return; if (g.won[g.match]) save.matchesWon++; else save.matchesLost++; save.bestMatch = Math.max(save.bestMatch, g.you); save.flush(); }
    private java.util.List<League.Throw> all() { java.util.List<League.Throw> l = new java.util.ArrayList<>(save.history); l.addAll(g.log); return l; }
    /** Gain in match win chance from calling now, NaN if there's nothing to go on yet. */
    double coach() {
        if (policy == null || !policy.ready() || g.sudden > 0 || g.num >= League.THROWS) return Double.NaN;
        return policy.gain(League.THROWS - g.num, g.calls, g.you - g.them);
    }

    private void drop(Tumble t, Axe a, double zOff) {
        t.on = true; t.hits = 0; t.x = a.x; t.y = a.y; t.z = a.z + zOff; t.th = a.theta;
        boolean wall = a.hit != Axe.Hit.FLOOR && a.hit != Axe.Hit.CEILING;
        t.vx = wall ? -a.vx * .28 : a.vx * .4; t.vy = a.hit == Axe.Hit.CEILING ? -1 : wall ? 1.1 : 1.6; t.vz = a.vz + MathUtils.random(-.5f, .5f); t.w = a.w * (wall ? -.45 : .5);
    }
    private void bounce(Tumble t, float dt) {
        if (!t.on) return;
        t.vy -= Axe.G * dt; t.x += t.vx * dt; t.y += t.vy * dt; t.z += t.vz * dt; t.th += t.w * dt;
        if (t.y < .06 && t.vy < 0) {
            t.y = .06; if (t.hits++ < 3) sfx.play("floor", .5f / t.hits, 1.1f);
            t.vy *= -.35; t.vx *= .5; t.vz *= .5; t.w *= .4;
            if (t.vy < .35) { t.vy = 0; t.vx = t.vz = t.w = 0; double flat = Math.PI / 2 * Math.signum(Math.sin(t.th) == 0 ? 1 : Math.sin(t.th)); t.th += Axe.wrap(flat - t.th) * Math.min(1, dt * 14); }
        }
    }
    private void chips(League.Event e) {
        for (float[] c : chips) { c[0] = -.02f; c[1] = (float) e.y(); c[2] = (float) e.z(); c[3] = MathUtils.random(-2.2f, -.3f); c[4] = MathUtils.random(-.5f, 2.2f); c[5] = MathUtils.random(-1.2f, 1.2f); c[6] = MathUtils.random(.5f, 1.1f); }
    }

    // ---- camera and lane ----
    private static final double[][] SPOTS = {{-2.3, 4.15}, {-3.5, 3.75}, {-5.9, 3.9}, {-7.1, 4.2}};
    private void cameraGoal() {
        if (g == null) { float a = MathUtils.sin(time * .12f); wantPos.set(-3.0f + a * .25f, 1.75f, -6.4f); wantAt.set(-3.15f, 1.62f, 0); return; }
        float d = (float) (g.dist * Axe.FT);
        boolean side = save.sideCam && !save.reduceMotion && (g.phase == League.Phase.FLIGHT || (g.phase == League.Phase.SETTLE && g.t < .75));
        if (side) { wantPos.set(-d * .47f, 1.6f, -(d + 1.4f) / 1.02f); wantAt.set(-d * .47f, 1.5f, 0); }
        else if (g.phase == League.Phase.SETTLE) { wantPos.set(-2.3f, 1.65f, -.75f); wantAt.set(0, 1.5f, 0); }
        else if (g.phase == League.Phase.THEIRS) { wantPos.set(-d - 1.9f, 1.95f, -.1f); wantAt.set(0, 1.45f, 1.0f); }
        else if (g.phase == League.Phase.BAR) { wantPos.set(-5.6f, 1.65f, -.6f); wantAt.set(-4.8f, 1.2f, 5.5f); }
        else { wantPos.set(-d - 1.5f, 1.9f, -.45f); wantAt.set(0, 1.42f, .05f); }
    }
    private void snapCamera() { cameraGoal(); camPos.set(wantPos); camAt.set(wantAt); }
    private void camera(float dt) {
        cameraGoal();
        boolean fast = g != null && g.phase == League.Phase.FLIGHT;
        float k = 1 - (float) Math.pow(fast ? .000001 : .0008, dt);
        if (screen == Screen.PLAY && (g.phase == League.Phase.SWING || (g.phase == League.Phase.READY && camPos.dst(wantPos) < .02f))) k = 1; // hold still while aiming
        camPos.lerp(wantPos, k); camAt.lerp(wantAt, k);
        cam.viewportWidth = Gdx.graphics.getWidth(); cam.viewportHeight = Gdx.graphics.getHeight();
        cam.position.set(camPos); cam.up.set(Vector3.Y); cam.direction.set(camAt).sub(camPos).nor();
        if (shake * save.shake > 0 && !save.reduceMotion) cam.position.add(MathUtils.random(-.012f, .012f) * shake * save.shake, MathUtils.random(-.012f, .012f) * shake * save.shake, 0);
        cam.update();
    }

    /** Same axe, same physics, next board over. */
    private void rival() {
        int look = 0; for (int i = 0; i < League.CAST.length; i++) if (League.CAST[i] == g.rival()) look = i;
        double tx = -g.theirDist * Axe.FT, tz = Art.THEIR_Z;
        art.person(look, tx - .1, 0, tz - .2);
        boolean their = g.phase == League.Phase.THEIRS;
        if (!their || g.t < .7 && g.theirAxe.hit == Axe.Hit.NONE && !g.theirDone) {
            double swing = their ? Math.toRadians(-100 + 92 * Math.min(1, g.t / .7)) : Math.toRadians(-25), rr = Axe.lever(false, g.axeScale), s = Math.sin(swing), c = Math.cos(swing);
            art.axe(art.arms[look], tx + Axe.PIVOT_X + (rr - .52) * s, Axe.PIVOT_Y + (rr - .52) * c, tz + .1, swing); art.axe(art.axe, tx + Axe.PIVOT_X + rr * s, Axe.PIVOT_Y + rr * c, tz + .1, swing);
        } else if (other.on) art.axe(art.axe, other.x, other.y, other.z, other.th);
        else art.axe(art.axe, g.theirAxe.x + (g.theirAxe.hit == Axe.Hit.STICK ? .03 : 0), g.theirAxe.y, g.theirAxe.z + tz, g.theirAxe.theta);
    }

    private void world(float dt) {
        art.begin(cam);
        for (int i = 0; i < 26; i++) { float u = i / 25f, x = -8.5f + u * 8.4f; art.at(art.bulb, x, 3.1f - .16f * Math.abs(MathUtils.sin(u * 5 * MathUtils.PI)), -1.1f); art.at(art.bulb, x, 3.1f - .16f * Math.abs(MathUtils.sin(u * 5 * MathUtils.PI)), 3.05f); }
        // regulars by the bar, whoever isn't throwing. They jump for a bullseye
        for (int i = 0, spot = 0; i < League.CAST.length && spot < 4; i++) {
            if (g != null && !g.practice && League.CAST[i] == g.rival()) continue;
            double hop = cheering > 0 && !save.reduceMotion ? .16 * Math.abs(Math.sin((cheering + spot * .13) * 9)) * Math.min(1, cheering * 2) : 0;
            art.person(i, SPOTS[spot][0], hop, SPOTS[spot][1]); spot++;
        }
        if (g == null) { // one strobed throw that turns exactly one and a quarter
            Axe a = new Axe().release(12, Axe.angleFor(Axe.Board.BULL_Y, 12, false, 1), false, 1, 0, 1); double next = a.turns();
            while (a.hit == Axe.Hit.NONE) { if (a.turns() >= next) { art.axe(art.ghost, a.x, a.y, a.z, a.theta); next += .125; } a.step(Axe.STEP); }
            art.axe(art.axe, a.x + .03, a.y, a.z, a.theta);
        } else {
            double px = -g.dist * Axe.FT + Axe.PIVOT_X, r = Axe.lever(g.two, g.axeScale), hz = g.two ? 0 : .22;
            boolean holding = g.phase == League.Phase.READY || g.phase == League.Phase.SWING;
            if (holding) {
                double arm = Math.toRadians(g.phase == League.Phase.SWING ? g.arm : -12 + 2 * Math.sin(time * 2));
                double s = Math.sin(arm), c = Math.cos(arm);
                art.axe(art.arm, px + (r - .52) * s, Axe.PIVOT_Y + (r - .52) * c, hz, arm);
                if (g.two) art.axe(art.arm, px + (r - .62) * s, Axe.PIVOT_Y + (r - .62) * c, hz + .10, arm);
                art.axe(art.axe, px + r * s, Axe.PIVOT_Y + r * c, hz, arm);
            } else if (mine.on) { art.at(art.blob, (float) mine.x, .012f, (float) mine.z); art.axe(art.axe, mine.x, mine.y, mine.z, mine.th); }
            else if (!g.log.isEmpty() || g.phase == League.Phase.FLIGHT) if (g.phase != League.Phase.BAR) art.axe(art.axe, g.axe.x + (g.axe.hit == Axe.Hit.STICK ? .03 : 0), g.axe.y, g.axe.z, g.axe.theta);
            if (!g.practice) rival();
            for (float[] c : chips) if (c[6] > 0) { c[6] -= dt; c[4] -= 9.8f * dt; c[0] += c[3] * dt; c[1] += c[4] * dt; c[2] += c[5] * dt; if (c[1] > 0) art.at(art.chip, c[0], c[1], c[2]); }
            if (g.phase == League.Phase.FLIGHT || g.phase == League.Phase.SETTLE) for (int i = 0; i < ghostN; i++) art.axe(art.ghost, ghosts[i][0], ghosts[i][1], ghosts[i][2], ghosts[i][3]);
        }
        art.end();
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); Gdx.gl.glDisable(GL20.GL_CULL_FACE);
    }

    @Override public void dispose() { if (bot == null) save.flush(); sfx.dispose(); art.dispose(); ui.dispose(); }
}

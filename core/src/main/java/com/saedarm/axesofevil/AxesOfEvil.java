package com.saedarm.axesofevil;

import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.utils.*;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

import java.util.Locale;

/** The window: camera, lane, plain HUD, night card, phase map. The rules live in League. */
public final class AxesOfEvil extends ApplicationAdapter {
    public boolean solo, autoplay, jumpToCard, jumpToMap, clean;
    public String shotFile; public float shotAt;

    private enum Screen { TITLE, PLAY, MAP }
    private static final Color BG = new Color(0x1A120BFF), PANEL = new Color(0x2B1D12E6), TEXT = new Color(0xF3E9DCFF), MUTED = new Color(0xB8A48EFF),
            GOLD = new Color(0xE8B04BFF), RED = new Color(0xD9473EFF), GREEN = new Color(0x8DA85AFF), WOOD = new Color(0xB5651DFF);

    private Screen screen = Screen.TITLE, back = Screen.TITLE;
    private boolean paused, cursorHidden;
    private Save save; private Sfx sfx; private Art art;
    private SpriteBatch sb; private ShapeRenderer sr;
    private ExtendViewport ui;
    private PerspectiveCamera cam;
    private final Vector3 camPos = new Vector3(), camAt = new Vector3(), wantPos = new Vector3(), wantAt = new Vector3(), v3 = new Vector3();
    private final BitmapFont[] fonts = new BitmapFont[4]; // 24, 34, 56, 120
    private float fontScale;
    private final GlyphLayout gl = new GlyphLayout();

    private League g; private Bot bot; private Policy policy; private Card card;
    private final League.Input in = new League.Input();
    private Sweep[] maps; private int mapGrip;
    private double acc; private float time, shake, freeze;
    private String note = "", sub = ""; private Color noteColor = TEXT; private float noteAge = 99;
    private double marker; private int markerKey;

    // bounced axes are only for show, the score is already settled
    private static final class Tumble { double x, y, z, th, vx, vy, vz, w; boolean on; int hits; }
    private final Tumble mine = new Tumble(), other = new Tumble();
    private final float[][] ghosts = new float[40][4]; private int ghostN; private double ghostNext;
    private final float[][] chips = new float[40][7];

    @Override public void create() {
        Locale.setDefault(Locale.US);
        ui = new ExtendViewport(1920, 1080); cam = new PerspectiveCamera(32, 1, 1);
        save = new Save(); sfx = new Sfx(save); art = new Art();
        sb = new SpriteBatch(); sr = new ShapeRenderer();
        cam.near = .05f; cam.far = 40;
        if (save.fullscreen && shotFile == null) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override public boolean keyDown(int k) { key(k); return true; }
            @Override public boolean touchDown(int x, int y, int p, int b) { if (b == Input.Buttons.RIGHT) in.presses |= League.GRIP; else if (screen == Screen.PLAY && !paused) in.presses |= League.NEXT; return true; }
        });
        if (solo || autoplay || jumpToCard) startNight();
        if (jumpToCard) { Bot b = new Bot(5, 1.9, Bot.Stance.LINE, Bot.Kill.SOLVER, Bot.Drink.BEER); while (g.phase != League.Phase.CARD) { b.think(g, in); g.tick(in); g.events.clear(); } }
        if (jumpToMap) openMap();
        snapCamera();
    }

    private void startNight() {
        g = new League(shotFile != null ? 11 : System.nanoTime());
        bot = autoplay ? new Bot(3, 1.4, Bot.Stance.LEARN, Bot.Kill.SOLVER, Bot.Drink.BEER) : null;
        card = null; policy = null; ghostN = 0; mine.on = other.on = false; noteAge = 99; paused = false; markerKey = 0;
        in.hold = false; in.presses = 0; in.move = 0;
        screen = Screen.PLAY; sfx.track = 1;
        snapCamera();
    }
    private void openMap() {
        if (maps == null) maps = new Sweep[]{new Sweep(false, 1), new Sweep(true, 1)};
        back = screen; screen = Screen.MAP;
    }

    private void key(int k) {
        if (k == Input.Keys.F11 || (k == Input.Keys.ENTER && Gdx.input.isKeyPressed(Input.Keys.ALT_LEFT))) {
            save.fullscreen = !save.fullscreen; save.flush();
            if (save.fullscreen) Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode()); else Gdx.graphics.setWindowedMode(1600, 900);
            return;
        }
        if (k == Input.Keys.LEFT_BRACKET || k == Input.Keys.RIGHT_BRACKET) { save.sound = save.music = MathUtils.clamp(save.sound + (k == Input.Keys.LEFT_BRACKET ? -.1f : .1f), 0, 1); save.flush(); sfx.play("ui_slider"); return; }
        if (k == Input.Keys.H) { save.marker = !save.marker; save.flush(); sfx.play("ui_toggle"); return; }
        if (k == Input.Keys.V) { save.sideCam = !save.sideCam; save.flush(); sfx.play("ui_toggle"); return; }
        if (screen == Screen.MAP) {
            if (k == Input.Keys.G) { mapGrip ^= 1; sfx.play("ui_toggle"); }
            if (k == Input.Keys.M || k == Input.Keys.ESCAPE) { screen = back; sfx.play("ui_back"); }
            return;
        }
        if (k == Input.Keys.M) { openMap(); sfx.play("ui_open"); return; }
        if (screen == Screen.TITLE) {
            if (k == Input.Keys.ENTER || k == Input.Keys.SPACE) { sfx.play("ui_select"); startNight(); }
            if (k == Input.Keys.ESCAPE) Gdx.app.exit();
            return;
        }
        if (k == Input.Keys.ESCAPE) { if (g.phase == League.Phase.CARD) toTitle(); else { paused = !paused; in.hold = false; in.move = 0; sfx.play(paused ? "ui_open" : "ui_close"); } return; }
        if (paused) { if (k == Input.Keys.Q) toTitle(); return; }
        if (g.phase == League.Phase.CARD) { if (k == Input.Keys.ENTER) { sfx.play("ui_select"); startNight(); } return; }
        switch (k) {
            case Input.Keys.C -> in.presses |= League.CALL;
            case Input.Keys.G -> in.presses |= League.GRIP;
            case Input.Keys.B -> in.presses |= League.BEER;
            case Input.Keys.N -> in.presses |= League.WATER;
            case Input.Keys.ENTER, Input.Keys.SPACE -> in.presses |= League.NEXT;
            default -> { }
        }
    }
    private void toTitle() { screen = Screen.TITLE; paused = false; sfx.track = 0; sfx.play("ui_back"); }

    @Override public void render() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), .05f);
        time += dt; noteAge += dt; shake = Math.max(0, shake - dt * 3);
        sfx.update(dt);
        if (screen == Screen.PLAY && !paused) update(dt);
        boolean hide = screen == Screen.PLAY && !paused && g.phase != League.Phase.CARD;
        if (hide != cursorHidden) { cursorHidden = hide; Gdx.graphics.setSystemCursor(hide ? Cursor.SystemCursor.None : Cursor.SystemCursor.Arrow); }
        camera(dt);
        ScreenUtils.clear(BG, true);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        world(dt);
        if (!clean) hud();
        if (shotFile != null && time >= shotAt) {
            Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(shotFile), p, 6, true); p.dispose(); Gdx.app.exit(); shotFile = null;
        }
    }

    // ---- game loop ----
    private void update(float dt) {
        if (bot == null) {
            boolean up = Gdx.input.isKeyPressed(Input.Keys.W) || Gdx.input.isKeyPressed(Input.Keys.UP), dn = Gdx.input.isKeyPressed(Input.Keys.S) || Gdx.input.isKeyPressed(Input.Keys.DOWN);
            in.move = (dn ? 1 : 0) - (up ? 1 : 0);
            if (Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)) in.move *= .25;
            in.hold = Gdx.input.isButtonPressed(Input.Buttons.LEFT) || Gdx.input.isKeyPressed(Input.Keys.SPACE);
            if (g.phase == League.Phase.READY || g.phase == League.Phase.SWING) {
                Ray r = cam.getPickRay(Gdx.input.getX(), Gdx.input.getY());
                if (r.direction.x > .01f) {
                    float k = -r.origin.x / r.direction.x;
                    in.aimY = MathUtils.clamp(r.origin.y + r.direction.y * k, .6f, 2.4f); in.aimZ = MathUtils.clamp(r.origin.z + r.direction.z * k, -.8f, .8f);
                }
            }
        }
        if (freeze > 0) { freeze -= dt; return; }
        boolean flying = g.phase == League.Phase.FLIGHT;
        acc += dt * (flying ? .38 : 1); // the throw itself plays in slow motion so you can see the turn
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
                sfx.play(e.a() >= 6 ? "stick2" : "stick"); chips(e); shake = .5f; freeze = .06f;
                String t = turns(g.axe.phase) + ", blade first";
                if (e.type() == League.Ev.BULL) { sfx.play("bull"); sfx.play("cheer", .6f, 1); say("BULLSEYE  6", t, GOLD); }
                else if (e.type() == League.Ev.KILLSHOT) { sfx.play("killshot"); sfx.play("cheer"); say("KILLSHOT  8", t, GOLD); shake = 1; }
                else if (e.type() == League.Ev.KILL_MISS) { sfx.play("aww"); say("Missed the killshot  0", String.format("It stuck, %.1f inches off. A called miss is worth nothing.", Axe.Board.killGap(g.axe.bitY, g.axe.bitZ) / Axe.IN), RED); }
                else say(e.a() == 0 ? "Outside the rings  0" : "Stuck  " + e.a(), t, e.a() == 0 ? MUTED : GREEN);
            }
            case BOUNCE -> {
                Axe.Hit h = g.axe.hit;
                sfx.play(h == Axe.Hit.HANDLE ? "handle" : h == Axe.Hit.TOE ? "toe" : h == Axe.Hit.FLOOR ? "floor" : "poll"); sfx.play("aww", .7f, 1);
                String why = switch (h) { case HANDLE -> "Handle got there first"; case TOE -> "Over-rotated, the tip skidded off"; case POLL -> "Back of the head got there first"; case CEILING -> "You hit the ceiling"; default -> "It hit the floor"; };
                say("Bounced  0", turns(g.axe.phase) + ". " + why + ".", RED);
                drop(mine, g.axe, 0);
            }
            case CALLED -> { sfx.play("called"); double q = coach(); say("KILLSHOT CALLED", Double.isNaN(q) ? "Hit the blue dot for 8. Anything else is 0." : q > 0 ? "The numbers agree with you." : "The numbers say you're showing off.", GOLD); }
            case UNCALLED -> { sfx.play("ui_back"); say("Call withdrawn", "Back to the bull.", MUTED); }
            case NO_CALLS -> { sfx.play("denied"); say("No calls left", "Two a match, plus one for every bounce.", RED); }
            case GRIP -> { sfx.play("ui_toggle"); say(e.a() == 1 ? "Two hands" : "One hand", e.a() == 1 ? "Steadier and slower to turn. The axe needs more room." : "Quicker turn. Stand closer.", TEXT); markerKey = 0; }
            case BEER -> { sfx.play("beer"); newMatch(); say("That's beer number " + e.a(), "Arm feels better. Hands feel worse.", GOLD); }
            case WATER -> { sfx.play("water"); newMatch(); say("Water", "Responsible. Boring. Responsible.", TEXT); }
            case THEIR_STICK -> sfx.play(e.a() >= 6 ? "bull" : "their_stick", .6f, 1);
            case THEIR_BOUNCE -> { sfx.play("floor", .6f, 1); drop(other, g.theirAxe, Art.THEIR_Z); }
            case SUDDEN -> { sfx.play("called"); say("TIED. SUDDEN DEATH", "Killshots only. Closest wins from the third round.", GOLD); }
            case WIN -> { sfx.play("win"); sfx.play("cheer"); endMatch(); }
            case LOSE -> { sfx.play("lose"); endMatch(); }
            case NIGHT_OVER -> { save.nights++; save.flush(); sfx.play("ui_reward"); sfx.track = 0; }
        }
    }
    private static String turns(double p) { return String.format("%.2f turns", p); }
    private void newMatch() { policy = new Policy(all(), g.rivalOdds()); mine.on = other.on = false; ghostN = 0; }
    private void endMatch() { if (g.won[g.match]) save.matchesWon++; else save.matchesLost++; save.bestMatch = Math.max(save.bestMatch, g.you); if (bot == null) save.flush(); }
    private java.util.List<League.Throw> all() { java.util.List<League.Throw> l = new java.util.ArrayList<>(save.history); l.addAll(g.log); return l; }
    /** Gain in match win chance from calling now, NaN if there's nothing to go on yet. */
    private double coach() {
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
    private void cameraGoal() {
        if (screen == Screen.TITLE || g == null) { float a = MathUtils.sin(time * .12f); wantPos.set(-3.0f + a * .25f, 1.75f, -6.4f); wantAt.set(-3.15f, 1.62f, 0); return; }
        float d = (float) (g.dist * Axe.FT);
        boolean side = save.sideCam && (g.phase == League.Phase.FLIGHT || (g.phase == League.Phase.SETTLE && g.t < .75));
        if (side) { wantPos.set(-d * .47f, 1.6f, -(d + 1.4f) / 1.02f); wantAt.set(-d * .47f, 1.5f, 0); }
        else if (g.phase == League.Phase.SETTLE) { wantPos.set(-2.3f, 1.65f, -.75f); wantAt.set(0, 1.5f, 0); }
        else if (g.phase == League.Phase.THEIRS) { wantPos.set(-d - 1.9f, 1.95f, -.1f); wantAt.set(0, 1.45f, 1.0f); }
        else if (g.phase == League.Phase.BAR) { wantPos.set(-6.2f, 1.6f, 1.4f); wantAt.set(-5, 1.45f, 5.5f); }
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
        if (shake > 0) cam.position.add(MathUtils.random(-.012f, .012f) * shake, MathUtils.random(-.012f, .012f) * shake, 0);
        cam.update();
    }

    private void world(float dt) {
        art.begin(cam);
        for (int i = 0; i < 26; i++) { float u = i / 25f, x = -8.5f + u * 8.4f; art.at(art.bulb, x, 3.1f - .16f * Math.abs(MathUtils.sin(u * 5 * MathUtils.PI)), -1.1f); art.at(art.bulb, x, 3.1f - .16f * Math.abs(MathUtils.sin(u * 5 * MathUtils.PI)), 3.05f); }
        if (screen == Screen.TITLE || g == null) { // one strobed throw that turns exactly one and a quarter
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
            // the rival: same axe, same physics, next board over
            int look = 0; for (int i = 0; i < League.CAST.length; i++) if (League.CAST[i] == g.rival()) look = i;
            double tx = -g.theirDist * Axe.FT, tz = Art.THEIR_Z;
            art.person(look, tx - .1, tz - .2);
            boolean their = g.phase == League.Phase.THEIRS;
            if (!their || g.t < .7 && g.theirAxe.hit == Axe.Hit.NONE && !g.theirDone) {
                double swing = their ? Math.toRadians(-100 + 92 * Math.min(1, g.t / .7)) : Math.toRadians(-25), rr = Axe.lever(false, g.axeScale), s = Math.sin(swing), c = Math.cos(swing);
                art.axe(art.arms[look], tx + Axe.PIVOT_X + (rr - .52) * s, Axe.PIVOT_Y + (rr - .52) * c, tz + .1, swing); art.axe(art.axe, tx + Axe.PIVOT_X + rr * s, Axe.PIVOT_Y + rr * c, tz + .1, swing);
            } else if (other.on) art.axe(art.axe, other.x, other.y, other.z, other.th);
            else art.axe(art.axe, g.theirAxe.x + (g.theirAxe.hit == Axe.Hit.STICK ? .03 : 0), g.theirAxe.y, g.theirAxe.z + tz, g.theirAxe.theta);
            for (float[] c : chips) if (c[6] > 0) { c[6] -= dt; c[4] -= 9.8f * dt; c[0] += c[3] * dt; c[1] += c[4] * dt; c[2] += c[5] * dt; if (c[1] > 0) art.at(art.chip, c[0], c[1], c[2]); }
            if (g.phase == League.Phase.FLIGHT || g.phase == League.Phase.SETTLE) for (int i = 0; i < ghostN; i++) art.axe(art.ghost, ghosts[i][0], ghosts[i][1], ghosts[i][2], ghosts[i][3]);
        }
        art.end();
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); Gdx.gl.glDisable(GL20.GL_CULL_FACE);
    }

    // ---- plain HUD. The designed menus replace this once the mockups are approved ----
    @Override public void resize(int w, int h) {
        ui.update(w, h, true);
        float s = Gdx.graphics.getBackBufferHeight() / 1080f;
        if (Math.abs(s - fontScale) < .01f) return;
        fontScale = s;
        FreeTypeFontGenerator b = new FreeTypeFontGenerator(Gdx.files.internal("fonts/Poppins-Bold.ttf")), m = new FreeTypeFontGenerator(Gdx.files.internal("fonts/Poppins-Medium.ttf"));
        int[] size = {24, 34, 56, 120};
        for (int i = 0; i < 4; i++) {
            if (fonts[i] != null) fonts[i].dispose();
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = Math.round(size[i] * s); p.minFilter = p.magFilter = Texture.TextureFilter.Linear; p.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "\u00b0\u00bc";
            fonts[i] = (i == 0 ? m : b).generateFont(p); fonts[i].getData().setScale(1 / s); fonts[i].setUseIntegerPositions(false);
        }
        b.dispose(); m.dispose();
    }
    private void text(int f, String s, float x, float y, Color c, int align) {
        gl.setText(fonts[f], s); float ox = align == Align.center ? gl.width / 2 : align == Align.right ? gl.width : 0;
        fonts[f].setColor(0, 0, 0, .55f * c.a); fonts[f].draw(sb, s, x - ox + 2, y - 2);
        fonts[f].setColor(c); fonts[f].draw(sb, s, x - ox, y);
    }
    private void box(float x, float y, float w, float h) { sr.setColor(PANEL); sr.rect(x, y, w, h); }
    private void shapes() { Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); sr.setProjectionMatrix(ui.getCamera().combined); sr.begin(ShapeRenderer.ShapeType.Filled); }
    private void words() { sr.end(); sb.setProjectionMatrix(ui.getCamera().combined); sb.begin(); }

    private void hud() {
        ui.apply();
        float W = ui.getWorldWidth(), H = ui.getWorldHeight();
        if (screen == Screen.MAP) { map(W, H); return; }
        if (screen == Screen.TITLE) {
            shapes(); box(W - 780, 0, 780, H); words();
            text(3, "Axes", W - 684, H - 120, TEXT, Align.left); text(3, "of Evil", W - 684, H - 240, TEXT, Align.left);
            text(1, "Enter   Start league night", W - 684, H - 460, GOLD, Align.left);
            text(0, "M   Phase map", W - 684, H - 530, TEXT, Align.left); text(0, "F11   Fullscreen", W - 684, H - 570, TEXT, Align.left); text(0, "Esc   Quit", W - 684, H - 610, TEXT, Align.left);
            text(0, save.nights == 0 ? "No nights played yet" : save.nights + " nights, " + save.matchesWon + " matches won, " + save.matchesLost + " lost, best match " + save.bestMatch, W - 684, 90, MUTED, Align.left);
            sb.end(); return;
        }
        if (g.phase == League.Phase.CARD) { card(W, H); return; }
        if (g.phase == League.Phase.BAR) bar(W, H); else if (g.phase == League.Phase.RESULT) result(W, H); else lane(W, H);
        if (paused) {
            shapes(); sr.setColor(.06f, .04f, .02f, .8f); sr.rect(0, 0, W, H); words();
            text(2, "Paused", W / 2, H / 2 + 180, TEXT, Align.center);
            String[] l = {"Esc   Keep throwing", "M   Phase map", "H   Release marker: " + (save.marker ? "on" : "off"), "V   Side camera: " + (save.sideCam ? "on" : "off"), "[ ]   Volume: " + Math.round(save.sound * 100) + "%", "Q   Leave league night"};
            for (int i = 0; i < l.length; i++) text(0, l[i], W / 2, H / 2 + 80 - i * 44, i == 0 ? GOLD : TEXT, Align.center);
            sb.end();
        }
    }

    private void lane(float W, float H) {
        boolean aim = g.phase == League.Phase.READY || g.phase == League.Phase.SWING;
        boolean kill = g.called || g.sudden > 0;
        float cx = 270, cy = 230, r = 150;
        // the marker assumes the book axe, not tonight's, so it's a starting point and not the answer
        if (aim) { int key = Float.floatToIntBits((float) (in.aimY + g.dist * 100)); if (key != markerKey) { markerKey = key; marker = Math.toDegrees(Axe.angleFor(in.aimY, g.dist, g.two, 1)); } }
        shapes();
        box(96, H - 200, 520, 136); box(96, 64, 350, 350); box(96, 430, 350, 380);
        // swing arc: 0 is straight up, the board is to the right
        for (int d = (int) League.ARM_BACK; d < League.ARM_END; d += 2) { arc(cx, cy, r, d, 14, MUTED, .35f); }
        if (save.marker && aim) for (double d = marker - 2; d <= marker + 2; d += 1) arc(cx, cy, r, d, 26, kill ? GOLD : GREEN, 1);
        if (!Double.isNaN(g.lastRelease)) arc(cx, cy, r - 16, g.lastRelease, 12, TEXT, .8f);
        double arm = g.phase == League.Phase.SWING ? g.arm : g.phase == League.Phase.READY ? League.ARM_BACK : g.lastRelease;
        double a = Math.toRadians(arm); sr.setColor(TEXT); sr.rectLine(cx, cy, cx + (float) Math.sin(a) * (r + 12), cy + (float) Math.cos(a) * (r + 12), 5); sr.circle(cx, cy, 9, 20);
        sr.setColor(BG); sr.rect(cx - 130, 92, 260, 12); sr.setColor(g.tired > .6 ? RED : g.tired > .3 ? GOLD : GREEN); sr.rect(cx - 130, 92, 260 * (float) g.tired, 12);
        // rotation dial: the axe as seen from the side, green where the blade bites
        float dx = cx, dy = 618; sr.setColor(BG); sr.circle(dx, dy, 112, 48);
        sr.setColor(GREEN.r, GREEN.g, GREEN.b, .55f); sr.arc(dx, dy, 112, 90 - 32, 32 + 20.7f, 16);
        double th = g.phase == League.Phase.SWING ? Math.toRadians(g.arm) : g.phase == League.Phase.READY ? Math.toRadians(-12) : g.axe.theta;
        float ux = (float) Math.sin(th), uy = (float) Math.cos(th), bx = uy, by = -ux, q = 260, ox = dx + ux * .30f * q, oy = dy + uy * .30f * q; // pivots on the end of the handle, so the head points at the green
        sr.setColor(WOOD); sr.rectLine(dx, dy, ox + ux * .045f * q, oy + uy * .045f * q, 9);
        sr.setColor(TEXT); float ex = ox + bx * .10f * q, ey = oy + by * .10f * q;
        sr.triangle(ox - ux * .012f * q, oy - uy * .012f * q, ex + ux * .065f * q, ey + uy * .065f * q, ex - ux * .035f * q, ey - uy * .035f * q);
        sr.triangle(ox - ux * .012f * q, oy - uy * .012f * q, ox + ux * .045f * q, oy + uy * .045f * q, ex + ux * .065f * q, ey + uy * .065f * q);
        if (aim && !paused) { // crosshair, drawn where the throw is really aimed
            v3.set(0, (float) g.aimY, (float) g.aimZ); cam.project(v3, 0, 0, W, H);
            sr.setColor(kill ? GOLD : TEXT); float s = 16; for (int i = 0; i < 4; i++) { float ax = MathUtils.cosDeg(i * 90), ay = MathUtils.sinDeg(i * 90); sr.rectLine(v3.x + ax * 7, v3.y + ay * 7, v3.x + ax * s * 1.5f, v3.y + ay * s * 1.5f, 3); }
        }
        words();
        text(0, "You", 120, H - 84, MUTED, Align.left); text(0, g.rival().name(), 260, H - 84, MUTED, Align.left);
        text(2, "" + g.you, 120, H - 116, TEXT, Align.left); text(2, "" + g.them, 260, H - 116, TEXT, Align.left);
        text(0, g.sudden > 0 ? "Sudden death " + g.sudden : "Match " + (g.match + 1) + ", throw " + (g.num + 1) + "/10", 600, H - 120, GOLD, Align.right);
        text(0, "Calls left: " + g.calls, 600, H - 154, MUTED, Align.right);
        text(0, "Arm", cx - 130, 140, MUTED, Align.left); text(0, g.beers + (g.beers == 1 ? " beer" : " beers"), cx + 130, 140, MUTED, Align.right);
        text(1, aim ? String.format("%.1f ft", g.dist) : turns(g.phase == League.Phase.FLIGHT ? g.axe.turns() : g.axe.phase), dx, 484, TEXT, Align.center);
        text(0, g.axeName + ", " + (g.two ? "two hands" : "one hand"), dx, 790, MUTED, Align.center);
        if (aim) {
            text(0, "W/S step   G grip   C call killshot   hold and let go to throw", W / 2, 84, MUTED, Align.center);
            double q2 = coach();
            if (!Double.isNaN(q2)) text(0, String.format("Killshot: you'd land %.0f%%, need %.0f%%. Calling it %s your win chance %.1f%%.", policy.kill * 100, policy.breakEven() * 100, q2 >= 0 ? "raises" : "cuts", Math.abs(q2) * 100), W / 2, 124, q2 > 0 ? GREEN : MUTED, Align.center);
            if (g.sudden > 0) text(1, "Killshots only", W / 2, 170, GOLD, Align.center); else if (g.called) text(1, "KILLSHOT CALLED", W / 2, 170, GOLD, Align.center);
        }
        if (g.phase == League.Phase.THEIRS) { text(1, g.rival().name() + (g.theirCalled ? " calls a killshot" : ""), W / 2, H - 100, TEXT, Align.center); if (g.theirDone) text(2, g.theirAxe.hit == Axe.Hit.STICK ? "" + g.theirScore : "Bounced  0", W / 2, H - 150, g.theirScore > 0 ? TEXT : RED, Align.center); }
        else if (noteAge < 2.6f) { text(2, note, W / 2, H - 100, noteColor, Align.center); text(0, sub, W / 2, H - 170, TEXT, Align.center); }
        sb.end();
    }
    private void arc(float cx, float cy, float r, double deg, float len, Color c, float a) {
        float s = (float) Math.sin(Math.toRadians(deg)), k = (float) Math.cos(Math.toRadians(deg));
        sr.setColor(c.r, c.g, c.b, a); sr.rectLine(cx + s * r, cy + k * r, cx + s * (r + len), cy + k * (r + len), 5);
    }

    private void bar(float W, float H) {
        shapes(); box(W / 2 - 520, 64, 1040, 400); words();
        text(2, g.match == 0 ? "First up: " + g.rival().name() : "Next: " + g.rival().name(), W / 2, 430, TEXT, Align.center);
        text(0, g.rival().line(), W / 2, 350, MUTED, Align.center);
        text(0, "House axe tonight: " + g.axeName + ". Nobody knows how it turns.", W / 2, 310, MUTED, Align.center);
        text(1, "B   Beer", W / 2 - 250, 240, GOLD, Align.center); text(0, "Big rest for your arm, shakier hands all night", W / 2 - 250, 190, TEXT, Align.center);
        text(1, "N   Water", W / 2 + 250, 240, TEXT, Align.center); text(0, "Small rest, sobers you up one beer", W / 2 + 250, 190, TEXT, Align.center);
        text(0, String.format("Arm %.0f%% tired, %d %s", g.tired * 100, g.beers, g.beers == 1 ? "beer" : "beers"), W / 2, 115, MUTED, Align.center);
        sb.end();
    }
    private void result(float W, float H) {
        shapes(); box(W / 2 - 420, H / 2 - 160, 840, 340); words();
        text(2, g.won[g.match] ? "You beat " + g.rival().name() : g.rival().name() + " wins", W / 2, H / 2 + 140, g.won[g.match] ? GOLD : RED, Align.center);
        text(3, g.you + " - " + g.them, W / 2, H / 2 + 60, TEXT, Align.center);
        text(0, "Enter", W / 2, H / 2 - 110, MUTED, Align.center); sb.end();
    }

    /** Every throw: stance across, rotation at impact up, so a wrong stance shows as a cloud off the green band. */
    private void card(float W, float H) {
        if (card == null) { card = new Card(g.log, g.axeScale); if (bot == null && !jumpToCard) { save.history.addAll(g.log); save.flush(); } }
        shapes(); sr.setColor(BG.r, BG.g, BG.b, .93f); sr.rect(0, 0, W, H);
        float px = 170, py = 420, pw = 900, ph = 430;
        double d0 = 99, d1 = 0; for (League.Throw t : g.log) { d0 = Math.min(d0, t.dist()); d1 = Math.max(d1, t.dist()); }
        if (!Double.isNaN(card.shouldStand)) { d0 = Math.min(d0, card.shouldStand); d1 = Math.max(d1, card.shouldStand); }
        d0 = Math.floor(d0 - .4); d1 = Math.ceil(d1 + .4);
        double lo = .75, hi = 1.75; boolean far = card.avgStance > 17; if (far) { lo++; hi++; }
        sr.setColor(PANEL); sr.rect(px, py, pw, ph);
        double mid = far ? 2.25 : 1.25;
        sr.setColor(GREEN.r, GREEN.g, GREEN.b, .28f); sr.rect(px, py + (float) ((mid - 20.7 / 360 - lo) / (hi - lo)) * ph, pw, (float) ((52.7 / 360) / (hi - lo)) * ph);
        float sx = px + (float) ((card.shouldStand - d0) / (d1 - d0)) * pw, ax = px + (float) ((card.avgStance - d0) / (d1 - d0)) * pw;
        sr.setColor(MUTED); sr.rect(ax - 1, py, 2, ph); sr.setColor(GOLD); sr.rect(sx - 2, py, 4, ph);
        for (League.Throw t : g.log) {
            float x = px + (float) ((t.dist() - d0) / (d1 - d0)) * pw, y = py + (float) MathUtils.clamp((t.phase() - lo) / (hi - lo), .02, .98) * ph;
            sr.setColor(t.stuck() ? GREEN : RED); if (t.stuck()) sr.circle(x, y, 9, 20); else { sr.rectLine(x - 8, y - 8, x + 8, y + 8, 4); sr.rectLine(x - 8, y + 8, x + 8, y - 8, 4); }
        }
        float cw = (W - 340) / 11f;
        for (League.Throw t : g.log) if (t.num() < 10) { float x = 170 + (t.num() + 1) * cw, y = 270 - t.match() * 96; sr.setColor(t.score() >= 6 ? WOOD : PANEL); sr.rect(x + 4, y, cw - 8, 88); sr.setColor(t.stuck() ? GREEN : RED); sr.rect(x + 4, y, cw - 8, 5); }
        words();
        text(2, "League Night Card", 170, H - 64, TEXT, Align.left);
        text(0, g.wins() + " of 3 matches won with " + g.axeName, 170, H - 136, MUTED, Align.left);
        text(0, "Turns at impact", px, py + ph + 34, MUTED, Align.left);
        text(0, mid + "", px - 14, py + (float) ((mid - lo) / (hi - lo)) * ph + 9, TEXT, Align.right);
        for (double d = d0; d <= d1; d++) text(0, (int) d + " ft", px + (float) ((d - d0) / (d1 - d0)) * pw, py - 12, MUTED, Align.center);
        float rx = 1140;
        text(0, "You stood at", rx, H - 250, MUTED, Align.left); text(2, String.format("%.1f ft", card.avgStance), rx, H - 284, TEXT, Align.left);
        text(0, "Your throws belong at", rx + 330, H - 250, MUTED, Align.left); text(2, Double.isNaN(card.shouldStand) ? "no idea" : String.format("%.1f ft", card.shouldStand), rx + 330, H - 284, GOLD, Align.left);
        text(0, Double.isNaN(card.cluster) ? "Nothing stuck. Nothing at all." : String.format("Most of your sticks came from %.1f ft", card.cluster), rx, H - 372, TEXT, Align.left);
        text(0, String.format("%d of %d stuck, %d bulls, %d of %d killshots", card.sticks, card.throwsN, card.bulls, card.kills, card.killCalls), rx, H - 420, TEXT, Align.left);
        Policy p = policy; if (p == null || p.samples < 30) p = policy = new Policy(jumpToCard || bot != null ? g.log : save.history, g.rivalOdds());
        if (p.ready()) {
            text(0, String.format("A throw at the bull is worth %.1f points", p.evBull), rx, H - 490, TEXT, Align.left);
            text(0, String.format("A called killshot is worth %.1f", p.evKill), rx, H - 528, TEXT, Align.left);
            text(0, p.evKill > p.evBull ? "Call every one you're given." : "Calling one early is showing off.", rx, H - 566, GOLD, Align.left);
        }
        text(0, "Enter   Another night        Esc   Title", W - 170, H - 84, MUTED, Align.right);
        for (int m = 0; m < 3; m++) { text(0, m == g.match || m < 3 ? shortName(g.rivals[m].name()) : "", 170, 342 - m * 96, TEXT, Align.left); text(0, g.yours[m] + " - " + g.theirs[m], 170, 310 - m * 96, g.won[m] ? GOLD : MUTED, Align.left); }
        for (League.Throw t : g.log) if (t.num() < 10) {
            float x = 170 + (t.num() + 1) * cw, y = 270 - t.match() * 96;
            text(1, "" + t.score(), x + 18, y + 72, TEXT, Align.left); text(0, "" + t.running(), x + cw - 18, y + 72, MUTED, Align.right); text(0, String.format("%.2f", t.phase()), x + 18, y + 34, t.stuck() ? TEXT : RED, Align.left);
        }
        sb.end();
    }
    private static String shortName(String s) { String[] w = s.split(" "); return s.length() <= 9 ? s : w[w.length - 1].length() < 8 && w[0].length() > 5 ? w[0] : w[0] + (w[0].length() < 5 && w.length > 1 && w[1].length() < 6 ? " " + w[1] : ""); }

    private void map(float W, float H) {
        Sweep s = maps[mapGrip];
        shapes(); sr.setColor(BG); sr.rect(0, 0, W, H);
        float x0 = 200, y0 = 260, w = W - 340, h = 560, cw = w / s.nd, ch = h / s.na;
        for (int d = 0; d < s.nd; d++) for (int i = 0; i < s.na; i++) if (s.cell[d][i] != Sweep.OFF) { Color.rgba8888ToColor(v, (Sweep.RGB[s.cell[d][i]] << 8) | 0xFF); sr.setColor(v); sr.rect(x0 + d * cw, y0 + h - (i + 1) * ch, cw + .5f, ch + .5f); }
        for (int d = 0; d < s.nd; d++) { sr.setColor(s.dead[d] ? RED : GREEN); sr.rect(x0 + d * cw, y0 - 14, cw + .5f, 10); }
        if (g != null) { sr.setColor(TEXT); sr.rect(x0 + (float) ((g.dist - Sweep.FROM) / (Sweep.TO - Sweep.FROM)) * w - 1, y0, 3, h); }
        String[] k = {"sticks and scores", "sticks outside the rings", "handle first", "back of head first", "skids off"}; int[] kc = {5, 4, 1, 2, 3};
        for (int i = 0; i < 5; i++) { Color.rgba8888ToColor(v, (Sweep.RGB[kc[i]] << 8) | 0xFF); sr.setColor(v); sr.rect(x0 + i * 320, 150, 26, 26); }
        words();
        text(2, mapGrip == 0 ? "Phase map, one hand" : "Phase map, two hands", x0, H - 64, TEXT, Align.left);
        text(0, "Every stance against every release. Red under the chart means no timing can save you. Book axe, not tonight's.", x0, H - 140, MUTED, Align.left);
        text(0, "G   other grip        Esc   back", W - 140, H - 84, MUTED, Align.right);
        for (int ft = 6; ft <= 24; ft += 2) text(0, ft + " ft", x0 + (float) ((ft - Sweep.FROM) / (Sweep.TO - Sweep.FROM)) * w, y0 - 26, MUTED, Align.center);
        text(0, "early", x0 - 16, y0 + h, MUTED, Align.right); text(0, "late", x0 - 16, y0 + 24, MUTED, Align.right);
        for (int i = 0; i < 5; i++) text(0, k[i], x0 + i * 320 + 36, 173, TEXT, Align.left);
        sb.end();
    }
    private final Color v = new Color();

    @Override public void dispose() { if (bot == null) save.flush(); sfx.dispose(); art.dispose(); sb.dispose(); sr.dispose(); for (BitmapFont f : fonts) if (f != null) f.dispose(); }
}

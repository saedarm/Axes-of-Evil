package com.saedarm.axesofevil;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.*;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

/**
 * Immediate-mode widgets: if (ui.button(...)) { ... }. Handles focus, mouse, keyboard, hover, sounds and the screen slide-in.
 * Coordinates match the mockups: 1920x1080, measured from the top left. W and H grow on wider or taller windows.
 */
final class Ui {
    enum Style { HERO, LIST, QUIET, SECOND, DANGER }

    float W = 1920, H = 1080;
    final Color tmp = new Color();
    /** Set by the key handler, cleared at the end of every frame. */
    boolean up, down, left, right, confirm, back, tabPrev, tabNext, click;
    /** True when left and right also move between buttons (a row of buttons, a dialog). */
    boolean sideways;
    /** False draws widgets without letting them react, for whatever sits behind a dialog. */
    boolean active = true;

    private final ExtendViewport view = new ExtendViewport(1920, 1080);
    private final SpriteBatch sb = new SpriteBatch();
    private final ShapeRenderer sr = new ShapeRenderer();
    private final BitmapFont[] fonts = new BitmapFont[Theme.F.values().length];
    private final GlyphLayout gl = new GlyphLayout();
    private final Save save; private final Sfx sfx; private final Pad pad;
    private float fontScale, dt, entered, alpha = 1;
    private int items, mode; // mode: 0 nothing open, 1 shapes, 2 text
    private String screen = "", focus;
    private final ObjectMap<String, String> remembered = new ObjectMap<>();
    private final ObjectFloatMap<String> glow = new ObjectFloatMap<>();
    private Array<String> last = new Array<>(), now = new Array<>();
    private float focusAge;
    private final Vector2 mouse = new Vector2(), oldMouse = new Vector2(-1, -1);
    private boolean mouseMoved;

    Ui(Save save, Sfx sfx, Pad pad) { this.save = save; this.sfx = sfx; this.pad = pad; }

    void resize(int w, int h) {
        view.update(w, h, true); W = view.getWorldWidth(); H = view.getWorldHeight();
        float s = Gdx.graphics.getBackBufferHeight() / H;
        if (Math.abs(s - fontScale) < .01f) return;
        fontScale = s; // real pixel size, so text is sharp at any resolution
        ObjectMap<String, FreeTypeFontGenerator> gens = new ObjectMap<>();
        for (Theme.F f : Theme.F.values()) {
            if (!gens.containsKey(f.file)) gens.put(f.file, new FreeTypeFontGenerator(Gdx.files.internal("fonts/" + f.file + ".ttf")));
            FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
            p.size = Math.round(f.size * s); p.minFilter = p.magFilter = Texture.TextureFilter.Linear;
            p.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "\u00bc";
            if (fonts[f.ordinal()] != null) fonts[f.ordinal()].dispose();
            BitmapFont b = fonts[f.ordinal()] = gens.get(f.file).generateFont(p);
            b.getData().setScale(1 / s); b.setUseIntegerPositions(false);
        }
        for (FreeTypeFontGenerator x : gens.values()) x.dispose();
    }

    // ---- frame ----
    void begin(String name, float dt) {
        this.dt = dt; view.apply(); items = 0; mode = 0; alpha = 1; active = true;
        Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        mouse.set(Gdx.input.getX(), Gdx.input.getY()); view.unproject(mouse); mouse.y = H - mouse.y;
        mouseMoved = oldMouse.x >= 0 && mouse.dst2(oldMouse) > .5f; oldMouse.set(mouse); if (mouseMoved || click) pad.active = false;
        entered += dt; focusAge += dt;
        if (!name.equals(screen)) {
            if (focus != null) remembered.put(screen, focus);
            screen = name; focus = remembered.get(name); entered = 0; focusAge = 0; last.clear();
        }
        int step = up || (sideways && left) ? -1 : down || (sideways && right) ? 1 : 0;
        if (step != 0 && last.size > 0) setFocus(last.get(Math.floorMod(last.indexOf(focus, false) + step, last.size)));
        now.clear();
    }
    void end() {
        flush();
        if (now.size > 0 && !now.contains(focus, false)) { focus = now.first(); focusAge = 0; }
        Array<String> t = last; last = now; now = t;
        up = down = left = right = confirm = back = tabPrev = tabNext = click = false; sideways = false;
    }
    String focused() { return focus; }
    /** Forget where focus was on a screen, so a dialog always opens on its safe button. */
    void forget(String name) { remembered.remove(name); if (screen.equals(name)) screen = ""; }
    private void setFocus(String id) { if (!id.equals(focus)) { focus = id; focusAge = 0; sfx.play("ui_move"); } }

    /** Slide and fade for the next item in a list. Returns how far left to draw it. */
    private float enter() {
        float t = MathUtils.clamp((entered - items++ * .03f) / .22f, 0, 1), e = Interpolation.pow3Out.apply(t);
        alpha = e; return save.reduceMotion ? 0 : (1 - e) * -40;
    }
    /** Registers a widget and says whether it has focus. */
    private boolean focused(String id, float x, float y, float w, float h) {
        if (!active) return false;
        now.add(id);
        if (over(x, y, w, h) && (mouseMoved || click)) setFocus(id);
        return id.equals(focus);
    }
    boolean over(float x, float y, float w, float h) { return mouse.x >= x && mouse.x < x + w && mouse.y >= y && mouse.y < y + h; }
    private float glow(String id, boolean on) {
        String k = screen + id; float a = glow.get(k, 0);
        a += ((on ? 1 : 0) - a) * (1 - (float) Math.pow(.001, dt / (on ? .09 : .12)));
        glow.put(k, a); return a;
    }

    // ---- widgets ----
    boolean button(String id, String label, float x, float y, float w, float h, Style s) {
        boolean f = focused(id, x, y, w, h), hit = f && (confirm || (click && over(x, y, w, h)));
        float g = glow(id, f), dx = enter() + (s == Style.HERO || s == Style.LIST || s == Style.QUIET ? g * 6 : 0);
        boolean solid = s == Style.HERO || s == Style.SECOND || s == Style.DANGER;
        if (g > .02f) { glowBox(x + dx, y, w, h, g); if (!solid) round(x + dx, y, w, h, Theme.SURFACE, g); }
        if (solid) round(x + dx, y, w, h, tmp.set(s == Style.HERO ? Theme.PRIMARY : s == Style.DANGER ? Theme.DANGER : Theme.SECONDARY).lerp(Theme.TEXT, g * .08f), 1);
        if (f && (s == Style.HERO || s == Style.LIST || s == Style.QUIET)) stuckAxe(x + dx, y + h / 2);
        Theme.F font = s == Style.HERO ? Theme.F.B38 : s == Style.DANGER ? Theme.F.B32 : Theme.F.P32;
        if (s == Style.SECOND || s == Style.DANGER) textMid(font, label, x + w / 2, y + h / 2, Theme.TEXT, Align.center);
        else textMid(font, label, x + dx + 32, y + h / 2, s == Style.QUIET && !f ? Theme.MUTED : Theme.TEXT, Align.left);
        alpha = 1;
        if (hit) { sfx.play(s == Style.QUIET || s == Style.SECOND ? "ui_back" : "ui_select"); confirm = click = false; }
        return hit;
    }

    /** A settings row with a value on the right. Returns -1, 0 or 1: which way it was changed. */
    int row(String id, String label, String value, float x, float y, float w, float h) {
        boolean f = focused(id, x, y, w, h); rowBox(id, label, x, y, w, h, f);
        textMid(Theme.F.P28, value, x + w - 24, y + h / 2, f ? Theme.ACCENT : Theme.TEXT, Align.right); alpha = 1;
        int d = !f ? 0 : left ? -1 : right || confirm || (click && over(x, y, w, h)) ? 1 : 0;
        if (d != 0) { sfx.play("ui_toggle"); confirm = click = left = right = false; }
        return d;
    }
    boolean toggle(String id, String label, boolean on, float x, float y, float w, float h) { return (row(id, label, on ? "On" : "Off", x, y, w, h) != 0) != on; }

    float slider(String id, String label, float v, float x, float y, float w, float h) {
        boolean f = focused(id, x, y, w, h); rowBox(id, label, x, y, w, h, f);
        float tw = 360, tx = x + w - 120 - tw, ty = y + h / 2 - 5, old = v;
        round(tx, ty, tw, 10, 5, Theme.BG, 1); if (v > .01f) round(tx, ty, Math.max(10, tw * v), 10, 5, Theme.PRIMARY, 1);
        shapes(); col(f ? Theme.ACCENT : Theme.TEXT, 1); sr.circle(tx + tw * v, H - ty - 5, f ? 13 : 10, 24);
        if (f && left) v -= .05f; if (f && right) v += .05f;
        if (f && Gdx.input.isButtonPressed(Input.Buttons.LEFT) && over(tx - 20, y, tw + 40, h)) v = Math.round((mouse.x - tx) / tw * 20) / 20f;
        v = MathUtils.clamp(Math.round(v * 20) / 20f, 0, 1);
        textMid(Theme.F.P28, Math.round(v * 100) + "%", x + w - 24, y + h / 2, f ? Theme.ACCENT : Theme.TEXT, Align.right); alpha = 1;
        if (v != old) sfx.play("ui_slider", 1, .7f + v);
        return v;
    }
    private void rowBox(String id, String label, float x, float y, float w, float h, boolean f) {
        float g = glow(id, f), dx = enter();
        if (g > .02f) { glowBox(x, y, w, h, g); round(x, y, w, h, Theme.SURFACE, g); }
        if (f) stuckAxe(x, y + h / 2);
        textMid(Theme.F.P28, label, x + dx + 24, y + h / 2, Theme.TEXT, Align.left);
    }

    int tabs(String[] names, int on, float x, float y) {
        int pick = on;
        for (int i = 0; i < names.length; i++) {
            float w = width(Theme.F.P28, names[i]); boolean o = active && over(x - 12, y - 12, w + 24, 60);
            if (o && click) { pick = i; click = false; }
            text(Theme.F.P28, names[i], x, y, i == on ? Theme.TEXT : o ? Theme.ACCENT : Theme.MUTED, Align.left);
            if (i == on) rect(x, y + 36, w, 4, Theme.PRIMARY, 1);
            x += w + 48;
        }
        if (active && tabPrev) pick = Math.floorMod(on - 1, names.length);
        if (active && tabNext) pick = (on + 1) % names.length;
        if (pick != on) { sfx.play("ui_toggle"); entered = 0; last.clear(); focus = null; }
        return pick;
    }

    /** Key hints along the bottom right. Pairs of key, what it does. */
    void prompts(String... p) {
        if (!active) return; // the dialog in front shows its own
        if (pad.active) for (int i = 0; i < p.length; i += 2) p[i] = switch (p[i]) { case "Enter" -> "A"; case "Esc" -> "B"; case "Q E" -> "LB RB"; default -> p[i]; };
        float x = W - 96;
        for (int i = p.length - 2; i >= 0; i -= 2) {
            float tw = width(Theme.F.P24, p[i + 1]), kw = width(Theme.F.B24, p[i]) + 28;
            textMid(Theme.F.P24, p[i + 1], x, H - 82, Theme.MUTED, Align.right); x -= tw + 12 + kw;
            round(x, H - 100, kw, 36, Theme.MUTED, .9f); round(x + 2, H - 98, kw - 4, 32, 4, Theme.BG, 1);
            textMid(Theme.F.B24, p[i], x + kw / 2, H - 82, Theme.TEXT, Align.center); x -= 32;
        }
    }

    /** The focused item has an axe in it. It makes a quick turn on the way in. */
    private void stuckAxe(float edge, float y) {
        float t = save.reduceMotion ? 1 : Interpolation.pow2In.apply(MathUtils.clamp(focusAge / .13f, 0, 1));
        axe(edge - 22 - (1 - t) * 60, y + 4, 8 - (1 - t) * 130, 190, 1);
    }
    /** Side view of the axe around its balance point. deg 0 = head up, blade to the right. size = pixels per metre. */
    void axe(float cx, float cyTop, float deg, float size, float a) {
        shapes(); float cy = H - cyTop, s = MathUtils.sinDeg(deg), c = MathUtils.cosDeg(deg);
        col(Theme.HANDLE, a); sr.rectLine(cx - s * .30f * size, cy - c * .30f * size, cx + s * .045f * size, cy + c * .045f * size, .034f * size);
        col(Theme.TEXT, a);
        float[][] p = {{-.045f, .034f}, {.035f, .036f}, {.10f, .075f}, {.112f, .015f}, {.10f, -.05f}, {.035f, -.014f}, {-.045f, -.012f}}; // {toward blade, along handle}
        for (int i = 1; i < p.length - 1; i++) sr.triangle(ax(p[0], cx, s, c, size), ay(p[0], cy, s, c, size), ax(p[i], cx, s, c, size), ay(p[i], cy, s, c, size), ax(p[i + 1], cx, s, c, size), ay(p[i + 1], cy, s, c, size));
    }
    private static float ax(float[] p, float cx, float s, float c, float z) { return cx + (p[1] * s + p[0] * c) * z; }
    private static float ay(float[] p, float cy, float s, float c, float z) { return cy + (p[1] * c - p[0] * s) * z; }

    // ---- drawing ----
    ShapeRenderer shapes() { if (mode != 1) { flush(); Gdx.gl.glEnable(GL20.GL_BLEND); Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA); sr.setProjectionMatrix(view.getCamera().combined); sr.begin(ShapeRenderer.ShapeType.Filled); mode = 1; } return sr; }
    private void words() { if (mode != 2) { flush(); sb.setProjectionMatrix(view.getCamera().combined); sb.begin(); mode = 2; } }
    private void flush() { if (mode == 1) sr.end(); else if (mode == 2) sb.end(); mode = 0; }
    void col(Color c, float a) { sr.setColor(c.r, c.g, c.b, a * alpha); }

    void rect(float x, float y, float w, float h, Color c, float a) { shapes(); col(c, a); sr.rect(x, H - y - h, w, h); }
    void round(float x, float y, float w, float h, Color c, float a) { round(x, y, w, h, Theme.R, c, a); }
    void round(float x, float y, float w, float h, float r, Color c, float a) {
        shapes(); col(c, a); y = H - y - h; r = Math.min(r, Math.min(w, h) / 2);
        sr.rect(x + r, y, w - 2 * r, h); sr.rect(x, y + r, r, h - 2 * r); sr.rect(x + w - r, y + r, r, h - 2 * r);
        sr.arc(x + r, y + r, r, 180, 90, 8); sr.arc(x + w - r, y + r, r, 270, 90, 8); sr.arc(x + w - r, y + h - r, r, 0, 90, 8); sr.arc(x + r, y + h - r, r, 90, 90, 8);
    }
    private void glowBox(float x, float y, float w, float h, float a) { shadow(x, y, w, h, a); round(x - 3, y - 3, w + 6, h + 6, 9, Theme.ACCENT, a); }
    private void shadow(float x, float y, float w, float h, float a) { for (int i = 3; i > 0; i--) round(x - i * 5, y - i * 5 + 8, w + i * 10, h + i * 10, 6 + i * 5, Theme.BLACK, .11f * a); }
    void panel(float x, float y, float w, float h, float a) { shadow(x, y, w, h, 1); round(x, y, w, h, Theme.SURFACE, a); rect(x + 6, y, w - 12, 1, Theme.TEXT, .12f); }
    /** Darkens the screen from a at the left edge to b at the right. */
    void shade(float x, float w, float a, float b) {
        shapes(); Color c = Theme.BG; Color l = new Color(c.r, c.g, c.b, a), r = new Color(c.r, c.g, c.b, b); sr.rect(x, 0, w, H, l, r, r, l);
    }

    float width(Theme.F f, String s) { gl.setText(fonts[f.ordinal()], s); return gl.width; }
    /** y is the top of the capital letters. */
    void text(Theme.F f, String s, float x, float y, Color c, int align) {
        words(); BitmapFont b = fonts[f.ordinal()]; gl.setText(b, s);
        b.setColor(c.r, c.g, c.b, c.a * alpha); b.draw(sb, s, x - (align == Align.center ? gl.width / 2 : align == Align.right ? gl.width : 0), H - y);
    }
    void textMid(Theme.F f, String s, float x, float cy, Color c, int align) { text(f, s, x, cy - fonts[f.ordinal()].getCapHeight() / 2, c, align); }
    /** Wrapped text. Returns its height. */
    float wrap(Theme.F f, String s, float x, float y, float w, Color c) {
        words(); BitmapFont b = fonts[f.ordinal()]; b.setColor(c.r, c.g, c.b, c.a * alpha); return b.draw(sb, s, x, H - y, w, Align.left, true).height;
    }
    void pair(String l, String r, float x, float y, float w, Color c) { text(Theme.F.P26, l, x, y, Theme.TEXT, Align.left); text(Theme.F.P26, r, x + w, y, c, Align.right); }

    void dispose() { sb.dispose(); sr.dispose(); for (BitmapFont f : fonts) if (f != null) f.dispose(); }
}

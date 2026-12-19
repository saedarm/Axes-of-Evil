package com.saedarm.axesofevil;

import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.attributes.*;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.environment.PointLight;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.graphics.g3d.utils.*;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.*;

/** Every model, built in code. Instances are pooled per model so drawing allocates nothing. */
public final class Art implements Disposable {
    static final long PN = Usage.Position | Usage.Normal, PNT = PN | Usage.TextureCoordinates;
    public static final float THEIR_Z = 1.95f;

    private final ModelBuilder mb = new ModelBuilder();
    private final Array<Disposable> junk = new Array<>();
    private final ModelBatch batch;
    private final Environment env = new Environment();
    private final ObjectMap<Model, Array<ModelInstance>> pool = new ObjectMap<>();
    private final ObjectIntMap<Model> used = new ObjectIntMap<>();
    private final ModelInstance room;
    public final Model axe, ghost, arm, bulb, chip, blob;
    public final Model[] arms;
    private final Model[] bodies;

    public Art() {
        DefaultShader.Config c = new DefaultShader.Config();
        c.numDirectionalLights = 1; c.numPointLights = 3;
        batch = new ModelBatch(new DefaultShaderProvider(c));
        env.set(new ColorAttribute(ColorAttribute.AmbientLight, .42f, .36f, .32f, 1));
        env.add(new DirectionalLight().set(.50f, .44f, .36f, .55f, -.75f, .35f));
        env.add(new PointLight().set(1f, .72f, .42f, -1.1f, 2.9f, 0, 1.5f));
        env.add(new PointLight().set(1f, .72f, .42f, -1.1f, 2.9f, THEIR_Z, 1.2f));
        env.add(new PointLight().set(1f, .5f, .25f, -5f, 2.8f, 2.6f, 3.6f));
        room = new ModelInstance(buildRoom());
        axe = buildAxe(false); ghost = buildAxe(true);
        arm = buildArm(0x9E2F2A);
        bulb = keep(mb.createSphere(.07f, .07f, .07f, 10, 8, new Material(ColorAttribute.createDiffuse(0, 0, 0, 1), ColorAttribute.createEmissive(1, .80f, .45f, 1)), PN));
        chip = keep(mb.createBox(.03f, .01f, .015f, mat(0xD8B07A), PN));
        blob = keep(mb.createCylinder(.3f, .004f, .3f, 16, new Material(ColorAttribute.createDiffuse(0, 0, 0, 1), new BlendingAttribute(.35f)), PN));
        // shirt, trousers, hair, beard(0 = none)
        int[][] look = {{0xA33B2E, 0x2F3B52, 0xC9A24B, 0}, {0x3E6B4F, 0x3A3028, 0x4A2F1C, 0x4A2F1C}, {0x4C5C8A, 0x22252B, 0x2A1B14, 0}, {0xB5651D, 0x2F3B52, 0x7A4320, 0x7A4320}, {0x6C3C6E, 0x2B2B2B, 0xB9B4AC, 0}, {0xE9ECEC, 0x5B7C8C, 0x2B2320, 0}};
        bodies = new Model[look.length];
        arms = new Model[look.length];
        for (int i = 0; i < look.length; i++) { bodies[i] = buildPerson(look[i], i == 1 || i == 3); arms[i] = buildArm(look[i][0]); }
    }

    private <T extends Disposable> T keep(T m) { junk.add(m); return m; }
    private static Material mat(int rgb) { return new Material(ColorAttribute.createDiffuse(new Color((rgb << 8) | 0xFF))); }
    private Material tex(Texture t) { keep(t); return new Material(TextureAttribute.createDiffuse(t)); }
    private int parts;
    private MeshPartBuilder part(Material m) { return mb.part("p" + parts++, GL20.GL_TRIANGLES, PN, m); }
    private MeshPartBuilder partT(Material m) { return mb.part("p" + parts++, GL20.GL_TRIANGLES, PNT, m); }

    /** Handle along +y, blade along +x, balance point at the origin: the same outline Axe.java uses for contact. */
    private Model buildAxe(boolean see) {
        mb.begin();
        Material wood = mat(0xC08A4E), wrap = mat(0x2B2B2B), steel = new Material(ColorAttribute.createDiffuse(.50f, .54f, .58f, 1), ColorAttribute.createSpecular(.9f, .9f, .9f, 1), FloatAttribute.createShininess(24)), edge = mat(0xF2F5F7);
        if (see) for (Material m : new Material[]{wood, wrap, steel, edge}) m.set(new BlendingAttribute(.50f));
        BoxShapeBuilder.build(part(wood), 0, -.10f, 0, .030f, .30f, .020f);
        BoxShapeBuilder.build(part(wrap), 0, -.262f, 0, .038f, .076f, .027f);
        MeshPartBuilder s = part(steel);
        BoxShapeBuilder.build(s, -.005f, .010f, 0, .09f, .055f, .036f);
        wedge(s, .03f, -.015f, .036f, .015f, .084f, -.033f, .062f, .006f);
        wedge(part(edge), .084f, -.033f, .062f, .006f, .10f, -.036f, .066f, .0008f);
        return keep(mb.end());
    }
    private static void wedge(MeshPartBuilder p, float x0, float a0, float b0, float h0, float x1, float a1, float b1, float h1) {
        BoxShapeBuilder.build(p, new Vector3(x0, a0, h0), new Vector3(x0, b0, h0), new Vector3(x1, a1, h1), new Vector3(x1, b1, h1),
                new Vector3(x0, a0, -h0), new Vector3(x0, b0, -h0), new Vector3(x1, a1, -h1), new Vector3(x1, b1, -h1));
    }

    private Model buildArm(int sleeve) {
        mb.begin();
        MeshPartBuilder p = part(mat(0xD9A27E));
        BoxShapeBuilder.build(p, 0, .20f, 0, .075f, .28f, .075f);
        BoxShapeBuilder.build(p, 0, .36f, 0, .095f, .10f, .095f);
        BoxShapeBuilder.build(part(mat(sleeve)), 0, -.02f, 0, .12f, .30f, .12f);
        return keep(mb.end());
    }

    private Model buildPerson(int[] k, boolean big) {
        float w = big ? 1.2f : 1;
        mb.begin();
        MeshPartBuilder legs = part(mat(k[1]));
        BoxShapeBuilder.build(legs, 0, .42f, -.11f * w, .17f, .84f, .16f * w); BoxShapeBuilder.build(legs, 0, .42f, .11f * w, .17f, .84f, .16f * w);
        BoxShapeBuilder.build(part(mat(0x1C1714)), .04f, .04f, 0, .28f, .08f, .42f * w);
        MeshPartBuilder shirt = part(mat(k[0]));
        BoxShapeBuilder.build(shirt, 0, 1.14f, 0, .26f * w, .62f, .46f * w);
        BoxShapeBuilder.build(shirt, 0, 1.12f, -.29f * w, .13f, .56f, .12f);
        MeshPartBuilder skin = part(mat(0xD9A27E));
        BoxShapeBuilder.build(skin, 0, 1.60f, 0, .21f, .26f, .20f); BoxShapeBuilder.build(skin, 0, .80f, -.29f * w, .10f, .12f, .10f);
        MeshPartBuilder hair = part(mat(k[2]));
        BoxShapeBuilder.build(hair, -.02f, 1.75f, 0, .25f, .09f, .24f); BoxShapeBuilder.build(hair, -.11f, 1.63f, 0, .06f, .24f, .24f);
        if (k[3] != 0) BoxShapeBuilder.build(part(mat(k[3])), .07f, 1.47f, 0, .13f, .20f, .19f);
        return keep(mb.end());
    }

    private static Pixmap planks(int w, int h, int n, boolean vertical, int base, long seed) {
        Pixmap p = new Pixmap(w, h, Pixmap.Format.RGB888); RandomXS128 r = new RandomXS128(seed); Color c = new Color();
        int size = (vertical ? w : h) / n, len = vertical ? h : w;
        for (int i = 0; i < n; i++) {
            float tone = .82f + r.nextFloat() * .3f, ph = r.nextFloat() * 50;
            for (int u = 0; u < size; u++) {
                float grain = .93f + .07f * MathUtils.sin(u * .9f + ph) + .05f * r.nextFloat();
                for (int v = 0; v < len; v++) {
                    float g = tone * grain * (1 + .05f * MathUtils.sin(v * .018f + u * .22f + ph)) * (u < 2 ? .35f : 1);
                    c.set((base << 8) | 0xFF); c.mul(g, g, g, 1).clamp(); p.setColor(c);
                    int a = i * size + u; if (vertical) p.drawPixel(a, v); else p.drawPixel(v, a);
                }
            }
        }
        return p;
    }
    private static Texture smooth(Pixmap p, boolean repeat) {
        Texture t = new Texture(p, true); p.dispose();
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        if (repeat) t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        return t;
    }

    /** Five vertical boards with the rings painted on, sized from Axe.Board so what you see is what scores. */
    private static Pixmap target() {
        int s = 1024; Pixmap p = planks(s, s, 5, true, 0xE6C592, 7);
        double perIn = s / 48.0; int cx = s / 2;
        int[] ring = {0xB9382C, 0x2A4D7A, 0x2A4D7A, 0x2A4D7A, 0x2A4D7A};
        for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) {
            double dx = (x - cx) / perIn, dy = (s / 2.0 - y) / perIn, r = Math.hypot(dx, dy);
            int col = 0;
            for (int i = 0; i < 5; i++) if (Math.abs(r - Axe.Board.R[i] / Axe.IN) < .24) col = ring[i];
            if (r < Axe.Board.R[0] / Axe.IN) col = 0xC23B2E;
            double ky = (Axe.Board.KILL_Y - Axe.Board.BULL_Y) / Axe.IN, kz = Axe.Board.KILL_Z / Axe.IN, kr = Axe.Board.KILL_R / Axe.IN;
            double k = Math.min(Math.hypot(dx - kz, dy - ky), Math.hypot(dx + kz, dy - ky));
            if (k < kr + .45) col = 0xF3E9DC; if (k < kr + .12) col = 0x1F7FB8;
            if (col != 0) { p.setColor((col << 8) | 0xE0); p.drawPixel(x, y); }
        }
        return p;
    }

    /** Boxes of one colour, collected and then built as a single part. */
    private final class Boxes {
        final int rgb; final Array<float[]> list = new Array<>();
        Boxes(int rgb) { this.rgb = rgb; }
        void add(float x, float y, float z, float w, float h, float d) { list.add(new float[]{x, y, z, w, h, d}); }
        void build() { MeshPartBuilder p = part(mat(rgb)); for (float[] b : list) BoxShapeBuilder.build(p, b[0], b[1], b[2], b[3], b[4], b[5]); }
    }

    private Model buildRoom() {
        mb.begin();
        Material floor = tex(smooth(planks(512, 512, 8, false, 0x6B4A30, 3), true)), wall = tex(smooth(planks(512, 512, 6, true, 0x4A3222, 5), true));
        MeshPartBuilder f = partT(floor); f.setUVRange(0, 0, 8, 6);
        f.rect(-13, 0, 6, 1, 0, 6, 1, 0, -7, -13, 0, -7, 0, 1, 0);
        MeshPartBuilder w = partT(wall); w.setUVRange(0, 2, 7, 0);
        w.rect(.14f, 0, -7, .14f, 0, 6, .14f, 4, 6, .14f, 4, -7, -1, 0, 0);
        w.rect(1, 0, 6, -13, 0, 6, -13, 4, 6, 1, 4, 6, 0, 0, -1);
        w.rect(-13, 0, -7, 1, 0, -7, 1, 4, -7, -13, 4, -7, 0, 0, 1);
        w.rect(-13, 0, 6, -13, 0, -7, -13, 4, -7, -13, 4, 6, 1, 0, 0);
        Material board = tex(smooth(target(), false)), back = tex(smooth(planks(512, 512, 6, false, 0x8A6540, 11), false));
        float cy = (float) Axe.Board.BULL_Y, h = (float) (24 * Axe.IN);
        float[] zs = {0, THEIR_Z};
        MeshPartBuilder k = partT(back); // one part at a time: ModelBuilder hands back the same builder, so parts can't be interleaved
        for (float z : zs) { k.setUVRange(0, 0, 1, 1); k.rect(.05f, .25f, z - .85f, .05f, .25f, z + .85f, .05f, 2.75f, z + .85f, .05f, 2.75f, z - .85f, -1, 0, 0); }
        MeshPartBuilder b = partT(board);
        for (float z : zs) { b.setUVRange(0, 0, 1, 1); b.rect(0, cy - h, z - h, 0, cy - h, z + h, 0, cy + h, z + h, 0, cy + h, z - h, -1, 0, 0); }
        Boxes d = new Boxes(0x2A1C12), y = new Boxes(0xE8B04B), m = new Boxes(0x53493F), tar = new Boxes(0x3D2A1E);
        for (float z : new float[]{0, THEIR_Z}) { // frame edges, so the boards look thick
            d.add(.07f, cy, z - h - .015f, .14f, 2 * h + .06f, .03f); d.add(.07f, cy, z + h + .015f, .14f, 2 * h + .06f, .03f);
            d.add(.07f, cy + h + .015f, z, .14f, .03f, 2 * h); d.add(.07f, cy - h - .015f, z, .14f, .03f, 2 * h);
        }
        for (int ft = 6; ft <= 24; ft += 2) (ft == 12 ? y : tar).add((float) (-ft * Axe.FT), .004f, .97f, ft == 12 ? .076f : .025f, .006f, 3.5f);
        for (float z : new float[]{-1.1f, 3.05f}) { // low rails between lanes
            for (int i = 0; i < 5; i++) m.add(-.6f - i * 1.6f, .45f, z, .06f, .9f, .06f);
            m.add(-3.8f, .9f, z, 6.5f, .05f, .05f);
        }
        // the bar along the far side
        Boxes bar = new Boxes(0x4A2C18), top = new Boxes(0x8A5326);
        bar.add(-5, .52f, 5.2f, 7, 1.04f, .5f); top.add(-5, 1.07f, 5.15f, 7.2f, .06f, .7f);
        top.add(-5, 1.75f, 5.85f, 6, .05f, .25f); top.add(-5, 2.25f, 5.85f, 6, .05f, .25f);
        int[] cols = {0x3F7D4E, 0xB9822E, 0x8C2F26, 0xC9C2B0, 0x2E5E7E};
        Boxes[] bot = new Boxes[cols.length];
        for (int i = 0; i < bot.length; i++) bot[i] = new Boxes(cols[i]);
        for (int i = 0; i < 46; i++) {
            float x = -7.8f + (i % 23) * .25f, yy = i < 23 ? 1.90f : 2.40f; Boxes q = bot[(i * 7 + i / 5) % cols.length];
            q.add(x, yy, 5.85f, .08f, .24f, .08f); q.add(x, yy + .16f, 5.85f, .03f, .09f, .03f);
        }
        Boxes st = new Boxes(0x8A6540);
        for (int i = 0; i < 6; i++) { st.add(-7.6f + i * 1.05f, .74f, 4.45f, .34f, .05f, .34f); m.add(-7.6f + i * 1.05f, .36f, 4.45f, .05f, .72f, .05f); }
        for (Boxes x : new Boxes[]{d, y, m, tar, bar, top, st}) x.build();
        for (Boxes x : bot) x.build();
        return keep(mb.end());
    }

    // ---- drawing ----
    public void begin(Camera cam) { used.clear(); batch.begin(cam); batch.render(room, env); }
    private ModelInstance next(Model m) {
        Array<ModelInstance> a = pool.get(m); if (a == null) pool.put(m, a = new Array<>());
        int i = used.getAndIncrement(m, 0, 1);
        if (i >= a.size) a.add(new ModelInstance(m));
        ModelInstance q = a.get(i); q.transform.idt(); return q;
    }
    /** theta is Axe.theta. rollZ leans the axe sideways, only for bounces. */
    public void axe(Model m, double x, double y, double z, double theta) {
        ModelInstance q = next(m); q.transform.setToTranslation((float) x, (float) y, (float) z).rotateRad(Vector3.Z, (float) -theta); batch.render(q, env);
    }
    public void person(int look, double x, double y, double z) { ModelInstance q = next(bodies[look]); q.transform.setToTranslation((float) x, (float) y, (float) z); batch.render(q, env); }
    public void at(Model m, float x, float y, float z) { ModelInstance q = next(m); q.transform.setToTranslation(x, y, z); batch.render(q, env); }
    public void end() { batch.end(); }
    @Override public void dispose() { batch.dispose(); for (Disposable d : junk) d.dispose(); }
}

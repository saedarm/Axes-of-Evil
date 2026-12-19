package com.saedarm.axesofevil;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.ObjectMap;

/** Plays the wavs. Throttles repeats, crossfades two music loops, and keeps quiet if there's no audio device. */
public final class Sfx {
    private final ObjectMap<String, Sound> sounds = new ObjectMap<>();
    private final ObjectMap<String, Long> last = new ObjectMap<>();
    private final Music[] music = new Music[2];
    private final float[] level = new float[2];
    private final Save save;
    public int track;
    /** 0 while another window is in front and that setting is on. */
    public float quiet = 1;

    public Sfx(Save save) {
        this.save = save;
        String[] m = {"menu", "league"};
        for (int i = 0; i < 2; i++) try {
            music[i] = Gdx.audio.newMusic(Gdx.files.internal("music/" + m[i] + ".wav"));
            music[i].setLooping(true); music[i].setVolume(0); music[i].play();
        } catch (Exception e) { music[i] = null; }
    }

    public void play(String name) { play(name, 1, 1); }
    public void play(String name, float vol, float pitch) {
        long now = System.nanoTime();
        if (now - last.get(name, 0L) < 40_000_000L) return;
        last.put(name, now);
        try {
            Sound s = sounds.get(name);
            if (s == null) sounds.put(name, s = Gdx.audio.newSound(Gdx.files.internal("sfx/" + name + ".wav")));
            s.play(vol * save.master * quiet * (name.startsWith("ui_") ? save.uiSound : save.sound), pitch * MathUtils.random(.97f, 1.03f), 0);
        } catch (Exception ignored) { }
    }

    public void update(float dt) {
        for (int i = 0; i < 2; i++) if (music[i] != null) {
            level[i] = MathUtils.lerp(level[i], i == track ? 1 : 0, Math.min(1, dt * 2));
            music[i].setVolume(level[i] * save.music * save.master * quiet);
        }
    }
    public void dispose() { for (Sound s : sounds.values()) s.dispose(); for (Music m : music) if (m != null) m.dispose(); }
}

package com.saedarm.axesofevil;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.Preferences;

import java.util.ArrayList;
import java.util.List;

/** Settings, record, and your last 200 throws. */
public final class Save {
    public float master, sound, music, uiSound, slow, sway, shake;
    public boolean marker, sideCam, fullscreen, vsync, reduceMotion, muteAway;
    public int advice; // 0 off, 1 after you call it, 2 always
    public static final String[] KEY_NAMES = {"Step closer", "Step back", "Swing", "Change grip", "Call killshot", "Beer (practice)", "Water (practice)", "New axe (practice)", "Phase map"};
    private static final int[] KEY_DEFAULTS = {Keys.W, Keys.S, Keys.SPACE, Keys.G, Keys.C, Keys.B, Keys.N, Keys.R, Keys.M};
    public final int[] keys = new int[KEY_DEFAULTS.length];
    public boolean rumble, seenHow;
    /** Finished nights, newest first. */
    public static final int KEEP = 20;
    public final List<Night> past = new ArrayList<>();
    public int nights, matchesWon, matchesLost, bestMatch;
    /** The throws the killshot solver learns from. */
    public final List<League.Throw> history = new ArrayList<>();
    private final Preferences p = Gdx.app.getPreferences("axes-of-evil");

    public Save() {
        defaults();
        master = p.getFloat("master", master); sound = p.getFloat("sound", sound); music = p.getFloat("music", music); uiSound = p.getFloat("uiSound", uiSound);
        slow = p.getFloat("slow", slow); sway = p.getFloat("sway", sway); shake = p.getFloat("shake", shake); advice = p.getInteger("advice", advice);
        marker = p.getBoolean("marker", marker); sideCam = p.getBoolean("sideCam", sideCam); fullscreen = p.getBoolean("fullscreen", false);
        vsync = p.getBoolean("vsync", vsync); reduceMotion = p.getBoolean("reduceMotion", reduceMotion); muteAway = p.getBoolean("muteAway", muteAway);
        for (int i = 0; i < keys.length; i++) keys[i] = p.getInteger("key" + i, keys[i]);
        rumble = p.getBoolean("rumble", rumble); seenHow = p.getBoolean("seenHow", false);
        for (int i = 0; i < KEEP; i++) { String s = p.getString("night" + i, ""); Night n = s.isEmpty() ? null : Night.decode(s); if (n != null) past.add(n); }
        nights = p.getInteger("nights"); matchesWon = p.getInteger("won"); matchesLost = p.getInteger("lost"); bestMatch = p.getInteger("best");
        for (String row : p.getString("throws", "").split(";")) try {
            String[] c = row.split(",");
            if (c.length == 3) history.add(new League.Throw(0, 0, 12, false, 0, 0, c[0].equals("1") ? Axe.Hit.STICK : Axe.Hit.HANDLE, 0, 0, false, Double.parseDouble(c[1]), Double.parseDouble(c[2]), 0));
        } catch (NumberFormatException ignored) { }
    }

    /** Everything on the settings screen except fullscreen. */
    public void defaults() {
        master = 1; sound = .8f; music = .5f; uiSound = .7f; slow = .6f; sway = 1; shake = 1; advice = 2;
        marker = sideCam = vsync = muteAway = rumble = true; reduceMotion = false;
        System.arraycopy(KEY_DEFAULTS, 0, keys, 0, keys.length);
    }

    /** Set while sample data is loaded for screenshots, so it never reaches your real save. */
    public boolean locked;

    public void flush() {
        if (locked) return;
        while (history.size() > Policy.RECENT) history.remove(0);
        StringBuilder b = new StringBuilder();
        for (League.Throw t : history) b.append(t.stuck() ? 1 : 0).append(',').append((float) t.dy()).append(',').append((float) t.dz()).append(';');
        p.putString("throws", b.toString());
        p.putFloat("master", master); p.putFloat("sound", sound); p.putFloat("music", music); p.putFloat("uiSound", uiSound);
        p.putFloat("slow", slow); p.putFloat("sway", sway); p.putFloat("shake", shake); p.putInteger("advice", advice);
        p.putBoolean("vsync", vsync); p.putBoolean("reduceMotion", reduceMotion); p.putBoolean("muteAway", muteAway);
        for (int i = 0; i < keys.length; i++) p.putInteger("key" + i, keys[i]);
        p.putBoolean("rumble", rumble); p.putBoolean("seenHow", seenHow);
        while (past.size() > KEEP) past.remove(KEEP);
        for (int i = 0; i < past.size(); i++) p.putString("night" + i, past.get(i).encode());
        p.putBoolean("marker", marker); p.putBoolean("sideCam", sideCam); p.putBoolean("fullscreen", fullscreen);
        p.putInteger("nights", nights); p.putInteger("won", matchesWon); p.putInteger("lost", matchesLost); p.putInteger("best", bestMatch);
        p.flush();
    }
}

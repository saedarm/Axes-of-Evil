package com.saedarm.axesofevil;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

import java.util.ArrayList;
import java.util.List;

/** Settings, record, and your last 200 throws. */
public final class Save {
    public float sound = .8f, music = .5f;
    public boolean marker = true, sideCam = true, fullscreen;
    public int nights, matchesWon, matchesLost, bestMatch;
    /** The throws the killshot solver learns from. */
    public final List<League.Throw> history = new ArrayList<>();
    private final Preferences p = Gdx.app.getPreferences("axes-of-evil");

    public Save() {
        sound = p.getFloat("sound", sound); music = p.getFloat("music", music);
        marker = p.getBoolean("marker", true); sideCam = p.getBoolean("sideCam", true); fullscreen = p.getBoolean("fullscreen", false);
        nights = p.getInteger("nights"); matchesWon = p.getInteger("won"); matchesLost = p.getInteger("lost"); bestMatch = p.getInteger("best");
        for (String row : p.getString("throws", "").split(";")) try {
            String[] c = row.split(",");
            if (c.length == 3) history.add(new League.Throw(0, 0, 12, false, 0, 0, c[0].equals("1") ? Axe.Hit.STICK : Axe.Hit.HANDLE, 0, 0, false, Double.parseDouble(c[1]), Double.parseDouble(c[2]), 0));
        } catch (NumberFormatException ignored) { }
    }

    public void flush() {
        while (history.size() > Policy.RECENT) history.remove(0);
        StringBuilder b = new StringBuilder();
        for (League.Throw t : history) b.append(t.stuck() ? 1 : 0).append(',').append((float) t.dy()).append(',').append((float) t.dz()).append(';');
        p.putString("throws", b.toString());
        p.putFloat("sound", sound); p.putFloat("music", music);
        p.putBoolean("marker", marker); p.putBoolean("sideCam", sideCam); p.putBoolean("fullscreen", fullscreen);
        p.putInteger("nights", nights); p.putInteger("won", matchesWon); p.putInteger("lost", matchesLost); p.putInteger("best", bestMatch);
        p.flush();
    }
}

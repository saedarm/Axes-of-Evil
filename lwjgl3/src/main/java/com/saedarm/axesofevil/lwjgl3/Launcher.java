package com.saedarm.axesofevil.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.saedarm.axesofevil.AxesOfEvil;

/** Flags: --solo  --autoplay  --card  --open practice|pause|leave|quit|map|how|nights|settings|video|audio|controls  --clean (no HUD)  --shot file.png seconds  --size 1920x1080 */
public final class Launcher {
    public static void main(String[] a) {
        AxesOfEvil g = new AxesOfEvil();
        int w = 1600, h = 900;
        for (int i = 0; i < a.length; i++) switch (a[i]) {
            case "--solo" -> g.solo = true;
            case "--autoplay" -> g.autoplay = true;
            case "--card" -> g.jumpToCard = true;
            case "--open" -> g.openAt = a[++i];
            case "--clean" -> g.clean = true;
            case "--shot" -> { g.shotFile = a[++i]; g.shotAt = Float.parseFloat(a[++i]); }
            case "--size" -> { String[] s = a[++i].split("x"); w = Integer.parseInt(s[0]); h = Integer.parseInt(s[1]); }
            default -> System.err.println("Unknown option " + a[i]);
        }
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Axes of Evil");
        c.setWindowedMode(w, h);
        c.setHdpiMode(HdpiMode.Pixels);
        c.setWindowIcon("icon/axe128.png", "icon/axe48.png", "icon/axe32.png", "icon/axe16.png");
        c.useVsync(true);
        c.setBackBufferConfig(8, 8, 8, 8, 24, 0, 4);
        c.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override public void focusLost() { g.focusedWindow = false; }
            @Override public void focusGained() { g.focusedWindow = true; }
        });
        new Lwjgl3Application(g, c);
    }
}

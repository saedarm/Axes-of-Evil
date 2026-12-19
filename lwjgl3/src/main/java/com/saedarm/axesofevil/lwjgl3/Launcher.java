package com.saedarm.axesofevil.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.glutils.HdpiMode;
import com.saedarm.axesofevil.AxesOfEvil;

/** Flags: --solo  --autoplay  --card  --map  --clean (no HUD)  --shot file.png seconds  --size 1920x1080 */
public final class Launcher {
    public static void main(String[] a) {
        AxesOfEvil g = new AxesOfEvil();
        int w = 1600, h = 900;
        for (int i = 0; i < a.length; i++) switch (a[i]) {
            case "--solo" -> g.solo = true;
            case "--autoplay" -> g.autoplay = true;
            case "--card" -> g.jumpToCard = true;
            case "--map" -> g.jumpToMap = true;
            case "--clean" -> g.clean = true;
            case "--shot" -> { g.shotFile = a[++i]; g.shotAt = Float.parseFloat(a[++i]); }
            case "--size" -> { String[] s = a[++i].split("x"); w = Integer.parseInt(s[0]); h = Integer.parseInt(s[1]); }
            default -> System.err.println("Unknown option " + a[i]);
        }
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Axes of Evil");
        c.setWindowedMode(w, h);
        c.setHdpiMode(HdpiMode.Pixels);
        c.useVsync(true);
        c.setBackBufferConfig(8, 8, 8, 8, 24, 0, 4);
        new Lwjgl3Application(g, c);
    }
}

package com.saedarm.axesofevil;

import com.badlogic.gdx.graphics.Color;

/** Palette #87 Bourbon and the type sizes. No colour literals for UI anywhere else. */
final class Theme {
    static final Color BG = c(0x1A120B), SURFACE = c(0x2B1D12), PRIMARY = c(0xB5651D), SECONDARY = c(0x5C3A21), ACCENT = c(0xE8B04B),
            TEXT = c(0xF3E9DC), MUTED = c(0xB8A48E), DANGER = c(0xD9473E), SUCCESS = c(0x8DA85A), HANDLE = c(0xC08A4E), BLACK = c(0);
    static final float R = 6;

    /** Every font the game uses, sized for a 1080p screen. P = Poppins Medium, B = Poppins Bold, A = Anton. */
    enum F {
        P24("Poppins-Medium", 24), P26("Poppins-Medium", 26), P28("Poppins-Medium", 28), P32("Poppins-Medium", 32),
        B24("Poppins-Bold", 24), B32("Poppins-Bold", 32), B38("Poppins-Bold", 38),
        A44("Anton-Regular", 44), A56("Anton-Regular", 56), A64("Anton-Regular", 64), A72("Anton-Regular", 72), A88("Anton-Regular", 88), A136("Anton-Regular", 136);
        final String file; final int size;
        F(String file, int size) { this.file = file; this.size = size; }
    }
    private static Color c(int rgb) { return new Color((rgb << 8) | 0xFF); }
    private Theme() { }
}

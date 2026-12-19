#!/usr/bin/env python3
"""Synthesizes every sound and both music loops. Needs numpy + scipy. Run from the project folder: python3 tools/make_sfx.py"""
import numpy as np, pathlib
from scipy.io import wavfile
from scipy.signal import butter, sosfilt
SR = 22050
root = pathlib.Path(__file__).resolve().parent.parent / "assets"
rng = np.random.default_rng(125)
t_ = lambda d: np.arange(int(SR * d)) / SR
noise = lambda d: rng.uniform(-1, 1, int(SR * d))
def filt(x, kind, f): return sosfilt(butter(2, f, kind, fs=SR, output="sos"), x)
def tone(f, d, k=8, h=(1,)): t = t_(d); return sum(a * np.sin(2*np.pi*f*(i+1)*t) for i, a in enumerate(h)) * np.exp(-k*t)
def mix(*parts):
    n = max(int(o*SR) + len(x) for o, x in parts); out = np.zeros(n)
    for o, x in parts: i = int(o*SR); out[i:i+len(x)] += x
    return out
def save(name, x, peak=.8, sub="sfx"):
    x = np.asarray(x, float); x = x / (np.abs(x).max() + 1e-9) * peak
    if sub == "sfx": k = min(60, len(x)//4); x[-k:] *= np.linspace(1, 0, k)
    p = root / sub; p.mkdir(parents=True, exist_ok=True)
    wavfile.write(p / f"{name}.wav", SR, (x * 32767).astype(np.int16))

# throwing
t = t_(.45); save("swing", filt(noise(.45), "bandpass", [250, 900]) * np.sin(np.pi*t/.45)**2, .35)
t = t_(.9); save("tumble", filt(noise(.9), "bandpass", [500, 2200]) * (np.maximum(0, np.sin(2*np.pi*2.6*t))**3) * np.exp(-.6*t), .5)
thunk = lambda f: mix((0, tone(f, .35, 16, (1, .5, .3))), (0, filt(noise(.05), "lowpass", 2600) * np.exp(-60*t_(.05)) * 1.4), (.004, tone(f*3.1, .12, 40) * .4))
save("stick", thunk(105), .95); save("stick2", thunk(92), .95); save("their_stick", thunk(120), .6)
clank = lambda f, d=.4: sum(tone(f*r, d, 11+3*i) * a for i, (r, a) in enumerate([(1, 1), (1.47, .7), (2.09, .5), (2.76, .35), (4.1, .2)]))
wood = lambda f: tone(f, .16, 32, (1, .6, .2)) + filt(noise(.16), "lowpass", 1800) * np.exp(-70*t_(.16)) * .5
save("handle", mix((0, wood(210)), (.07, wood(250)*.6)), .85)
save("poll", mix((0, clank(310)), (0, wood(140))), .8)
save("toe", mix((0, clank(920, .5)), (0, filt(noise(.2), "highpass", 3000) * np.exp(-25*t_(.2)) * .4)), .6)
save("floor", mix((0, clank(430, .3)), (0, wood(170)), (.16, clank(520, .25)*.6), (.18, wood(200)*.6), (.29, clank(610, .2)*.35), (.36, clank(640, .15)*.2)), .75)
# results
bell = lambda f: sum(tone(f*r, 1.2, 3.5+i) * a for i, (r, a) in enumerate([(1, 1), (2.0, .6), (2.99, .4), (4.2, .25)]))
save("bull", mix((0, bell(880)), (.1, bell(1320)*.8)), .6)
horn = lambda f, d: np.tanh(2.5*sum(np.sin(2*np.pi*f*r*t_(d)) for r in (1, 1.26, 1.5))) * np.minimum(1, t_(d)*40) * np.minimum(1, (d - t_(d))*18)
save("killshot", mix((0, horn(330, .16)), (.2, horn(330, .16)), (.4, horn(330, .7))), .6)
save("called", mix((0, wood(130)), (.0, clank(700, .5)*.5), (.13, wood(130)), (.13, clank(700, .5)*.5)), .7)
save("denied", np.sign(np.sin(2*np.pi*110*t_(.3))) * (t_(.3) % .16 < .11) * .6, .35)
def crowd(d, f0, f1, shape):
    t = t_(d); out = np.zeros(len(t))
    for _ in range(26):
        p = rng.uniform(.8, 1.35); f = np.linspace(f0, f1, len(t)) * p * (1 + .015*np.sin(2*np.pi*rng.uniform(4, 7)*t + rng.uniform(0, 6)))
        ph = 2*np.pi*np.cumsum(f)/SR; out += sum(np.sin(ph*h + rng.uniform(0, 6))/h for h in (1, 2, 3, 4))
    return (filt(out, "bandpass", [350, 1500]) + filt(noise(d), "bandpass", [600, 2800])*9) * shape(t/d)
save("cheer", crowd(1.7, 210, 300, lambda u: np.minimum(1, u*8)*(1-u)**1.2), .6)
save("aww", crowd(1.2, 250, 150, lambda u: np.minimum(1, u*6)*(1-u)**1.1), .4)
save("win", mix(*[(i*.13, horn(f, .3 if i < 3 else .9)*.5) for i, f in enumerate([262, 330, 392, 523])]), .5)
save("lose", mix(*[(i*.28, horn(f, .3 if i < 3 else .9)*.5) for i, f in enumerate([294, 277, 262, 247])]), .4)
t = t_(1.2); save("beer", mix((0, filt(noise(.25), "highpass", 3500)*np.exp(-12*t_(.25))), (.0, tone(900, .05, 50)), (.3, filt(noise(1.2), "bandpass", [700, 2500])*np.sin(np.pi*t/1.2)*(.6+.4*np.sin(2*np.pi*(8+6*t)*t))*.6)), .5)
save("water", mix(*[(i*.09, tone(500+rng.uniform(0, 500), .12, 26)) for i in range(9)]), .4)
save("step", filt(noise(.09), "lowpass", 500)*np.exp(-40*t_(.09)), .3)
# menus
save("ui_move", tone(1800, .04, 90), .25)
save("ui_select", mix((0, tone(660, .09, 18, (1, .3))), (.05, tone(990, .11, 18, (1, .3)))), .25)
save("ui_back", mix((0, tone(700, .07, 24)), (.04, tone(470, .08, 24))), .22)
save("ui_error", np.sign(np.sin(2*np.pi*140*t_(.16))) * (t_(.16) % .09 < .05), .2)
save("ui_toggle", mix((0, tone(1200, .02, 120)), (.02, tone(1500, .04, 70))), .25)
save("ui_slider", tone(800, .025, 110), .22)
sw = lambda up: filt(noise(.18), "bandpass", [500, 2500]) * (t_(.18)/.18 if up else 1 - t_(.18)/.18)**2
save("ui_open", sw(True), .2); save("ui_close", sw(False), .2)
save("ui_reward", mix(*[(i*.08, tone(f, .25, 10, (1, .3))) for i, f in enumerate([523, 659, 784, 1047])]), .25)

# music: plucked guitar, stomp and clap. Loops exactly on the bar.
def pluck(f, d, bright=.5):
    n = int(SR/f); buf = list(rng.uniform(-1, 1, n)); out = np.empty(int(SR*d)); p = buf[-1]
    for i in range(len(out)):
        k = i % n; v = buf[k]; out[i] = v; buf[k] = .996*(bright*v + (1-bright)*p); p = v
    return out
def song(bpm, bars, riff, bass, drums, name, peak):
    beat = 60/bpm; L = int(SR*beat*4*bars); out = np.zeros(L + SR*2)
    def put(o, x, g): i = int(o*SR); out[i:i+len(x)] += x[:len(out)-i]*g
    hz = lambda m: 440*2**((m-69)/12); cache = {}
    def pl(m, d):
        if (m, d) not in cache: cache[m, d] = pluck(hz(m), d, .55)
        return cache[m, d]
    for b in range(bars):
        for s, m in enumerate(riff[b % len(riff)]):
            if m: put((b*4 + s*.5)*beat, pl(m, .9), .5)
        for s, m in enumerate(bass[b % len(bass)]):
            if m: put((b*4 + s)*beat, filt(pl(m, 1.1), "lowpass", 500), 1.1)
        if drums:
            for s in (0, 2): put((b*4+s)*beat, tone(62, .25, 18), .9)
            for s in (1, 3): put((b*4+s)*beat, filt(noise(.12), "bandpass", [900, 3500])*np.exp(-35*t_(.12)), .7)
            for s in range(8): put((b*4+s*.5)*beat, filt(noise(.03), "highpass", 6000)*np.exp(-90*t_(.03)), .25)
    out[:len(out)-L] += out[L:]  # wrap the tails so the loop is seamless
    save(name, np.tanh(out[:L]*.8), peak, "music")
A = [57, 0, 60, 62, 0, 60, 57, 55]; B = [57, 0, 60, 62, 64, 62, 60, 0]; C = [53, 0, 57, 60, 0, 57, 55, 53]; D = [55, 0, 59, 62, 0, 59, 57, 55]
song(84, 8, [A, B, C, D], [[33, 0, 33, 40], [33, 0, 40, 33], [29, 0, 29, 36], [31, 0, 31, 38]], False, "menu", .4)
song(112, 16, [A, B, A, B, C, D, A, B], [[33, 33, 40, 33]]*4 + [[29, 29, 36, 29], [31, 31, 38, 31], [33, 33, 40, 33], [33, 40, 36, 31]], True, "league", .4)
print("ok", sum(1 for _ in root.glob("*/*.wav")), "files")

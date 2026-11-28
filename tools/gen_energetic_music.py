"""Generates the game's energetic background loop from scratch (synth kick, clap, hats, bass and an arpeggio lead). Original audio, no samples, no third-party material.
Usage: python3 tools/gen_energetic_music.py out.ogg"""
import numpy as np, subprocess, sys
SR = 32000
BPM = 128
BEAT = 60.0 / BPM
BAR = 4 * BEAT
BARS = 16
rng = np.random.default_rng(11)
n = int(round(SR * BAR * BARS))
out = np.zeros(n)
def add(buf, start, sig):
    end = min(len(buf), start + len(sig)); 
    if end > start: buf[start:end] += sig[: end - start]
def midi(m): return 440.0 * 2 ** ((m - 69) / 12)
def lowpass(x, a):
    y = np.empty_like(x); acc = 0.0
    for i, v in enumerate(x): acc += a * (v - acc); y[i] = acc
    return y
# drums
def kick():
    L = int(0.30 * SR); t = np.arange(L) / SR
    f = 45 + 110 * np.exp(-t * 28); ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * np.exp(-t * 9) * 0.95
def clap():
    L = int(0.18 * SR); t = np.arange(L) / SR
    nz = rng.standard_normal(L); nz = nz - lowpass(nz, 0.12)       # high-passed noise
    e = np.exp(-t * 26) + 0.6 * np.exp(-np.maximum(t - 0.012, 0) * 30) * (t > 0.012)
    return nz * e * 0.32
def hat(open_=False):
    L = int((0.22 if open_ else 0.05) * SR); t = np.arange(L) / SR
    nz = rng.standard_normal(L); nz = nz - lowpass(nz, 0.35)
    return nz * np.exp(-t * (14 if open_ else 70)) * (0.16 if open_ else 0.11)
K, C, H, HO = kick(), clap(), hat(), hat(True)
# harmony: Am, F, C, G (roots, then chord tones for the arpeggio)
prog = [(45, [57, 60, 64]), (41, [57, 60, 65]), (48, [55, 60, 64]), (43, [55, 59, 62])]
def saw(f, L, det=0.0):
    t = np.arange(L) / SR; return 2 * ((t * (f + det)) % 1.0) - 1
for bar in range(BARS):
    s0 = int(round(bar * BAR * SR)); root, tones = prog[bar % 4]
    last = bar % 8 == 7                                             # a small fill every 8 bars
    for b in range(4):
        add(out, s0 + int(round(b * BEAT * SR)), K)
        if b in (1, 3): add(out, s0 + int(round(b * BEAT * SR)), C)
    for e in range(8):
        st = s0 + int(round(e * BEAT / 2 * SR))
        if e % 2 == 1: add(out, st, HO)
        else: add(out, st, H)
    if last:
        for e in range(4): add(out, s0 + int(round((3 + e / 4) * BEAT * SR)), H * 1.4)
    # off-beat bass (low-passed saw), side-chained by the kick through its own gaps
    for e in range(8):
        if e % 2 == 1:
            L = int(0.20 * SR); st = s0 + int(round(e * BEAT / 2 * SR)); f = midi(root)
            bs = lowpass(saw(f, L), 0.08) * np.exp(-np.arange(L) / SR * 6) * 1.7
            add(out, st, bs * 0.55)
    # 16th-note arpeggio lead (square-ish, short plucks); the second half of each 4-bar phrase goes up an octave
    up = 12 if (bar % 4) >= 2 else 0
    pat = [0, 1, 2, 1, 0, 2, 1, 2, 0, 1, 2, 1, 2, 1, 0, 1]
    for i in range(16):
        if bar >= 2 and (i % 4 != 3 or bar % 2 == 0):
            f = midi(tones[pat[i]] + 12 + up); L = int(0.16 * SR); t = np.arange(L) / SR
            sq = np.sign(np.sin(2 * np.pi * f * t)) * 0.6 + np.sin(2 * np.pi * f * t) * 0.4
            sq = sq * np.exp(-t * 16)
            add(out, s0 + int(round(i * BEAT / 4 * SR)), sq * 0.13)
    # pad stab on the bar
    L = int(BAR * SR); t = np.arange(L) / SR; pad = np.zeros(L)
    for m in tones: pad += np.sin(2 * np.pi * midi(m) * t) + 0.5 * np.sin(2 * np.pi * midi(m) * 2 * t)
    pad *= np.minimum(1, t * 20) * np.minimum(1, (BAR - t) * 6) * 0.025
    add(out, s0, pad)
# short feedback echo that wraps around the loop point, so the loop is seamless
d = int(round(BEAT * 0.75 * SR))
out = out + 0.22 * np.roll(out, d) + 0.1 * np.roll(out, 2 * d)
out = np.tanh(out * 1.1)
out /= np.max(np.abs(out)) / 0.8
pcm = (out * 32767).astype('<i2')
open('/tmp/energetic.raw', 'wb').write(pcm.tobytes())
subprocess.run(['ffmpeg', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '/tmp/energetic.raw', '-c:a', 'libvorbis', '-b:a', '64k', sys.argv[1]], check=True, capture_output=True)
print('ok', round(len(out) / SR, 2), 's')

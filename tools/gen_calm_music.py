"""Generates the game's calm background loop from scratch (sine pads and soft bell notes). Original audio, no samples, no third-party material."""
import numpy as np, subprocess, sys
SR = 32000
BPM = 60
BAR = 4 * 60.0 / BPM            # seconds per bar
chords = [  # Am9, Fmaj7, Cmaj7, G6 (frequencies in Hz)
    [110.00, 164.81, 220.00, 261.63, 329.63],
    [87.31, 130.81, 174.61, 220.00, 261.63],
    [130.81, 164.81, 196.00, 246.94, 329.63],
    [98.00, 146.83, 196.00, 246.94, 293.66]]
bell_scale = [440.00, 493.88, 523.25, 587.33, 659.25, 783.99]
rng = np.random.default_rng(7)
bars = len(chords) * 2
n = int(SR * BAR * bars)
out = np.zeros(n)
t_all = np.arange(n) / SR
def env(L, a, r):
    e = np.ones(L); na = int(a * SR); nr = int(r * SR)
    e[:na] = np.linspace(0, 1, na); e[-nr:] = np.minimum(e[-nr:], np.linspace(1, 0, nr)); return e
for b in range(bars):
    ch = chords[b % len(chords)]; L = int(SR * BAR); s = int(b * L)
    t = np.arange(L) / SR
    pad = np.zeros(L)
    for f in ch:
        for det in (-0.6, 0.0, 0.7):
            pad += np.sin(2 * np.pi * (f + det * 0.5) * t + rng.uniform(0, 6.28)) * (0.55 if f < 150 else 0.3)
    pad *= env(L, 1.6, 1.8) * 0.06
    out[s:s + L] += pad[: n - s]
    # soft bell notes on eighth-note grid
    for k in range(8):
        if rng.random() < 0.55:
            f = float(rng.choice(bell_scale)); st = s + int(k * L / 8); ln = int(SR * 2.4); tt = np.arange(ln) / SR
            bell = (np.sin(2 * np.pi * f * tt) + 0.25 * np.sin(2 * np.pi * 2 * f * tt)) * np.exp(-tt * 1.8) * 0.045
            bell[: int(0.01 * SR)] *= np.linspace(0, 1, int(0.01 * SR)); out[st:st + ln] += bell[: max(0, min(ln, n - st))] if st + ln <= n else np.pad(bell[: n - st], (0, 0))
# simple feedback delay for space, wrapped so the loop is seamless
d1, d2 = int(0.37 * SR), int(0.61 * SR)
for _ in range(2):
    out = out + 0.28 * np.roll(out, d1) + 0.18 * np.roll(out, d2)
out = np.roll(out, 0)
out /= np.max(np.abs(out)) / 0.6
# seamless loop: crossfade the last 2 s into the first 2 s
x = int(2 * SR); fade = np.linspace(0, 1, x)
out[:x] = out[:x] * fade + out[-x:] * (1 - fade); out = out[:-x]
pcm = (out * 32767).astype('<i2')
open('/tmp/calm.raw', 'wb').write(pcm.tobytes())
subprocess.run(['ffmpeg', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '/tmp/calm.raw', '-c:a', 'libvorbis', '-b:a', '48k', sys.argv[1]], check=True, capture_output=True)
print('ok', len(out) / SR, 's')

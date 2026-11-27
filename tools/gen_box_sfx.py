"""Generates the reward box sound effects from scratch (sine tones, filtered noise). Original audio, no samples, no third-party material.
Usage: python3 gen_box_sfx.py OUT_DIR"""
import numpy as np, subprocess, sys, os
SR = 32000
rng = np.random.default_rng(11)
def t(d): return np.arange(int(SR * d)) / SR
def ad(n, a, r):
    e = np.ones(n); na = max(1, int(a * SR)); e[:na] = np.linspace(0, 1, na); nr = max(1, int(r * SR)); e[-nr:] *= np.linspace(1, 0, nr); return e
def lp(x, k):  # moving average low-pass
    return np.convolve(x, np.ones(k) / k, mode='same')
def bell(f, d, g=1.0):
    x = t(d); return g * (np.sin(2*np.pi*f*x) + 0.3*np.sin(2*np.pi*2.01*f*x) + 0.12*np.sin(2*np.pi*3.02*f*x)) * np.exp(-x * 5) * ad(len(x), 0.004, 0.05)
def put(out, x, at):
    s = int(at * SR); out[s:s+len(x)] += x[:max(0, len(out)-s)]
def save(name, x):
    x = x / max(1e-6, np.max(np.abs(x))) * 0.8
    open('/tmp/_s.raw', 'wb').write((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-f', 's16le', '-ar', str(SR), '-ac', '1', '-i', '/tmp/_s.raw', '-c:a', 'libvorbis', '-b:a', '56k', os.path.join(sys.argv[1], name)], check=True, capture_output=True)
# rumble that grows, with a rattle
d = 1.1; x = t(d); n = len(x)
rum = lp(rng.standard_normal(n), 60) * 6 * np.linspace(0.3, 1, n) * (0.6 + 0.4*np.sin(2*np.pi*14*x))
low = np.sin(2*np.pi*(55 + 40*x/d)*x) * np.linspace(0.2, 0.9, n)
save('box_shake.ogg', (rum + low) * ad(n, 0.02, 0.08))
# open: whoosh up, then a bright chord burst
out = np.zeros(int(SR * 1.8)); x = t(0.45); w = rng.standard_normal(len(x)); sweep = np.zeros(len(x))
for k, f in enumerate([40, 25, 14, 8, 4]): sweep += lp(w, f) * (k + 1) / 5 * np.linspace(0, 1, len(x))**2
put(out, sweep * 2.0 * ad(len(x), 0.05, 0.05), 0)
for i, f in enumerate([523.25, 659.25, 783.99, 1046.5, 1318.5]): put(out, bell(f, 1.2, 0.7), 0.42 + i * 0.035)
put(out, lp(rng.standard_normal(int(SR*0.25)), 4) * np.linspace(1, 0, int(SR*0.25))**2 * 0.5, 0.42)
save('box_open.ogg', out)
# card reveal: two quick sparkle notes
out = np.zeros(int(SR * 0.7)); put(out, bell(1318.5, 0.5, 0.8), 0); put(out, bell(1975.5, 0.5, 0.6), 0.09); put(out, bell(2637, 0.4, 0.35), 0.17)
save('box_card.ogg', out)
# collect: rising arpeggio
out = np.zeros(int(SR * 1.0))
for i, f in enumerate([523.25, 659.25, 783.99, 1046.5]): put(out, bell(f, 0.6, 0.8), i * 0.09)
save('box_collect.ogg', out)
print('ok')

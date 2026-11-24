"""Generates a reference trace from the Python rules engine used for the concept video.
Java test (EngineCrossCheckTest) replays it and must reach identical states.
Python's move set is restricted to moves ending on the board, as in the Android build."""
import sys, random, copy
sys.path.insert(0, '/downloads/am')
import engine as E
def moves(s, p):
    out = [None]
    for d in E.DIRS:
        for n in (1, 2, 3):
            c = s['pos'][p][0] + E.DIRS[d][0]*n; r = s['pos'][p][1] + E.DIRS[d][1]*n
            if 0 <= c < 7 and 0 <= r < 7: out.append((d, n))
    return out
E.moves = moves
def enc(m): return '-' if m is None else '%s%d' % m
def state_line(s):
    b = ';'.join('%d,%d' % x for x in sorted(s['beacons']))
    q = ' '.join(enc(s['q'][p][i]) for p in 'HC' for i in (0, 1))
    return 'S H=%d,%d C=%d,%d sc=%d,%d beacons=%s q=%s turn=%s w=%s' % (
        *s['pos']['H'], *s['pos']['C'], s['score']['H'], s['score']['C'], b or '_', q, s['turn'], s['winner'] or '_')
lines = []
for seed in range(60):
    rng = random.Random(seed); s = E.new(); lines.append('GAME %d' % seed); lines.append(state_line(s))
    while not s['winner'] and s['n'] < 60:
        p = s['turn']
        depth = 1 + seed % 3
        # AI choice reference (deterministic, noise 0) from the state before the echo? the Java choose() is called after the echo fired
        t = copy.deepcopy(s); E.start_turn(t)
        # choose() in Python expects state where echo not yet applied, mirroring play(); Java Ai.choose is called after echo, so compare via fresh play
        m = E.choose(s, depth, rng, 6)
        evs = E.play(s, p, m)
        lines.append('MOVE %s %s' % (p, enc(m)))
        lines.append(state_line(s))
    lines.append('END')
# deterministic AI checks (noise 0), states taken on turn start (before echo)
lines.append('AI')
rng = random.Random(99)
for g in range(25):
    s = E.new()
    for i in range(rng.randrange(0, 14)):
        if s['winner']: break
        E.play(s, s['turn'], rng.choice(moves(s, s['turn'])))
    if s['winner']: continue
    for depth in (1, 2, 3):
        lines.append(state_line(s)); lines.append('CHOOSE %d %s' % (depth, enc(E.choose(s, depth, None, 0))))
open('/home/sandbox/aftermove-android/app/src/test/resources/aftermove_trace.txt', 'w').write('\n'.join(lines) + '\n')
print(len(lines))

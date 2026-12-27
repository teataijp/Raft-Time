"""How our Echoes stand when nothing happens. The drawn stance is the fighting one; whoever hides behind a shield there, looks down a barrel at
you or hangs in the air gets a second one here: face and chest free from the front, both feet on the ground.
arms: turns of [arm, forearm] in degrees, x bends (minus: forward), z spreads outward. aim: where the weapon points (x to the figure's left, y up,
z ahead), from the grip to its far end; turn: turns the held thing as drawn, in the frame of the figure, x then y then z."""
import numpy as np
R, L = 'right', 'left'
REST = {
 'bram_ostrel': {L: dict(arm=(4, 0, 16), fore=(-22, 0, 0), turn=(0, 84, 0))},
 'nim_saltwhistle': {L: dict(arm=(0, 0, 16), fore=(-14, 0, 0)), R: dict(arm=(4, 0, 34), fore=(-34, 0, 0), turn=(0, 0, 0))},
 'tobin_reyl': {L: dict(arm=(4, 0, 18), fore=(-20, 0, 0), turn=(0, 70, 0))},
 'harlan_deepwell': {L: dict(arm=(4, 0, 14), fore=(-50, 0, 0), turn=(-48, 0, 0)), R: dict(arm=(0, 0, 8), fore=(-10, 0, 0))},
 'tilda_fray': {L: dict(arm=(2, 0, 16), fore=(-12, 0, 0), aim=(.35, -.9, .25))},
 'tam_fray': {R: dict(arm=(2, 0, 16), fore=(-12, 0, 0), aim=(-.35, -.9, .25))},
 'basil_cutwater': {R: dict(arm=(8, 0, 18), fore=(-20, 0, 0), aim=(-.4, -.8, .3)), L: dict(arm=(0, 0, 9), fore=(-10, 0, 0))},
 'caspar_bellweather': {R: dict(arm=(8, 0, 14), fore=(-30, 0, 0), aim=(-.3, -.9, .3)), L: dict(arm=(0, 0, 9), fore=(-10, 0, 0))},
 'fennimore_reef': {L: dict(arm=(4, 0, 18), fore=(-20, 0, 0), turn=(0, 76, 0))},
 'mab_thistledown': {R: dict(arm=(8, 0, 14), fore=(-34, 0, 0), aim=(-.25, -.85, .45)), L: dict(arm=(0, 0, 9), fore=(-10, 0, 0))},
 'briony_hask': {L: dict(arm=(4, 0, 16), fore=(-20, 0, 0), turn=(0, 80, 0))},
 'posy_grimm': {R: dict(turn=(0, 28, 0))},
 'finch_arbor': {R: dict(arm=(6, 0, 12), fore=(-30, 0, 0), aim=(-.2, -.8, .5)), L: dict(arm=(0, 0, 9), fore=(-10, 0, 0))},
 'orson_keel': {R: dict(arm=(4, 0, 18), fore=(-10, 0, 0), turn=(0, 0, 0)), L: dict(arm=(4, 0, 18), fore=(-10, 0, 0), turn=(0, 0, 0))},
 'ashby_crane': {R: dict(arm=(10, 0, 16), fore=(-105, 0, 0), aim=(-.42, .85, -.4)), L: dict(arm=(0, 0, 9), fore=(-10, 0, 0))},
 'rusk_calder': {R: dict(arm=(10, 0, 16), fore=(-105, 0, 0), aim=(-.42, .85, -.4)), L: dict(arm=(0, 0, 9), fore=(-10, 0, 0))},
 'sorrel_knox': {L: dict(arm=(4, 0, 26), fore=(-20, 0, 0), turn=(0, 0, -58)), R: dict(arm=(0, 0, 12), fore=(-14, 0, 0), aim=(-.3, -.6, .4))},
}
# floating companions that are there all the time
STAY = {'finch_arbor': ('float_1', 'float_2')}
LEGS = dict(leg_right=[4, -14, -5], shin_right=[5, 0, 0], leg_left=[-7, 12, 5], shin_left=[7, 0, 0])
def x(a): c, s = np.cos(a), np.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def y(a): c, s = np.cos(a), np.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def z(a): c, s = np.cos(a), np.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
def turn(p): a = np.radians(p[:3]); return z(a[2]) @ y(a[1]) @ x(a[0])
def angles(m): return [round(float(v), 2) for v in np.degrees([np.arctan2(m[2, 1], m[2, 2]), np.arcsin(np.clip(-m[2, 0], -1, 1)), np.arctan2(m[1, 0], m[0, 0])])]
def between(a, b):
    a, b = a / np.linalg.norm(a), np.array(b, float) / np.linalg.norm(b); v = np.cross(a, b); c = a @ b
    if c < -.9999: return y(np.pi)
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]]); return np.eye(3) + k + k @ k / (1 + c)
def rest(who, bones, pose):
    """bones: [(name, parent index, pivot, kind, corners n x 3)]; pose: name to six numbers as drawn. Gives the bones of those drawn in the air as they
    stand on the ground, always, and the bones that are held otherwise at rest."""
    names = [b[0] for b in bones]; ground, out = {}, {}
    def place(p):
        w = []
        for n, up, pivot, _, _ in bones:
            q = p.get(n, [0] * 6); r = turn(q); t = np.array(pivot) + q[3:6] - r @ np.array(pivot); w.append((r, t) if up < 0 else (w[up][0] @ r, w[up][0] @ t + w[up][1]))
        return w
    drawn = place(pose); low = min((c @ r.T + t)[:, 1].min() for (r, t), (_, _, _, kind, c) in zip(drawn, bones) if kind != 'floating' and len(c))
    if low > .8:
        ground.update({k: v + [0, 0, 0] for k, v in LEGS.items()}); ground['hips'] = [0] * 6; b = pose.get('body', [0] * 6); ground['body'] = [b[0] * .3, b[1], b[2] * .3, 0, 0, 0]; pose = {**pose, **ground}
    for side, s in REST.get(who, {}).items():
        m = -1 if side == R else 1; held = {R: 'weapon', L: 'offhand'}[side]
        for part, bone in (('arm', 'arm_'), ('fore', 'forearm_')):
            if part in s: out[bone + side] = [s[part][0], s[part][1] * m, s[part][2] * m, 0, 0, 0]
        if held not in names or not ('aim' in s or 'turn' in s): continue
        i = names.index(held); up = bones[i][1]; was = drawn[i][0]; far = was @ max(bones[i][4] - np.array(bones[i][2]), key=lambda c: c @ c); start = out.get('forearm_' + side, pose.get('forearm_' + side, [0] * 6))[0]
        # nothing goes through the ground: a long thing is held flatter, to the side, a broad one higher
        for k in range(16):
            if 'aim' in s: want = between(far, np.array(s['aim']) * (1 - k / 15) + np.array([m, 0, .25]) * k / 15) @ was
            else:
                want = turn(s['turn']) @ was
                if 'fore' in s: out['forearm_' + side][0] = start - 5 * k
            out[held] = angles(place({**pose, **out})[up][0].T @ want) + [0, 0, 0]; r, t = place({**pose, **out})[i]
            if (bones[i][4] @ r.T + t)[:, 1].min() > -.3: break
    return ground, out
def stow(name, pivot, c):
    """Where a held thing hangs while both hands work, as three rows of a matrix on the body: long things across the back, short ones at the belt."""
    pivot = np.array(pivot, float); mid = (c.min(0) + c.max(0)) / 2; far = max(c - pivot, key=lambda v: v @ v); size = np.linalg.norm(c.max(0) - c.min(0)); m = -1 if name == 'weapon' else 1
    axes = np.linalg.eigh((c - c.mean(0)).T @ (c - c.mean(0)))[1]; long, thin = axes[:, 2], axes[:, 0]; long = -long if long @ far < 0 else long; half = np.abs((c - mid) @ thin).max(); back = size > 14
    to = np.array([-.5 * m, .86, 0]) if back else np.array([0, -1., 0]); to = to / np.linalg.norm(to); out = np.array([0, 0, 1.]) if back else np.array([1., 0, 0]); p = np.array([0, 17.5, -4.4 - (1.6 if m > 0 else 0) - half]) if back else np.array([(6.2 + half) * m, 11, 0])
    q = np.stack([to, out, np.cross(to, out)], 1) @ np.stack([long, thin, np.cross(long, thin)], 1).T; return [round(float(v), 4) for v in np.concatenate([q, (p - q @ mid)[:, None]], 1).ravel()]

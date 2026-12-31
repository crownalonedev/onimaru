"""Writes src/main/resources/animations/sunset_cut.json. Its parts move as one, so their places are worked out here.

    python demo/tools/sunset_cut.py        (in the framework folder)
"""
import json, math, os, random

random.seed(7)
rad, cos, sin = math.radians, math.cos, math.sin
TILT = 20                                   # of the cut, going up to the right
MID = (0, 3.1)                              # the cut goes through here
SUN, R = (0, 4.2, -3), 4                    # the middle of the sun, and how big it is
CUT, CLICK, SLIDE, BURST, HERO, LEAVE, END = 152, 176, 179, 204, 210, 284, 302
tracks, sounds, particles = {}, [], []

def r(v): return [round(x, 3) + 0 for x in v] if isinstance(v, (list, tuple)) else round(v, 3)
def k(at, to, ease=None): return {"at": at, "to": r(to), **({"ease": ease} if ease else {})}
def sound(at, type, volume=1, pitch=1): sounds.append({"at": at, "type": type, "volume": volume, "pitch": pitch})
def burst(at, type, position, count, spread, speed=0, **more): particles.append({"at": at, "type": type, "position": r(position), "count": count, "spread": spread, "speed": speed, **more})
def there(what, start, stop): return [{"at": start, "to": what}, {"at": stop, "to": ""}]
def line(x): return MID[1] + x * math.tan(rad(TILT))      # how high the cut is

# ---------- a path that leads to the gate ----------
for i, z in enumerate((5, 4, 3, 2)):
    at = i * 5
    tracks[f"stone{i}"] = {"block": there("polished_blackstone", at, LEAVE + 8 + i * 2), "position": [k(at, (0, .02, z)), k(at + 5, (0, .06, z), "back-out"), k(LEAVE + 2 + i * 2, (0, .06, z)), k(LEAVE + 8 + i * 2, (0, .01, z), "quad-in")],
        "scale": [k(at, (0, 0, 0)), k(at + 5, (1.5, .1, .8), "quad-out"), k(LEAVE + 2 + i * 2, (1.5, .1, .8)), k(LEAVE + 8 + i * 2, (0, 0, 0), "quad-in")]}
    sound(at, "block.deepslate_tiles.place", .8, .7 + i * .12)
for i, (x, z) in enumerate(((-1.35, 4.5), (1.35, 4.5), (-1.35, 2.5), (1.35, 2.5))):
    at = 8 + i * 3
    tracks[f"lantern{i}"] = {"block": there("lantern", at, LEAVE + 8 + i * 2), "bright": True, "position": [k(at, (x, .01, z)), k(at + 6, (x, .5, z), "back-out"), k(LEAVE + i * 2, (x, .5, z)), k(LEAVE + 8 + i * 2, (x, .01, z), "quad-in")],
        "scale": [k(at, 0), k(at + 6, 1, "back-out"), k(LEAVE + i * 2, 1), k(LEAVE + 8 + i * 2, 0, "quad-in")]}
    sound(at, "block.lantern.place", .7, 1 + i * .1)

# ---------- everything that is cut: (name, block, middle, size, turn, above the cut) ----------
parts = []
def color(part):
    """Red at the bottom, yellow at the top."""
    return ["red_concrete"] * 5 + ["red_concrete_powder"] * 2 + ["orange_concrete"] * 5 + ["orange_concrete_powder"] * 4 + ["yellow_concrete"] * 4, min(19, int(part * 20))
def paint(v): names, n = color((v + R) / 2 / R); return names[n]
def wide(v): return 2 * math.sqrt(R * R - v * v)
# Until the cut it's made of level bands, that come out of the ground one by one.
RISE, SPEED, BAND = 62, .2, .4
for i in range(20):
    v = -R + BAND * (i + .5)
    out = RISE + round((R - v - BAND / 2) / SPEED)          # when its top reaches the ground
    up = RISE + round((R + SUN[1] - .2) / SPEED)
    x, z, size = SUN[0], SUN[2], (wide(v), BAND, .15)
    tracks[f"dawn{i:02d}"] = {"block": [{"at": out, "to": paint(v)}, {"at": CUT + 2, "to": "white_concrete"}, {"at": CUT + 3, "to": ""}], "bright": True,
        "position": [k(out, (x, .01, z)), k(out + 2, (x, BAND / 2, z), "linear"), *([k(up, (x, SUN[1] + v - .2, z), "linear")] if up > out + 2 else []), k(up + 6, (x, SUN[1] + v, z), "sine-out")],
        "scale": [k(out, (size[0], 0, .15)), k(out + 2, size, "linear")]}
# It flashes white in the stroke. In there it's swapped for one with bands along the cut, so it can come apart there.
d = -(SUN[1] - MID[1]) * cos(rad(TILT))
edges = [-R + (d + R) * i / 8 for i in range(8)] + [d + (R - d) * i / 12 for i in range(13)]
for i, (a, b) in enumerate(zip(edges, edges[1:])):
    v = (a + b) / 2
    parts.append((f"sun{i:02d}", paint(v), (SUN[0] - v * sin(rad(TILT)), SUN[1] + v * cos(rad(TILT)), SUN[2]), (wide(v), b - a, .15), TILT, i >= 8))
X, TOP = 2.3, 4.7
for side, x in (("left", -X), ("right", X)):
    c = line(x)
    parts.append((side + "_foot", "red_nether_bricks", (x, c / 2, 0), (.5, c, .5), 0, False))
    parts.append((side + "_top", "red_nether_bricks", (x, (c + TOP) / 2, 0), (.5, TOP - c, .5), 0, True))
    parts.append((side + "_base", "polished_blackstone", (x, .2, 0), (.8, .4, .8), 0, False))
    parts.append((side + "_wing", "blackstone", (x * 1.62, 5.2, 0), (1.5, .3, .75), 14 if x > 0 else -14, True))
parts.append(("beam", "red_nether_bricks", (0, 4.12, 0), (5.6, .3, .3), 0, True))
parts.append(("crown", "red_nether_bricks", (0, 4.8, 0), (6.4, .34, .5), 0, True))
parts.append(("roof", "blackstone", (0, 5.08, 0), (6.4, .26, .75), 0, True))
parts.append(("sign", "gold_block", (0, 4.45, .15), (.5, .5, .2), 0, True))

# When and from where each part of the gate comes in.
LAND = {"left_base": 20, "right_base": 26, "left_foot": 26, "left_top": 26, "right_foot": 32, "right_top": 32, "beam": 41, "crown": 51, "roof": 51, "left_wing": 51, "right_wing": 51, "sign": 57}
FROM = {"beam": (-3.6, 0, 0), "sign": (0, 0, 2)}

def cut(p, turn, s):
    """Where a part above the cut is when it has slid this far, from 0 to 1."""
    lean, slide, gap = 7 * s, 1.25 * s, .42 * min(1, s * 1.6)
    x, y = p[0] - MID[0], p[1] - MID[1]
    a = rad(lean)
    return (MID[0] + x * cos(a) - y * sin(a) - slide * cos(rad(TILT)) - gap * sin(rad(TILT)), MID[1] + x * sin(a) + y * cos(a) - slide * sin(rad(TILT)) + gap * cos(rad(TILT)), p[2]), turn + lean

shards = [p[0] for p in parts]
random.shuffle(shards)
for name, block, middle, size, turn, above in parts:
    pos, rot, scale = [], [k(0, (0, 0, turn))], []
    start = CUT + 3 if name.startswith("sun") else LAND[name] - 9
    if name.startswith("sun"):
        pos.append(k(CUT + 3, middle)); scale.append(k(CUT + 3, size))
    else:
        land = LAND[name]
        way = FROM.get(name, (0, 2.4, 0))
        pos += [k(land - 9, [a + b for a, b in zip(middle, way)]), k(land, middle, "quad-in")]
        scale += [k(land - 9, (0, 0, 0)), k(land - 4, size, "quad-out")]
    at, turned = middle, turn
    if above:
        pos.append(k(SLIDE, middle)); rot.append(k(SLIDE, (0, 0, turn)))
        steps = 6
        for i in range(1, steps + 1):
            t = i / steps
            at, turned = cut(middle, turn, t * t * (3 - 2 * t) if t < 1 else 1)
            when = SLIDE + round((BURST - 2 - SLIDE) * t)
            pos.append(k(when, at, "linear")); rot.append(k(when, (0, 0, turned), "linear"))
    # Then it all flies apart, up and to the sides.
    n = shards.index(name)
    a = rad(-4 + 188 * n / (len(shards) - 1))
    far = 2.8 + random.random() * 1.3
    to = (cos(a) * far * 1.15, max(1.3, SUN[1] + sin(a) * far * .8), at[2] + random.uniform(-.8, 1.6))
    small = [min(s, .55) for s in size]
    pos += [k(BURST, at), k(BURST + 18, to, "quad-out")]
    rot += [k(BURST, (0, 0, turned)), k(BURST + 18, (random.randint(-200, 200), random.randint(-200, 200), turned + random.randint(-200, 200)), "quad-out")]
    scale += [k(BURST, size), k(BURST + 4, small, "quad-out"), k(BURST + 18, (0, 0, 0), "quad-in")]
    tracks[name] = {"block": [{"at": start, "to": "white_concrete"}, {"at": start + 2, "to": block}, {"at": BURST + 18, "to": ""}] if name.startswith("sun") else there(block, start, BURST + 18), **({"bright": True} if name.startswith("sun") else {}), "position": pos, "rotation": rot, "scale": scale}

for at, x in ((20, -X), (26, X)): sound(at, "block.deepslate.place", 1, .6); burst(at, "poof", (x, .1, .3), 6, [.4, .02, .3], .03)
for at, x in ((26, -X), (32, X)): sound(at, "block.anvil.land", .45, .6); burst(at, "poof", (x, .4, .3), 8, [.4, .02, .3], .04)
sound(41, "block.wood.place", 1, .5); sound(41, "block.anvil.land", .4, .8); burst(41, "crit", (-X, 4.12, .3), 12, [.2, .2, .1], .3); burst(41, "crit", (X, 4.12, .3), 12, [.2, .2, .1], .3)
sound(51, "block.anvil.land", .7, .5); sound(51, "entity.generic.explode", .35, 1.3); burst(51, "poof", (0, 4.9, .4), 22, [2.4, .05, .2], .04)
sound(57, "block.bell.use", 1, .8)
sound(62, "block.beacon.activate", 1, .7); sound(108, "block.bell.resonate", .8, .8)
burst(66, "poof", (0, .1, -2.6), 14, [1.6, .02, .2], .03)
burst(64, "cherry_leaves", (0, 4.6, .5), 26, [2.6, .7, 1], 0); burst(110, "cherry_leaves", (0, 5, -.6), 30, [3, .6, .8], 0)

# ---------- the sword ----------
L = 1.2                                     # how far in front of the gate it is
FAR = 4.4                                   # where the stroke starts and ends
def on(x): return (x, line(x), L)
AIM = 360 + 180 + TILT - 45                 # along the cut, with the point first
DROP = 104
tracks["sword"] = {"item": [{"at": DROP, "to": "{sword}"}, {"at": LEAVE + 14, "to": ""}], "bright": True,
    "position": [k(DROP, (0, 5.6, L)), k(DROP + 12, (0, 1.6, L), "quad-in"), k(DROP + 20, (0, 1.6, L)), k(DROP + 34, (0, 3, L), "cubic-out"), k(CUT - 8, (3.7, 4.9, L), "sine-in-out"), k(CUT - 5, (3.8, 5, L), "sine-out"), k(CUT, on(FAR), "sine-in"),
        k(CUT + 6, on(-FAR), "linear"), k(CUT + 12, on(-FAR - .7), "quad-out"), k(CLICK - 2, (-FAR - .7, 1.7, L), "sine-in-out"), k(HERO - 4, (-FAR - .7, 1.7, L)), k(HERO + 14, (0, 2.2, L), "quad-out"), k(LEAVE, (0, 2.3, L), "sine-in-out"), k(LEAVE + 14, (0, 4, L), "back-in")],
    "rotation": [k(DROP, (0, 0, 225)), k(DROP + 20, (0, 0, 225)), k(DROP + 34, (0, 360, 225), "quad-out"), k(CUT - 8, (0, 360, 380), "sine-in-out"), k(CUT - 5, (0, 360, 372), "sine-out"), k(CUT, (0, 360, AIM), "sine-in"),
        k(CUT + 12, (0, 360, AIM)), k(CLICK - 2, (0, 360, 585), "sine-in-out"), k(HERO - 4, (0, 360, 585)), k(HERO + 14, (0, 720, 765), "quad-out"), k(HERO + 32, (0, 755, 765), "sine-in-out"), k(HERO + 52, (0, 685, 765), "sine-in-out"), k(LEAVE, (0, 755, 765), "sine-in-out"), k(LEAVE + 14, (0, 1080, 765), "quad-in")],
    "scale": [k(DROP, 0), k(DROP + 5, 2.2, "back-out"), k(HERO - 4, 2.2), k(HERO + 10, 2.6, "back-out"), k(LEAVE + 2, 2.6), k(LEAVE + 14, 0, "back-in")]}
sound(DROP, "item.trident.throw", 1, .7)
hit = DROP + 12
sound(hit, "item.trident.hit_ground", 1, .7); sound(hit, "block.anvil.land", .6, .7); burst(hit, "crit", (0, .15, L), 24, [.2, .05, .2], .5); burst(hit, "poof", (0, .1, L), 14, [.5, .02, .4], .05)
sound(hit + 8, "item.trident.riptide_1", .7, 1.2); burst(hit + 10, "end_rod", (0, 1.6, L), 12, [.5, .7, .3], .02)
sound(CUT - 8, "block.amethyst_block.chime", 1, .7)

# ---------- the cut ----------
# Letters shine by themselves and grow from their foot, so a long "|" makes the best blade of light. It follows the sword.
tracks["streak"] = {"text": there("<#FFFFFF>|</#FFFFFF>", CUT, CUT + 16), "facing": "fixed", "bright": True, "rotation": [k(CUT, (0, 0, 90 + TILT))], "position": [k(CUT, (FAR + .4, line(FAR + .4), L - .1))],
    "scale": [k(CUT, (6, 0, 1)), k(CUT + 6, (6, 52, 1), "linear"), k(CUT + 9, (7, 54, 1), "sine-out"), k(CUT + 16, (0, 54, 0), "quad-in")]}
sound(CUT, "entity.player.attack.sweep", 1, .6); sound(CUT, "item.trident.riptide_3", .8, 1.6); sound(CUT, "entity.lightning_bolt.impact", .35, 1.8)
for i, x in enumerate((3, 0, -3)): burst(CUT + 1 + i * 2, "sweep_attack", (x, line(x), L + .2), 1, [0, 0, 0])
# Nothing at all, then the click of a sword going home.
sound(CLICK, "block.iron_trapdoor.close", 1, 1.5); sound(CLICK, "item.armor.equip_netherite", 1, 1.3); burst(CLICK, "end_rod", (-FAR - .7, 2.9, L + .1), 5, [.05, .05, .05], .04)
sound(SLIDE, "block.grindstone.use", .9, .5); sound(SLIDE + 10, "block.deepslate.break", .8, .5)
burst(SLIDE, "firework", (0, MID[1], -2.5), 24, [2.4, .5, .1], .02)

# ---------- it bursts ----------
sound(BURST, "entity.generic.explode", 1, .8); sound(BURST, "entity.firework_rocket.large_blast", 1, .8); sound(BURST, "block.glass.break", .8, .6)
burst(BURST, "firework", (0, 3.6, -.8), 90, [1, 1, .3], .28); burst(BURST, "dust", (0, 3.8, -1.5), 90, [2.4, 1.8, .5], 0, color="#FF7A1A", size=2); burst(BURST, "flame", (0, 3.6, -.8), 40, [1.2, 1, .3], .12)
# The petals fall beside the name and behind it, never in front.
for side in (-1, 1): burst(BURST, "cherry_leaves", (side * 3.6, 4.6, -.8), 40, [.7, 1, .8], 0); burst(BURST + 24, "cherry_leaves", (side * 3.8, 5.6, -.8), 24, [.7, .5, .8], 0)
burst(BURST, "cherry_leaves", (0, 4.6, -3), 30, [2, 1, .3], 0)

# ---------- the sword as a prize ----------
sound(HERO, "ui.toast.challenge_complete", 1, 1); burst(HERO + 14, "end_rod", (0, 2.4, L - .4), 14, [1.5, 1.2, .1], .01)
C = (0, 2.45, L - .5)
for i in range(12):
    long = 7 if i % 2 else 4.5
    ray = lambda turn, near: (C[0] - sin(rad(turn)) * near, C[1] + cos(rad(turn)) * near, C[2] - i * .004)
    turns = [(HERO + j * 11, i * 30 + j * 8) for j in range(8)]
    tracks[f"ray{i:02d}"] = {"text": there("<#FFC83D>|</#FFC83D>" if i % 2 else "<#FF7A1A>|</#FF7A1A>", HERO, LEAVE + 8), "facing": "fixed", "bright": True,
        "position": [k(t, ray(a, .75), "linear" if j else None) for j, (t, a) in enumerate(turns)], "rotation": [k(t, (0, 0, a), "linear" if j else None) for j, (t, a) in enumerate(turns)],
        "scale": [k(HERO, (0, 0, 1)), k(HERO + 12, (2.6, long, 1), "back-out"), k(LEAVE, (2.6, long, 1)), k(LEAVE + 8, (0, 0, 1), "quad-in")]}
for name, text, y, big, at in (("title", "<orange><b>{name}</b></orange>", 5, 3.4, HERO + 4), ("about", "<white>One cut is enough</white>", 4.36, 2, HERO + 12)):
    tracks[name] = {"text": there(text, at, LEAVE + 12), "bright": True, "position": [k(at, (0, y - .3, L + .3)), k(at + 9, (0, y, L + .3), "back-out")], "scale": [k(at, 0), k(at + 9, big, "back-out"), k(LEAVE, big), k(LEAVE + 12, 0, "back-in")]}
sound(LEAVE + 2, "entity.illusioner.mirror_move", .7, 1.3); burst(LEAVE + 12, "firework", (0, 4, L), 14, [.1, .1, .1], .1)

out = {"format": 1, "length": END, "moments": {"gate": 51, "sunrise": 62, "strike": DROP + 12, "cut": CUT, "click": CLICK, "burst": BURST, "prize": HERO, "leave": LEAVE},
    "preview": {"sword": "iron_sword", "name": "Sunsplitter"}, "tracks": tracks, "particles": sorted(particles, key=lambda p: p["at"]), "sounds": sorted(sounds, key=lambda s: s["at"])}

def write(value, deep=0):
    """One key a line, so a change is easy to see."""
    pad = "  " * deep
    if isinstance(value, dict) and deep < 3: return "{\n" + ",\n".join(f'{pad}  "{n}": {write(v, deep + 1)}' for n, v in value.items()) + "\n" + pad + "}"
    if isinstance(value, list) and value and isinstance(value[0], dict): return "[\n" + ",\n".join(pad + "  " + json.dumps(v) for v in value) + "\n" + pad + "]"
    return json.dumps(value)
path = os.path.join(os.path.dirname(__file__), "../src/main/resources/animations/sunset_cut.json")
open(path, "w", encoding="utf-8", newline="\n").write(write(out) + "\n")
print(len(tracks), "tracks")

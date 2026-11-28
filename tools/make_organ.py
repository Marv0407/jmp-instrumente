"""Erzeugt die Modelle der Multiblock-Orgel (Pfeifenwand + Spieltisch).

Die Pfeifenwand wird je Groesse als ein grosses 3D-Modell entworfen (Untergehaeuse, Pfeifenfelder mit Tuermen,
Gesims, Kronen) und dann in 16x16-Zellen zerschnitten: jeder Pfeifenblock bekommt das Stueck, das in seiner Zelle liegt.

Aufruf:  py tools/make_organ.py [--vorschau]
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/jmp_instrumente"
NS = "jmp_instrumente"

# Muss mit OrganTier.java uebereinstimmen (Index = tier-Eigenschaft)
TIERS = [None, (2, 2), (2, 3), (4, 3), (4, 4), (5, 5), (7, 9), (9, 12)]

TEX = {
    "pipe": f"{NS}:block/organ_pipe",
    "pipe_top": f"{NS}:block/organ_pipe_top",
    "mouth": f"{NS}:block/organ_mouth",
    "wood": f"{NS}:block/organ_wood",
    "panel": f"{NS}:block/organ_panel",
    "back": f"{NS}:block/organ_back",
    "gold": f"{NS}:block/organ_gold",
}


# ---------------------------------------------------------------- Texturen

def _px(img, x, y, c):
    img.putpixel((x, y), tuple(max(0, min(255, int(v))) for v in c) + (255,))


def make_textures():
    out = ASSETS / "textures/block"
    out.mkdir(parents=True, exist_ok=True)
    # Pfeifenmetall: Zylinder-Schattierung quer, leicht unruhig laengs
    shade = [0.50, 0.66, 0.82, 0.95, 1.00, 0.96, 0.90, 0.84, 0.78, 0.73, 0.68, 0.63, 0.58, 0.53, 0.48, 0.42]
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            n = ((x * 31 + y * 17) % 7 - 3) * 1.5
            _px(img, x, y, (206 * shade[x] + n, 210 * shade[x] + n, 220 * shade[x] + n))
    img.save(out / "organ_pipe.png")
    # offene Pfeife von oben: dunkler Kern, heller Rand
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            edge = min(x, y, 15 - x, 15 - y)
            c = (190, 194, 204) if edge < 3 else (28, 28, 32)
            _px(img, x, y, c)
    img.save(out / "organ_pipe_top.png")
    # Labium (Pfeifenmund)
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            c = (24, 24, 28) if y >= 3 else (120, 122, 130)
            _px(img, x, y, c)
    img.save(out / "organ_mouth.png")
    # Holz (dunkle Eiche, laengs gemasert)
    def wood(base, var=10):
        im = Image.new("RGBA", (16, 16))
        for x in range(16):
            for y in range(16):
                g = ((x * 7 + (y // 3) * 3) % 5 - 2) * var / 4
                seam = -14 if x % 8 == 0 else 0
                _px(im, x, y, (base[0] + g + seam, base[1] + g * 0.7 + seam, base[2] + g * 0.4 + seam * 0.6))
        return im
    wood((78, 46, 24)).save(out / "organ_wood.png")
    wood((34, 20, 12), 6).save(out / "organ_back.png")
    # Fuellung mit Rahmen (Untergehaeuse)
    img = wood((72, 42, 22))
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15):
                _px(img, x, y, (104, 64, 34))
            elif x in (2, 13) and 2 <= y <= 13 or y in (2, 13) and 2 <= x <= 13:
                _px(img, x, y, (176, 132, 52))
            elif 3 <= x <= 12 and 3 <= y <= 12:
                r, g, b, _ = img.getpixel((x, y))
                _px(img, x, y, (r * 0.85, g * 0.85, b * 0.85))
    img.save(out / "organ_panel.png")
    # Gold (Schnitzwerk)
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            k = 0.82 + 0.18 * math.sin((x + y * 0.6) * 0.9) + (0.08 if (x + y) % 5 == 0 else 0)
            _px(img, x, y, (226 * k, 176 * k, 70 * k))
    img.save(out / "organ_gold.png")


# ---------------------------------------------------------------- Entwurf der Fassade

class Box:
    """Quader in Fassaden-Koordinaten: u nach rechts (vom Betrachter), v nach oben, w nach vorn (16 = Vorderkante)."""

    def __init__(self, u1, v1, w1, u2, v2, w2, tex, kind="solid", top=None, front=None):
        self.u1, self.v1, self.w1 = min(u1, u2), min(v1, v2), min(w1, w2)
        self.u2, self.v2, self.w2 = max(u1, u2), max(v1, v2), max(w1, w2)
        self.tex = tex
        self.kind = kind          # "pipe": Schattierung ueber die Breite gestreckt
        self.top = top or tex     # Textur oben/unten
        self.front = front or tex  # Textur vorne


def pipe(boxes, uc, d, v0, v_top, w_front, mouth=True):
    """Eine Pfeife: Fuss (schmal), Koerper, Labium."""
    u1, u2 = uc - d / 2, uc + d / 2
    foot = max(2.0, min(6.0, (v_top - v0) * 0.18))
    fw = max(1.0, d - 2)
    wb = w_front - d
    wc = (w_front + wb) / 2
    boxes.append(Box(uc - fw / 2, v0, wc - fw / 2, uc + fw / 2, v0 + foot, wc + fw / 2, "pipe", "pipe",
                     top="pipe"))
    boxes.append(Box(u1, v0 + foot, wb, u2, v_top, w_front, "pipe", "pipe", top="pipe_top"))
    if mouth and v_top - v0 > 8:
        mh = max(1.5, min(3.0, d * 0.6))
        my = v0 + foot + min(3.0, (v_top - v0) * 0.08)
        boxes.append(Box(u1 + 0.5, my, w_front, u2 - 0.5, my + mh, w_front + 0.05, "mouth"))


def field_pipes(boxes, u1, u2, v0, v1, d, w_front, shape, rise=0.0):
    """Fuellt ein Feld [u1,u2] mit Pfeifen des Durchmessers d. shape: 'tower' (Mitte hoch) oder 'flat' (V-Form)."""
    gap = 1.0
    n = max(1, int((u2 - u1 + gap) // (d + gap)))
    total = n * d + (n - 1) * gap
    start = u1 + (u2 - u1 - total) / 2 + d / 2
    hz = v1 - v0
    for i in range(n):
        uc = start + i * (d + gap)
        t = 0.0 if n == 1 else abs(i - (n - 1) / 2) / ((n - 1) / 2)  # 0 Mitte, 1 Rand
        if shape == "tower":
            top = v1 - t * hz * 0.10
            wf = w_front - t * 1.5     # runde Turmform: Mitte vorn
        else:
            top = v1 - hz * 0.30 * (1 - t) - rise
            wf = w_front
        pipe(boxes, uc, d, v0, top, wf)


def crown(boxes, u1, u2, v0, height, w1, w2):
    """Stufenkrone aus Gold ueber einem Turm."""
    steps = max(1, int(height // 2))
    width = u2 - u1
    for s in range(steps):
        k = s / steps
        inset = width * 0.45 * k
        boxes.append(Box(u1 + inset, v0 + s * 2, w1 + 1, u2 - inset, v0 + s * 2 + 2, w2 - 1 - k * 2, "gold"))


def story(boxes, u1, u2, v0, v1, pattern, d_tower, d_flat, w_tower, w_flat, with_crowns, crown_h):
    """Ein Pfeifengeschoss: Felder nach Muster (T = Turm, F = Flachfeld), getrennt durch schmale Lisenen."""
    towers = pattern.count("T")
    flats = pattern.count("F")
    sep = 1.0
    inner = (u2 - u1) - sep * (len(pattern) - 1)
    n_center = 5 if towers >= 3 and (u2 - u1) > 96 else 3
    tw = 3 * (d_tower + 1) + 1
    tw_center = n_center * (d_tower + 1) + 1
    tower_widths = []
    for i, c in enumerate(pattern):
        if c == "T":
            center = towers >= 3 and i == len(pattern) // 2
            tower_widths.append(tw_center if center else tw)
    fw = (inner - sum(tower_widths)) / flats if flats else 0
    if flats and fw < d_flat + 2:
        # zu schmal: Tuerme verkleinern
        scale = (inner - flats * (d_flat + 2)) / sum(tower_widths)
        tower_widths = [w * scale for w in tower_widths]
        fw = d_flat + 2
    u = u1
    ti = 0
    hz = v1 - v0
    for i, c in enumerate(pattern):
        if c == "T":
            w = tower_widths[ti]
            ti += 1
            center = towers >= 3 and i == len(pattern) // 2
            # Turmrueckwand und Turmgesims
            boxes.append(Box(u, v0, 3, u + w, v1, w_tower - d_tower - 0.5, "back"))
            field_pipes(boxes, u + 0.5, u + w - 0.5, v0, v1 - 1, d_tower, w_tower, "tower")
            boxes.append(Box(u - 0.5, v1, 3, u + w + 0.5, v1 + 2, min(16.0, w_tower + 1), "wood", front="gold"))
            if with_crowns:
                crown(boxes, u, u + w, v1 + 2, crown_h * (1.0 if center else 0.7), 3, min(16.0, w_tower + 1))
        else:
            w = fw
            boxes.append(Box(u, v0, 3, u + w, v1, w_flat - d_flat - 0.5, "back"))
            field_pipes(boxes, u + 0.5, u + w - 0.5, v0, v1 - 3, d_flat, w_flat, "flat")
            # Schleierbrett (geschnitzte Blende) oben im Flachfeld
            boxes.append(Box(u, v1 - 3, w_flat - 1, u + w, v1, w_flat, "gold"))
        u += w
        if i < len(pattern) - 1:
            boxes.append(Box(u, v0, 3, u + sep, v1, w_flat + 1, "wood"))
            u += sep


def design(W, H):
    """Gesamte Fassade fuer W x H Bloecke."""
    Wp, Hp = 16 * W, 16 * H
    boxes = []
    if W == 1:
        # einzelner, noch nicht verbundener Pfeifenblock
        boxes.append(Box(0, 0, 0, 16, 16, 3, "back"))
        boxes.append(Box(0, 0, 3, 16, 3, 14, "panel"))
        boxes.append(Box(0, 3, 2, 16, 4, 15, "gold"))
        boxes.append(Box(0, 4, 3, 2, 14, 13, "wood"))
        boxes.append(Box(14, 4, 3, 16, 14, 13, "wood"))
        boxes.append(Box(0, 14, 2, 16, 16, 14, "wood", top="wood", front="gold"))
        field_pipes(boxes, 2.5, 13.5, 4, 14, 2, 11, "flat")
        return boxes

    base_h = {2: 8, 3: 10, 4: 12, 5: 14, 9: 22, 12: 28}[H]
    crown_h = {2: 3, 3: 4, 4: 5, 5: 6, 9: 10, 12: 12}[H]
    post = 2 if W <= 2 else (3 if W <= 5 else 4)
    d_t = {2: 3, 3: 3, 4: 3, 5: 4, 9: 5, 12: 6}[H]
    d_f = max(2, d_t - (2 if H >= 9 else 1))
    pattern = {(2, 2): "FTF", (2, 3): "FTF", (4, 3): "TFT", (4, 4): "FTFTF", (5, 5): "TFTFT",
               (7, 9): "TFTFT", (9, 12): "TFFTFFT"}[(W, H)]

    # Rueckwand
    boxes.append(Box(0, 0, 0, Wp, Hp - crown_h - 3, 3, "back"))
    # Untergehaeuse mit Fuellungen, Sockel, Kaempfergesims
    boxes.append(Box(0, 0, 3, Wp, base_h, 15, "wood", front="panel"))
    boxes.append(Box(0, 0, 3, Wp, 2, 16, "back"))
    boxes.append(Box(-0.0, base_h, 2, Wp, base_h + 2, 16, "wood", front="gold", top="wood"))
    p0 = base_h + 2
    p1 = Hp - crown_h - 3          # Oberkante Pfeifenzone (darueber Kranzgesims und Kronen)
    # Seitenpfosten
    boxes.append(Box(0, p0, 3, post, p1 + 3, 15, "wood"))
    boxes.append(Box(Wp - post, p0, 3, Wp, p1 + 3, 15, "wood"))
    u1, u2 = post, Wp - post

    if H >= 9:
        # zwei Geschosse: unten Brustwerk (kleine Pfeifen), oben Hauptwerk mit Tuermen
        split = p0 + (p1 - p0) * 0.34
        lower = "F" * max(3, W // 2)
        story(boxes, u1, u2, p0, split - 3, lower, d_f, d_f - 1 if d_f > 2 else 2, 13, 11, False, 0)
        boxes.append(Box(0, split - 3, 2, Wp, split, 16, "wood", front="gold"))
        story(boxes, u1, u2, split, p1, pattern, d_t, d_f, 15, 11, True, crown_h)
    else:
        story(boxes, u1, u2, p0, p1, pattern, d_t, d_f, 15, 11, True, crown_h)
    # Kranzgesims ueber den Flachfeldern (die Tuerme haben eigene Gesimse und Kronen)
    boxes.append(Box(0, p1, 2, Wp, p1 + 2, 13, "wood", front="gold"))
    boxes.append(Box(0, p1 + 2, 3, Wp, p1 + 3, 12, "gold"))
    return boxes


# ---------------------------------------------------------------- Zerschneiden in Bloecke

FACE_DIRS = ("north", "south", "east", "west", "up", "down")


def to_elements(boxes, ci, cj):
    """Schneidet alle Quader auf Zelle (ci, cj) zu und wandelt in Block-Modellkoordinaten (Front = Norden)."""
    cu, cv = 16 * ci, 16 * cj
    elements = []
    for b in boxes:
        u1, u2 = max(b.u1, cu), min(b.u2, cu + 16)
        v1, v2 = max(b.v1, cv), min(b.v2, cv + 16)
        w1, w2 = max(b.w1, 0.0), min(b.w2, 16.0)
        if u2 - u1 < 0.01 or v2 - v1 < 0.01 or w2 - w1 < 0.01:
            continue
        cut = {"left": u1 > b.u1 + 1e-6, "right": u2 < b.u2 - 1e-6,
               "down": v1 > b.v1 + 1e-6, "up": v2 < b.v2 - 1e-6}
        lu1, lu2, lv1, lv2 = u1 - cu, u2 - cu, v1 - cv, v2 - cv
        frm = [round(16 - lu2, 3), round(lv1, 3), round(16 - w2, 3)]
        to = [round(16 - lu1, 3), round(lv2, 3), round(16 - w1, 3)]
        faces = {}
        # Facing in Fassadenbegriffen: vorne=north, hinten=south, links(u klein)=east, rechts=west
        side_map = {"north": "front", "south": "back", "east": "left", "west": "right", "up": "up", "down": "down"}
        for d in FACE_DIRS:
            role = side_map[d]
            if role in ("left", "right", "up", "down") and cut.get(role):
                continue
            if role in ("up", "down"):
                tex = b.top
            elif role == "front":
                tex = b.front
            else:
                tex = b.tex
            face = {"texture": "#" + tex}
            if b.kind == "pipe" and tex == "pipe" and role in ("front", "back", "left", "right"):
                # Schattierung ueber die ganze Pfeifenbreite strecken
                if role in ("front", "back"):
                    a = (u1 - b.u1) / (b.u2 - b.u1) * 16
                    z = (u2 - b.u1) / (b.u2 - b.u1) * 16
                else:
                    a = (w1 - b.w1) / (b.w2 - b.w1) * 16
                    z = (w2 - b.w1) / (b.w2 - b.w1) * 16
                if role in ("back", "right"):
                    a, z = 16 - z, 16 - a
                face["uv"] = [round(a, 3), 0, round(z, 3), 16]
            faces[d] = face
        if faces:
            elements.append({"from": frm, "to": to, "faces": faces})
    return elements


def model(elements):
    tex = dict(TEX)
    tex["particle"] = TEX["wood"]
    return {"textures": tex, "elements": elements}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")


ROT = {"north": 0, "east": 90, "south": 180, "west": 270}


def make_pipes():
    mdir = ASSETS / "models/block/organ"
    for old in mdir.glob("*.json") if mdir.exists() else []:
        old.unlink()
    parts = []
    single = to_elements(design(1, 1), 0, 0)
    write_json(mdir / "pipes_single.json", model(single))
    for f, r in ROT.items():
        parts.append({"when": {"tier": "0", "facing": f}, "apply": {"model": f"{NS}:block/organ/pipes_single", "y": r}})
    stats = []
    for t, size in enumerate(TIERS):
        if size is None:
            continue
        W, H = size
        boxes = design(W, H)
        n = 0
        for i in range(W):
            for j in range(H):
                els = to_elements(boxes, i, j)
                n += len(els)
                name = f"t{t}_{i}_{j}"
                write_json(mdir / f"{name}.json", model(els))
                for f, r in ROT.items():
                    parts.append({"when": {"tier": str(t), "px": str(i), "py": str(j), "facing": f},
                                  "apply": {"model": f"{NS}:block/organ/{name}", "y": r}})
        stats.append(f"{W}x{H}: {n} Elemente")
    write_json(ASSETS / "blockstates/organ_pipes.json", {"multipart": parts})
    write_json(ASSETS / "models/item/organ_pipes.json", {
        "parent": f"{NS}:block/organ/pipes_single",
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.40, 0.40, 0.40]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.40, 0.40, 0.40]},
        }})
    print("Pfeifenwand: " + ", ".join(stats))


# ---------------------------------------------------------------- Spieltisch

def make_console():
    w, k, g, p = "#wood", "#keys", "#gold", "#panel"

    def faces(default, **over):
        f = {d: {"texture": default} for d in FACE_DIRS}
        for d, t in over.items():
            f[d] = {"texture": t}
        return f

    els = [
        {"from": [1, 0, 6], "to": [15, 7, 16], "faces": faces(w, north=p)},          # Unterbau
        {"from": [0, 0, 2], "to": [1, 7, 16], "faces": faces(w)},                   # Wange links
        {"from": [15, 0, 2], "to": [16, 7, 16], "faces": faces(w)},                 # Wange rechts
        {"from": [1, 5, 2], "to": [15, 7, 6], "faces": faces(w, up=k)},             # Manual 1
        {"from": [1, 7, 5], "to": [15, 9, 9], "faces": faces(w, up=k)},             # Manual 2
        {"from": [0, 7, 9], "to": [16, 15, 16], "faces": faces(w, north=p)},        # Aufsatz
        {"from": [0, 15, 8], "to": [16, 16, 16], "faces": faces(g)},                # Gesims
        {"from": [3, 9, 8], "to": [13, 13, 9], "faces": faces(w)},                  # Notenpult
        {"from": [0, 0, 0], "to": [16, 1, 3], "faces": faces(w)},                   # Pedal-Leiste
    ]
    # Registerzuege links und rechts vom Notenpult
    for side in (1.2, 13.4):
        for row in range(3):
            for col in range(1):
                x = side + col * 1.4
                y = 9.6 + row * 1.7
                els.append({"from": [x, y, 8.2], "to": [x + 1.2, y + 1.2, 9], "faces": faces(g, north="#knob")})
    tex = {"wood": f"{NS}:block/organ_wood", "keys": f"{NS}:block/organ_keys", "gold": f"{NS}:block/organ_gold",
           "panel": f"{NS}:block/organ_panel", "knob": f"{NS}:block/organ_pipe_top", "particle": f"{NS}:block/organ_wood"}
    # Versatz um einen halben Block (bei gerader Wandbreite mittig); rechts vom Betrachter ist bei Nordfront -x
    shifts = {"none": ("organ_console", 0), "right": ("organ_console_right", -8), "left": ("organ_console_left", 8)}
    def default_uv(e, d):
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        return {"down": [x1, 16 - z2, x2, 16 - z1], "up": [x1, z1, x2, z2],
                "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1], "south": [x1, 16 - y2, x2, 16 - y1],
                "west": [z1, 16 - y2, z2, 16 - y1], "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1]}[d]

    # feste UVs aus der unverschobenen Lage, sonst rechnet Minecraft sie ausserhalb 0..16 (fremde Texturen)
    for e in els:
        for d, f in e["faces"].items():
            f.setdefault("uv", [round(v, 3) for v in default_uv(e, d)])
    for shift, (name, dx) in shifts.items():
        moved = []
        for e in els:
            m = json.loads(json.dumps(e))
            m["from"][0] += dx
            m["to"][0] += dx
            moved.append(m)
        write_json(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/block", "textures": tex,
                                                          "elements": moved})
    write_json(ASSETS / "models/item/organ_console.json", {"parent": f"{NS}:block/organ_console"})
    variants = {}
    for d, r in ROT.items():
        for shift, (name, _) in shifts.items():
            v = {"model": f"{NS}:block/{name}"}
            if r:
                v["y"] = r
            variants[f"facing={d},shift={shift}"] = v
    write_json(ASSETS / "blockstates/organ_console.json", {"variants": variants})


# ---------------------------------------------------------------- Vorschau (Frontansicht)

def preview(path):
    """Rendert alle Groessen in Frontansicht (nur Nordflaechen, nach Tiefe sortiert) in ein Bild."""
    texdir = ASSETS / "textures/block"
    texs = {k: Image.open(texdir / (v.split("/")[-1] + ".png")).convert("RGBA") for k, v in TEX.items()}
    S = 4  # Pixel pro Modellpixel
    imgs = []
    for size in TIERS[1:]:
        W, H = size
        img = Image.new("RGBA", (16 * W * S + 8, 16 * H * S + 8), (150, 170, 190, 255))
        boxes = design(W, H)
        quads = []
        for b in boxes:
            quads.append((b.w2, b))
        for wdepth, b in sorted(quads, key=lambda q: q[0]):
            tex = texs[b.front]
            x1, x2 = int(b.u1 * S), int(b.u2 * S)
            y1, y2 = int((16 * H - b.v2) * S), int((16 * H - b.v1) * S)
            if x2 - x1 < 1 or y2 - y1 < 1:
                continue
            if b.kind == "pipe" and b.front == "pipe":
                t = tex.resize((x2 - x1, y2 - y1), Image.BILINEAR)
            else:
                # Kacheln in Modellpixeln
                t = Image.new("RGBA", (x2 - x1, y2 - y1))
                big = tex.resize((16 * S, 16 * S), Image.NEAREST)
                for ox in range(-(x1 % (16 * S)), x2 - x1, 16 * S):
                    for oy in range(-(y1 % (16 * S)), y2 - y1, 16 * S):
                        t.paste(big, (ox, oy))
            # Tiefe abdunkeln
            dark = 0.55 + 0.45 * (wdepth / 16)
            px = t.load()
            for yy in range(t.height):
                for xx in range(t.width):
                    r, g, bb, a = px[xx, yy]
                    px[xx, yy] = (int(r * dark), int(g * dark), int(bb * dark), a)
            img.alpha_composite(t, (x1 + 4, y1 + 4))
        # Blockraster andeuten
        for i in range(W + 1):
            for y in range(0, img.height, 6):
                img.putpixel((min(i * 16 * S + 4, img.width - 1), y), (255, 0, 0, 255))
        for j in range(H + 1):
            for x in range(0, img.width, 6):
                img.putpixel((x, min(j * 16 * S + 4, img.height - 1)), (255, 0, 0, 255))
        imgs.append(img)
    total_w = sum(i.width for i in imgs) + 20 * len(imgs)
    total_h = max(i.height for i in imgs)
    sheet = Image.new("RGBA", (total_w, total_h), (40, 40, 40, 255))
    x = 0
    for i in imgs:
        sheet.alpha_composite(i, (x, total_h - i.height))
        x += i.width + 20
    sheet.save(path)


def main():
    make_textures()
    make_pipes()
    make_console()
    if "--vorschau" in sys.argv:
        out = Path(sys.argv[sys.argv.index("--vorschau") + 1])
        preview(out)
        print("Vorschau:", out)


if __name__ == "__main__":
    main()

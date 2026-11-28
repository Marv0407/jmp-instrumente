"""Erzeugt Modelle, Texturen, Rezepte, Tags und Sprachtexte fuer JMP Instrumente.

Aufruf:  py tools/make_assets.py
Die Hand-Modelle (3D) basieren auf den Modellen aus Immersive Melodies (GPL-3.0, Jar in libs/),
umgefaerbt und skaliert. Die Inventar-Icons sind eigene Pixel-Grafiken (unten als Text).
"""
import io
import json
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/jmp_instrumente"
DATA = RES / "data"
IM_JAR = next((ROOT / "libs").glob("immersive_melodies-*.jar"))
NS = "jmp_instrumente"

# id: (Vorlage aus Immersive Melodies, Farbverlauf dunkel->hell, Skalierung, de, en)
INSTRUMENTS = {
    "electric_guitar": ("lute", ["#1a0d0d", "#7a1010", "#c8282a", "#f0f0f0"], 1.0, "E-Gitarre", "Electric Guitar"),
    "banjo": ("lute", ["#3b2414", "#8a5a33", "#d9c39a", "#fbf3df"], 0.95, "Banjo", "Banjo"),
    "harp": ("triangle", ["#3a2208", "#8a5a1c", "#d4a640", "#fff0b0"], 1.3, "Harfe", "Harp"),
    "violin": ("vielle", ["#2a1006", "#7a3210", "#c0601c", "#f0b060"], 0.9, "Geige", "Violin"),
    "cello": ("vielle", ["#1e0c05", "#5c2810", "#9c4c20", "#d89050"], 1.35, "Cello", "Cello"),
    "double_bass": ("vielle", ["#160903", "#4a200c", "#80401a", "#c07a40"], 1.6, "Kontrabass", "Double Bass"),
    "clarinet": ("didgeridoo", ["#0c0c0e", "#26262b", "#55555e", "#d8d8e0"], 0.7, "Klarinette", "Clarinet"),
    "oboe": ("didgeridoo", ["#140a06", "#3a2218", "#6a4a3a", "#e0d8c8"], 0.65, "Oboe", "Oboe"),
    "pan_flute": ("flute", ["#4a3010", "#9a7038", "#d8b878", "#f8e8c0"], 0.8, "Panflöte", "Pan Flute"),
    "harmonica": ("flute", ["#202028", "#606070", "#b0b0c0", "#f4f4ff"], 0.45, "Mundharmonika", "Harmonica"),
    "french_horn": ("trumpet", ["#4a2a00", "#a06a10", "#e0b040", "#fff4c0"], 1.0, "Waldhorn", "French Horn"),
    "trombone": ("trumpet", ["#504010", "#b09020", "#f0d050", "#fffbd8"], 1.25, "Posaune", "Trombone"),
    "tuba": ("trumpet", ["#303038", "#70707c", "#b8b8c4", "#f8f8ff"], 1.5, "Tuba", "Tuba"),
    "keyboard": ("piano", ["#0a0a0c", "#2a2a30", "#707078", "#f4f4f4"], 1.0, "Keyboard", "Keyboard"),
    "organ": ("piano", ["#1c0e06", "#5a3014", "#a87838", "#f0e0b0"], 1.1, "Orgel", "Organ"),
}

# Rezepte: Muster und Zutaten (Vanilla, damit nichts von anderen Mods abhaengt)
RECIPES = {
    "electric_guitar": (["  I", "RS ", "RR "], {"I": "minecraft:iron_ingot", "S": "minecraft:string", "R": "minecraft:redstone"}),
    "banjo": (["  I", "LS ", "PP "], {"I": "minecraft:stick", "S": "minecraft:string", "L": "minecraft:leather", "P": "#minecraft:planks"}),
    "harp": (["GS ", "GSS", "PPG"], {"G": "minecraft:gold_ingot", "S": "minecraft:string", "P": "#minecraft:planks"}),
    "violin": (["  I", " S ", "PP "], {"I": "minecraft:stick", "S": "minecraft:string", "P": "#minecraft:planks"}),
    "cello": (["  I", "PS ", "PPP"], {"I": "minecraft:stick", "S": "minecraft:string", "P": "#minecraft:planks"}),
    "double_bass": (["  I", "PSP", "PPP"], {"I": "minecraft:stick", "S": "minecraft:string", "P": "#minecraft:logs"}),
    "clarinet": (["  B", " B ", "I  "], {"B": "minecraft:blackstone", "I": "minecraft:iron_nugget"}),
    "oboe": (["  B", " B ", "I  "], {"B": "minecraft:dark_oak_planks", "I": "minecraft:iron_nugget"}),
    "pan_flute": (["BBB", "SSS"], {"B": "minecraft:bamboo", "S": "minecraft:string"}),
    "harmonica": (["INI"], {"I": "minecraft:iron_ingot", "N": "minecraft:note_block"}),
    "french_horn": (["GGG", "G G", " GN"], {"G": "minecraft:gold_ingot", "N": "minecraft:note_block"}),
    "trombone": (["CCC", "C N", "CCC"], {"C": "minecraft:copper_ingot", "N": "minecraft:note_block"}),
    "tuba": (["III", "I I", "INI"], {"I": "minecraft:iron_ingot", "N": "minecraft:note_block"}),
    "keyboard": (["QQQ", "NRN"], {"Q": "minecraft:quartz", "N": "minecraft:note_block", "R": "minecraft:redstone"}),
    "organ": (["III", "NNN", "PPP"], {"I": "minecraft:iron_ingot", "N": "minecraft:note_block", "P": "#minecraft:planks"}),
}

# Inventar-Icons, 16x16. Zeichen -> Farbe je Icon (". " = transparent)
ICONS = {
    "electric_guitar": ("""
..............ss
.............sk.
............kk..
...........kw...
..........kw....
.........kw.....
...rrr..kw......
..rrrrrkw.......
.rrrrrkwr.......
.rrrwkwrr.......
..rrwbwrr.......
.rrrrwrrrr......
rrrrrrrrrr......
rrrrrrrrr.......
.rrrrrrr........
..rrrr..........""", {"r": "#c8282a", "k": "#222222", "w": "#e8e8e8", "s": "#9a9aa0", "b": "#111111"}),
    "banjo": ("""
..............hh
.............hn.
............nn..
...........nw...
..........nw....
.........nw.....
....ooo.nw......
...occcnw.......
..occcnwco......
..occnwcco......
..ocnwccco......
..occwccco......
...occccco......
....ooooo.......
................
................""", {"o": "#6a4022", "c": "#f3ead2", "n": "#5a3a1e", "w": "#cfcfcf", "h": "#8a5a33"}),
    "harp": ("""
..gggg..........
.gggggggg.......
.gg..wwggggg....
.gg..w.w..gggg..
.gg..w.w.w..ggg.
.gg..w.w.w.w.gg.
.gg..w.w.w.w.gg.
.gg..w.w.w.w.g..
.gg..w.w.w.wgg..
.gg..w.w.w.gg...
.gg..w.w.wgg....
.gg..w.w.gg.....
.gg..w.wgg......
.gg..w.gg.......
.gggggggggg.....
.bbbbbbbbbb.....""", {"g": "#d4a640", "w": "#f4f0e0", "b": "#7a4e18"}),
    "violin": ("""
..............ss
.............sd.
............dd..
...........dk...
..........dk....
.........dk.....
....ooo.dk......
...ooooodk......
...oooowkoo.....
....oowkoo......
...ooowkooo.....
..oooowkoooo....
..ooowoooooo....
...oooooooo.....
....oooooo......
................""", {"o": "#b8561a", "d": "#2a1408", "k": "#1a1a1a", "w": "#e0d6c0", "s": "#5a2a10"}),
    "cello": ("""
.............s..
............dd..
...........dk...
..........dk....
.....ooo.dk.....
....oooodk......
....ooodkoo.....
.....owkoo......
....oowkooo.....
...ooowkoooo....
..oooowkooooo...
..ooowkoooooo...
..oooooooooo....
...oooooooo.....
....oooooo......
.....kk.........""", {"o": "#8a4018", "d": "#2a1408", "k": "#1a1a1a", "w": "#e0d6c0", "s": "#5a2a10"}),
    "double_bass": ("""
............ss..
...........dd...
..........dk....
....ooo..dk.....
...oooo.dk......
...ooo.dk.......
...oooodkoo.....
....oowkooo.....
...ooowkoooo....
..ooowkooooo....
.oooowkoooooo...
.ooowkooooooo...
.ooooooooooo....
..ooooooooo.....
...ooooooo......
.....kk.........""", {"o": "#6a3010", "d": "#2a1408", "k": "#1a1a1a", "w": "#d8ccb0", "s": "#4a2008"}),
    "clarinet": ("""
...............m
..............ms
.............kk.
............kk..
...........ks...
..........kk....
.........ks.....
........kk......
.......ks.......
......kk........
.....ks.........
....kk..........
...kkk..........
..kkkk..........
..kkk...........
................""", {"k": "#1c1c20", "s": "#c0c0c8", "m": "#3a3a3a"}),
    "oboe": ("""
...............r
..............nn
.............bb.
............bb..
...........bs...
..........bb....
.........bs.....
........bb......
.......bs.......
......bb........
.....bs.........
....bb..........
...bbb..........
...bb...........
................
................""", {"b": "#3a2218", "s": "#c8c8d0", "n": "#d8c8a0", "r": "#a07040"}),
    "pan_flute": ("""
................
................
.bbbbbbbbbbbb...
.bbbbbbbbbbbb...
.ssssssssssss...
.bbbbbbbbbbbb...
.bbbbbbbbbbb....
.bbbbbbbbbb.....
.ssssssssss.....
.bbbbbbbbb......
.bbbbbbbb.......
.bbbbbbb........
.bbbbbb.........
.bbbbb..........
.bbbb...........
................""", {"b": "#d8b878", "s": "#8a5a28"}),
    "harmonica": ("""
................
................
................
................
................
.mmmmmmmmmmmmmm.
.mhhhhhhhhhhhhm.
.wkwkwkwkwkwkwk.
.wkwkwkwkwkwkwk.
.mhhhhhhhhhhhhm.
.mmmmmmmmmmmmmm.
................
................
................
................
................""", {"m": "#8a8a98", "h": "#d8d8e8", "w": "#b02020", "k": "#1a1a1a"}),
    "french_horn": ("""
................
.....gggggg.....
...gg......gg...
..g...gggg...g..
.g...g....g...g.
.g..g......g..g.
.g..g......g..g.
.g..g......g..gg
.g...g....g...gm
..g...gggg...g..
...gg......ggg..
.....gggggggggg.
...........ggggg
..........gggggg
...........gggg.
................""", {"g": "#e0b040", "m": "#8a6010"}),
    "trombone": ("""
................
................
.....yyyyyyyyy..
....yy.......y..
...yyy.......y..
.yyyyyyyyyyyyy..
yyyyy...........
yyyyy.....m.....
.yyyy.....m.....
...yyyyyyyyyyyy.
..............y.
.....yyyyyyyyyy.
................
................
................
................""", {"y": "#f0d050", "m": "#9a7a20"}),
    "tuba": ("""
.....ssssss.....
....ssssssss....
.....ssssss.....
......s..s......
......s..s......
.....ss..ss.....
....s.vvv..s....
...s..vvv...s.m.
...s..vvv...smm.
...s........s...
...ss......ss...
....ssssssss....
.....ssssss.....
......ssss......
................
................""", {"s": "#b8b8c4", "v": "#707080", "m": "#505058"}),
    "keyboard": ("""
................
................
................
................
kkkkkkkkkkkkkkkk
krgkkkkkkkkkkkbk
kkkkkkkkkkkkkkkk
kwbwbwwbwbwbwwbk
kwbwbwwbwbwbwwbk
kwbwbwwbwbwbwwbk
kwwwwwwwwwwwwwwk
kwwwwwwwwwwwwwwk
kkkkkkkkkkkkkkkk
.k............k.
................
................""", {"k": "#2a2a30", "w": "#f4f4f4", "b": "#111111", "r": "#e03030", "g": "#30c040"}),
    "organ": ("""
................
..g.g.g.g.g.g...
..g.g.g.g.g.g...
.gggggggggggggg.
.gggggggggggggg.
.gggggggggggggg.
.oooooooooooooo.
.oooooooooooooo.
.owbwbwwbwbwbwo.
.owwwwwwwwwwwwo.
.oooooooooooooo.
.o............o.
.oooooooooooooo.
.oooooooooooooo.
.oo..........oo.
................""", {"g": "#d4a640", "o": "#6a3a18", "w": "#f0ead8", "b": "#111111"}),
}


def hex2rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def gradient(stops, t):
    t = max(0.0, min(1.0, t))
    n = len(stops) - 1
    i = min(int(t * n), n - 1)
    f = t * n - i
    a, b = hex2rgb(stops[i]), hex2rgb(stops[i + 1])
    return tuple(int(round(a[k] + (b[k] - a[k]) * f)) for k in range(3))


def recolor(img, stops):
    img = img.convert("RGBA")
    px = img.load()
    lums = [0.299 * r + 0.587 * g + 0.114 * b for r, g, b, a in img.getdata() if a > 0]
    lo, hi = min(lums), max(lums)
    out = Image.new("RGBA", img.size)
    po = out.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = (0.299 * r + 0.587 * g + 0.114 * b - lo) / max(hi - lo, 1)
            po[x, y] = gradient(stops, lum) + (a,)
    return out


def icon(art, colors):
    rows = [r for r in art.strip("\n").split("\n")]
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), hex2rgb(colors[ch]) + (255,))
    # Kontur fuer bessere Lesbarkeit im Inventar
    out = img.copy()
    for y in range(16):
        for x in range(16):
            if img.getpixel((x, y))[3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 16 and 0 <= ny < 16 and img.getpixel((nx, ny))[3] > 0:
                        r, g, b, _ = img.getpixel((nx, ny))
                        out.putpixel((x, y), (r // 3, g // 3, b // 3, 255))
                        break
    return out


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def ingredient(v):
    return {"tag": v[1:]} if v.startswith("#") else {"item": v}


def main():
    jar = zipfile.ZipFile(IM_JAR)
    im = "assets/immersive_melodies/"
    lang_de, lang_en = {}, {}
    for name, (tpl, stops, scale, de, en) in INSTRUMENTS.items():
        # Hand-Modell
        model = json.loads(jar.read(im + f"models/item/{tpl}_hand.json"))
        model.pop("credit", None)
        model["textures"] = {k: f"{NS}:item/{name}" for k in model["textures"]}
        if scale != 1.0:
            for ctx, d in model.get("display", {}).items():
                if ctx in ("gui", "fixed", "ground"):
                    continue
                base = d.get("scale", [1, 1, 1])
                d["scale"] = [round(s * scale, 3) for s in base]
        write_json(ASSETS / f"models/item/{name}_hand.json", model)
        tex = Image.open(io.BytesIO(jar.read(im + f"textures/item/{tpl}.png")))
        out = ASSETS / f"textures/item/{name}.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        recolor(tex, stops).save(out)
        # Inventar-Modell und Icon
        write_json(ASSETS / f"models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/icon/{name}"}})
        art, colors = ICONS[name]
        ip = ASSETS / f"textures/item/icon/{name}.png"
        ip.parent.mkdir(parents=True, exist_ok=True)
        icon(art, colors).save(ip)
        # Rezept
        pattern, keys = RECIPES[name]
        write_json(DATA / f"{NS}/recipe/{name}.json", {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "pattern": pattern,
            "key": {k: ingredient(v) for k, v in keys.items()},
            "result": {"id": f"{NS}:{name}", "count": 1},
        })
        lang_de[f"item.{NS}.{name}"] = de
        lang_en[f"item.{NS}.{name}"] = en
    # Tag von Immersive Melodies erweitern (z. B. fuer Mobs/Allays)
    write_json(DATA / "immersive_melodies/tags/item/instruments.json",
               {"replace": False, "values": [f"{NS}:{n}" for n in INSTRUMENTS]})
    # Rezept-Freischaltung: alle Rezepte, sobald man ein Notenblock oder Instrument hat
    write_json(DATA / f"{NS}/advancement/recipes/instruments.json", {
        "parent": "minecraft:recipes/root",
        "criteria": {
            "has_note_block": {"trigger": "minecraft:inventory_changed",
                               "conditions": {"items": [{"items": "minecraft:note_block"}]}},
            "has_instrument": {"trigger": "minecraft:inventory_changed",
                               "conditions": {"items": [{"items": "#immersive_melodies:instruments"}]}},
        },
        "requirements": [["has_note_block", "has_instrument"]],
        "rewards": {"recipes": [f"{NS}:{n}" for n in INSTRUMENTS] + [f"{NS}:church_organ"]},
    })
    church_organ(lang_de, lang_en)
    write_json(ASSETS / "lang/de_de.json", lang_de)
    write_json(ASSETS / "lang/en_us.json", lang_en)
    print(f"{len(INSTRUMENTS)} Instrumente geschrieben")


# ---------------------------------------------------------------- Kirchenorgel (Block)

def tex_wood():
    img = Image.new("RGBA", (16, 16))
    base = [(74, 44, 24), (84, 51, 28), (66, 39, 21), (90, 56, 31)]
    for x in range(16):
        col = base[(x // 4 + (x % 4 == 0)) % 4]
        for y in range(16):
            r, g, b = col
            d = ((x * 7 + y * 13) % 5) - 2
            if x % 4 == 0:
                r, g, b = r - 18, g - 12, b - 8
            img.putpixel((x, y), (r + d * 2, g + d * 2, b + d, 255))
    for x in range(16):  # Goldleiste oben und unten
        img.putpixel((x, 0), (212, 166, 64, 255))
        img.putpixel((x, 15), (150, 110, 40, 255))
    return img


def tex_keys():
    # Oberseite der Tastenablage: Tasten laufen von vorn (v klein) nach hinten (v gross).
    # Weisse Tasten 2 px breit, schwarze Tasten 1 px auf den Fugen, nur im hinteren Teil.
    img = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            c = (244, 238, 222) if x % 2 == 0 else (196, 188, 170)
            img.putpixel((x, y), c + (255,))
    black_after = {0, 1, 3, 4, 5}  # nach weisser Taste C, D, F, G, A
    for k in range(8):
        if k % 7 in black_after:
            x = k * 2 + 1
            for y in list(range(3, 6)) + list(range(10, 16)):
                img.putpixel((x, y), (22, 20, 22, 255))
    return img


def tex_pipes():
    # 12 Pfeifen auf x 2..13 (Mitte am hoechsten), darunter eine Goldleiste
    img2 = tex_wood().copy()
    hs = [4, 5, 6, 7, 8, 8, 8, 8, 7, 6, 5, 4]
    for i, h in enumerate(hs):
        x = 2 + i
        for y in range(8 - h, 8):
            shade = 215 if i % 2 == 0 else 185
            img2.putpixel((x, y), (shade, shade, min(255, shade + 15), 255))
        img2.putpixel((x, 8 - h), (240, 240, 250, 255))
        img2.putpixel((x, 8 - h + max(1, (h * 2) // 3)), (35, 35, 42, 255))
    for x in range(1, 15):
        img2.putpixel((x, 8), (212, 166, 64, 255))
    return img2


def church_organ(lang_de, lang_en):
    tex = ASSETS / "textures/block"
    tex.mkdir(parents=True, exist_ok=True)
    tex_wood().save(tex / "church_organ_wood.png")
    tex_keys().save(tex / "church_organ_keys.png")
    tex_pipes().save(tex / "church_organ_pipes.png")
    w, k, pp = "#wood", "#keys", "#pipes"

    def faces(default, **over):
        f = {d: {"texture": default} for d in ("north", "south", "east", "west", "up", "down")}
        for d, t in over.items():
            f[d] = {"texture": t}
        return f

    model = {
        "parent": "minecraft:block/block",
        "textures": {"wood": f"{NS}:block/church_organ_wood", "keys": f"{NS}:block/church_organ_keys",
                     "pipes": f"{NS}:block/church_organ_pipes", "particle": f"{NS}:block/church_organ_wood"},
        "elements": [
            {"from": [1, 0, 5], "to": [15, 8, 16], "faces": faces(w)},
            {"from": [1, 6, 1], "to": [15, 8, 5], "faces": faces(w, up=k)},
            {"from": [1, 8, 11], "to": [15, 16, 16], "faces": faces(w)},
            {"from": [2, 8, 9], "to": [14, 16, 11], "faces": faces(w, north=pp)},
            {"from": [3, 8, 7], "to": [13, 11, 8], "faces": faces(w)},
        ],
    }
    write_json(ASSETS / "models/block/church_organ.json", model)
    write_json(ASSETS / "models/item/church_organ.json", {"parent": f"{NS}:block/church_organ"})
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    write_json(ASSETS / "blockstates/church_organ.json", {"variants": {
        f"facing={d}": ({"model": f"{NS}:block/church_organ", "y": r} if r else {"model": f"{NS}:block/church_organ"})
        for d, r in rot.items()}})
    write_json(DATA / f"{NS}/loot_table/blocks/church_organ.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:church_organ"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write_json(DATA / "minecraft/tags/block/mineable/axe.json", {"replace": False, "values": [f"{NS}:church_organ"]})
    write_json(DATA / f"{NS}/recipe/church_organ.json", {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "pattern": ["III", "NON", "PPP"],
        "key": {"I": {"item": "minecraft:iron_ingot"}, "N": {"item": "minecraft:note_block"},
                "O": {"item": f"{NS}:organ"}, "P": {"tag": "minecraft:planks"}},
        "result": {"id": f"{NS}:church_organ", "count": 1}})
    de = {
        "block.jmp_instrumente.church_organ": "Kirchenorgel",
        "block.jmp_instrumente.church_organ.tip1": "Mit einem spielenden Instrument anklicken: Die Orgel übernimmt die Melodie.",
        "block.jmp_instrumente.church_organ.tip2": "Leere Hand: Pause oder weiter. Schleichen: Stopp.",
        "message.jmp_instrumente.organ.takeover": "Die Orgel spielt jetzt deine Melodie.",
        "message.jmp_instrumente.organ.need_playing": "Spiele zuerst eine Melodie auf dem Instrument, dann klicke die Orgel an.",
        "message.jmp_instrumente.organ.empty": "Klicke die Orgel mit einem spielenden Instrument an.",
        "message.jmp_instrumente.organ.paused": "Orgel pausiert.",
        "message.jmp_instrumente.organ.resumed": "Orgel spielt weiter.",
        "message.jmp_instrumente.organ.stopped": "Orgel gestoppt.",
    }
    en = {
        "block.jmp_instrumente.church_organ": "Church Organ",
        "block.jmp_instrumente.church_organ.tip1": "Use with a playing instrument: the organ takes over the melody.",
        "block.jmp_instrumente.church_organ.tip2": "Empty hand: pause or resume. Sneak: stop.",
        "message.jmp_instrumente.organ.takeover": "The organ now plays your melody.",
        "message.jmp_instrumente.organ.need_playing": "Play a melody on the instrument first, then use it on the organ.",
        "message.jmp_instrumente.organ.empty": "Use the organ with a playing instrument.",
        "message.jmp_instrumente.organ.paused": "Organ paused.",
        "message.jmp_instrumente.organ.resumed": "Organ resumed.",
        "message.jmp_instrumente.organ.stopped": "Organ stopped.",
    }
    lang_de.update(de)
    lang_en.update(en)


if __name__ == "__main__":
    main()

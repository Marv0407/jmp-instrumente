"""Hoerproben: spielt mit jedem Instrument 'Alle meine Entchen' so ab, wie Immersive Melodies
Toene bildet (Sample der Oktave, Tonhoehe per Abspielgeschwindigkeit). Ausgabe: demo/<id>.ogg und demo/alle.ogg"""
import sys
from pathlib import Path
import numpy as np
sys.path.insert(0, str(Path(__file__).parent))
from make_samples import load, resample_ratio, write_ogg, SR, OUT

ROOT = Path(__file__).resolve().parent.parent
DEMO = ROOT / "demo"
TIEF = {"double_bass", "tuba", "cello", "trombone", "french_horn"}
# (MIDI-Ton relativ zu C, Dauer in Achteln)
MELODIE = [(0, 1), (2, 1), (4, 1), (5, 1), (7, 2), (7, 2), (9, 1), (9, 1), (9, 1), (9, 1), (7, 4),
           (9, 1), (9, 1), (9, 1), (9, 1), (7, 4)]


def note(inst, midi, dur):
    pitch = 2 ** ((midi - 24) / 12)
    octave = 1
    while octave < 8 and pitch > 4 / 3:
        pitch /= 2
        octave += 1
    x = load(OUT / inst / f"c{octave}.ogg")
    y = resample_ratio(x, pitch)
    n = int((dur + 0.15) * SR)
    y = y[:n].copy()
    f = min(int(0.15 * SR), len(y))
    y[-f:] *= np.linspace(1, 0, f)
    return y


def render(inst):
    base = 48 if inst in TIEF else 60
    achtel = 0.28
    total = int((sum(d for _, d in MELODIE) * achtel + 1.5) * SR)
    out = np.zeros(total)
    t = 0.0
    for rel, d in MELODIE:
        y = note(inst, base + rel, d * achtel)
        i = int(t * SR)
        out[i:i + len(y)] += y[: total - i]
        t += d * achtel
    return out


def main():
    DEMO.mkdir(exist_ok=True)
    alle = []
    for d in sorted(p.name for p in OUT.iterdir()):
        y = render(d)
        write_ogg(y * 0.9, DEMO / f"{d}.ogg")
        alle += [y * 0.9, np.zeros(int(0.6 * SR))]
        print(d)
    write_ogg(np.concatenate(alle), DEMO / "alle.ogg")


if __name__ == "__main__":
    main()

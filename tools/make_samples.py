"""Erzeugt die Instrument-Samples (c1.ogg bis c8.ogg je Instrument) fuer JMP Instrumente.

Quellen:
- VSCO-2 Community Edition (CC0), https://github.com/sgossner/VSCO-2-CE
- eigene Synthese (dieses Skript, CC0)

Aufruf:  py tools/make_samples.py <Pfad zu VSCO-2-CE> [instrument ...]
Braucht numpy, scipy und ffmpeg (mit libvorbis) im PATH.

Immersive Melodies erwartet je Oktave n eine Datei cn.ogg mit dem Ton C_n
(c4 = mittleres C = MIDI 60) und verschiebt die Tonhoehe innerhalb der Oktave.
"""
import json
import re
import subprocess
import sys
from pathlib import Path

import numpy as np
from scipy import signal

SR = 44100
ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/jmp_instrumente/sounds/instruments"
SOUNDS_JSON = ROOT / "src/main/resources/assets/jmp_instrumente/sounds.json"
NOTE_RE = re.compile(r"(?<![A-Za-z])([A-G])(#?)(-?\d)(?=_|\.|$)")
SEMI = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def midi_hz(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def load(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def detect_f0(x, fmin=25.0, fmax=4500.0):
    """YIN-Schaetzung auf einem stabilen Abschnitt nach dem Anschlag."""
    n = int(0.35 * SR)
    start = min(int(0.15 * SR), max(0, len(x) - n))
    seg = x[start:start + n]
    seg = seg - seg.mean()
    w = len(seg) // 2
    maxlag = min(int(SR / fmin), w)
    minlag = int(SR / fmax)
    d = np.array([np.sum((seg[:w] - seg[t:t + w]) ** 2) for t in range(maxlag)])
    cmnd = np.ones_like(d)
    cmnd[1:] = d[1:] * np.arange(1, maxlag) / np.maximum(np.cumsum(d[1:]), 1e-12)
    t = None
    for i in range(minlag, maxlag - 1):
        if cmnd[i] < 0.12:
            while i + 1 < maxlag - 1 and cmnd[i + 1] < cmnd[i]:
                i += 1
            t = i
            break
    if t is None:
        t = minlag + int(np.argmin(cmnd[minlag:maxlag - 1]))
    a, b, c = cmnd[t - 1], cmnd[t], cmnd[t + 1]
    den = a - 2 * b + c
    tt = t + (0.5 * (a - c) / den if den else 0.0)
    return SR / tt


def note_from_name(name):
    m = NOTE_RE.search(name)
    if not m:
        return None
    return SEMI[m.group(1)] + (1 if m.group(2) else 0) + 12 * (int(m.group(3)) + 1)


def trim_onset(x, thresh=0.02):
    peak = np.max(np.abs(x)) or 1.0
    idx = np.argmax(np.abs(x) > thresh * peak)
    return x[max(0, idx - int(0.004 * SR)):]


def finish(x, maxlen, fade=0.25, rms_target=0.11):
    x = trim_onset(x)
    n = int(maxlen * SR)
    if len(x) > n:
        x = x[:n].copy()
    f = min(int(fade * SR), len(x) // 3)
    if f > 0:
        x[-f:] *= np.linspace(1.0, 0.0, f) ** 2
    x[: int(0.002 * SR)] *= np.linspace(0, 1, int(0.002 * SR))
    body = x[: min(len(x), int(1.0 * SR))]
    rms = np.sqrt(np.mean(body ** 2)) or 1.0
    x = x * (rms_target / rms)
    peak = np.max(np.abs(x))
    if peak > 0.85:
        x *= 0.85 / peak
    return x


def resample_ratio(x, ratio):
    """Spielt x um den Faktor ratio schneller ab (Tonhoehe * ratio), wie sox speed."""
    if abs(ratio - 1.0) < 1e-4:
        return x
    n_out = int(round(len(x) / ratio))
    # Polyphase-Resampling mit rationaler Naeherung
    from fractions import Fraction
    fr = Fraction(1 / ratio).limit_denominator(2000)
    y = signal.resample_poly(x, fr.numerator, fr.denominator)
    return y[:n_out]


def write_ogg(x, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    pcm = np.clip(x, -1, 1).astype(np.float32).tobytes()
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "3", str(path)], input=pcm, check=True)


# ---------------------------------------------------------------- VSCO-Instrumente

VSCO = {
    # id: (Ordner, Dateifilter, Vorzug je Dynamik, max. Laenge in s)
    "violin": (["Strings/Solo Violin/Arco Vib"], r"_f\.wav$", [], 3.0),
    "cello": (["Strings/Cello Section/susvib"], r"_v3_", [], 3.2),
    "double_bass": (["Strings/Solo Contrabass/SusVib"], r"_v3_rr1", [], 3.2),
    "harp": (["Strings/Harp"], r"", [], 3.5),
    "clarinet": (["Woodwinds/Clarinet/susLong"], r"_v2_rr1", [], 3.0),
    "oboe": (["Woodwinds/Oboe/Vib"], r"_v3_", [], 3.0),
    "french_horn": (["Brass/F Horn/sus"], r"_v2_", [], 3.0),
    "trombone": (["Brass/Tenor Trombone/sus"], r"_v2_", [], 3.0),
    "tuba": (["Brass/Tuba/sus"], r"_v2_rr1", [], 3.2),
    "organ": (["Keys/Organ/Loud"], r"Man3Open|Pedal", [], 3.5),
}
ORGAN_NUM = re.compile(r"_(\d\d)\.wav$")


def vsco_candidates(vsco, inst):
    folders, pattern, _, _ = VSCO[inst]
    files = []
    for f in folders:
        files += sorted((vsco / f).glob("*.wav"))
    rx = re.compile(pattern)
    files = [f for f in files if rx.search(f.name)]
    cands = []
    for f in files:
        x = load(f)
        hz = detect_f0(x)
        det = 69 + 12 * np.log2(hz / 440)
        nom = note_from_name(f.stem)
        cands.append({"file": f, "x": x, "det": det, "nom": nom})
    # Oktavlage der Dateinamen gegen die Messung abgleichen (VSCO benennt nicht einheitlich)
    offs = [round((c["det"] - c["nom"]) / 12) * 12 for c in cands if c["nom"] is not None]
    off = int(np.median(offs)) if offs else 0
    for c in cands:
        if c["nom"] is not None:
            true = c["nom"] + off
            c["pitch"] = true  # VSCO ist auf A440 gestimmt, Messung nur fuer die Oktavlage
        else:
            c["pitch"] = c["det"]
    return cands, off


def build_vsco(vsco, inst):
    cands, off = vsco_candidates(vsco, inst)
    maxlen = VSCO[inst][3]
    report = []
    for octave in range(1, 9):
        target = 12 * (octave + 1)
        best = min(cands, key=lambda c: (abs(c["pitch"] - target), -c["pitch"]))
        ratio = 2 ** ((target - best["pitch"]) / 12)
        y = resample_ratio(best["x"], ratio)
        y = finish(y, maxlen)
        write_ogg(y, OUT / inst / f"c{octave}.ogg")
        report.append(f"c{octave}<-{best['file'].name}({best['pitch']:.1f})")
    print(f"{inst}: {len(cands)} Dateien, Namensversatz {off:+d}  " + " ".join(report))


# ---------------------------------------------------------------- Synthese

def env_adsr(n, a, d, s, r_start=None):
    t = np.arange(n) / SR
    e = np.where(t < a, t / max(a, 1e-6), s + (1 - s) * np.exp(-(t - a) / max(d, 1e-6)))
    return e


def karplus(freq, dur, brightness=0.5, decay=0.996, pick=0.2, seed=1):
    """Karplus-Strong-Saite. Ganzzahlige Periode, danach exakt auf freq umgerechnet."""
    rng = np.random.default_rng(seed)
    p = max(8, int(round(SR / freq - 0.5)))
    f_act = SR / (p + 0.5)  # Mittelwertfilter verzoegert um eine halbe Probe
    ratio = freq / f_act
    n = int(dur * SR * ratio) + 1
    exc = rng.uniform(-1, 1, p)
    k = max(1, int(pick * p))
    exc = exc - np.roll(exc, k)
    b = 1 - brightness
    for i in range(1, p):
        exc[i] = (1 - b) * exc[i] + b * exc[i - 1]
    g = decay ** (110.0 / freq) if freq > 110 else decay
    buf = np.zeros(n + p + 1)
    buf[:p] = exc
    for i in range(p, n + p):
        buf[i] = g * 0.5 * (buf[i - p] + buf[i - p - 1])
    return resample_ratio(buf[p:p + n], ratio)


def lowpass(x, fc, order=2):
    fc = min(fc, SR * 0.45)
    bb, aa = signal.butter(order, fc / (SR / 2))
    return signal.lfilter(bb, aa, x)


def highpass(x, fc, order=2):
    bb, aa = signal.butter(order, fc / (SR / 2), btype="high")
    return signal.lfilter(bb, aa, x)


def bandpass(x, f1, f2, order=2):
    f2 = min(f2, SR * 0.45)
    f1 = min(f1, f2 * 0.7)
    bb, aa = signal.butter(order, [f1 / (SR / 2), f2 / (SR / 2)], btype="band")
    return signal.lfilter(bb, aa, x)


def peak_eq(x, f0, q, gain_db):
    A = 10 ** (gain_db / 40)
    w = 2 * np.pi * f0 / SR
    al = np.sin(w) / (2 * q)
    b = [1 + al * A, -2 * np.cos(w), 1 - al * A]
    a = [1 + al / A, -2 * np.cos(w), 1 - al / A]
    return signal.lfilter(b, a, x)


def synth_electric_guitar(freq):
    dur = 3.0
    s = karplus(freq, dur, brightness=0.8, decay=0.9985, pick=0.12, seed=3)
    s2 = karplus(freq * 1.003, dur, brightness=0.8, decay=0.9985, pick=0.15, seed=4)
    m = min(len(s), len(s2))
    x = s[:m] + 0.6 * s2[:m]
    x = highpass(x, 80)
    x = x / (np.max(np.abs(x)) or 1)
    # Verzerrung (Overdrive) und Box-Simulation
    x = np.tanh(6.0 * x) + 0.3 * np.tanh(14.0 * x)
    x = peak_eq(x, 800, 0.8, 4)
    x = lowpass(x, 4200, order=4)
    x = highpass(x, 90)
    t = np.arange(len(x)) / SR
    x *= np.exp(-t / 2.5)
    return x


def synth_banjo(freq):
    dur = 2.2
    s = karplus(freq, dur, brightness=0.95, decay=0.993, pick=0.08, seed=7)
    x = highpass(s, 180)
    # Fell-Resonanz: kurze, helle Formanten
    x = x + 0.5 * peak_eq(x, 1800, 2.0, 9) + 0.3 * peak_eq(x, 3200, 3.0, 8)
    t = np.arange(len(x)) / SR
    x *= np.exp(-t / 0.7)
    return x


def synth_keyboard(freq):
    """FM-E-Piano (Tine-Klang)."""
    dur = 3.0
    n = int(dur * SR)
    t = np.arange(n) / SR
    idx = 1.8 * np.exp(-t / 0.35) + 0.25
    mod = np.sin(2 * np.pi * freq * t)
    body = np.sin(2 * np.pi * freq * t + idx * mod)
    tine = 0.35 * np.exp(-t / 0.05) * np.sin(2 * np.pi * freq * 14.0 * t + 0.5 * np.sin(2 * np.pi * freq * t))
    x = body * np.exp(-t / (1.6 if freq < 600 else 0.9)) + tine
    trem = 1 + 0.06 * np.sin(2 * np.pi * 4.5 * t)
    x *= trem
    x *= np.minimum(1, t / 0.003)
    return x


def synth_pan_flute(freq):
    dur = 3.0
    n = int(dur * SR)
    t = np.arange(n) / SR
    rng = np.random.default_rng(11)
    vib = 1 + 0.003 * np.sin(2 * np.pi * 5.0 * t) * np.minimum(1, t / 0.6)
    ph = 2 * np.pi * np.cumsum(freq * vib) / SR
    tone = np.sin(ph) + 0.12 * np.sin(2 * ph) + 0.05 * np.sin(3 * ph)
    noise = rng.normal(0, 1, n)
    breath = bandpass(noise, max(freq * 0.7, 60), min(freq * 1.4, SR * 0.45)) * 0.9
    hiss = highpass(noise, 3000) * 0.04
    chiff = bandpass(noise, 1500, 6000) * np.exp(-t / 0.03) * 0.6
    envl = np.minimum(1, t / 0.06) * (0.92 + 0.08 * np.exp(-t / 0.2))
    x = (tone + breath * 0.25 + hiss) * envl + chiff
    return x


def synth_harmonica(freq):
    dur = 3.0
    n = int(dur * SR)
    t = np.arange(n) / SR
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t) * np.minimum(1, t / 0.4)
    x = np.zeros(n)
    for detune, amp in ((1.0, 1.0), (1.0035, 0.7)):
        ph = 2 * np.pi * np.cumsum(freq * detune * vib) / SR
        # Zungenstimme: obertonreich, gerade und ungerade Teiltoene
        for k in range(1, 25):
            if freq * k > SR * 0.45:
                break
            x += amp * np.sin(k * ph) / (k ** 1.1)
    x = peak_eq(x, 1300, 1.2, 8)
    x = peak_eq(x, 2600, 2.0, 5)
    x = lowpass(x, 5500, order=2)
    envl = np.minimum(1, t / 0.035)
    rng = np.random.default_rng(5)
    x = x / (np.max(np.abs(x)) or 1) * envl + 0.015 * bandpass(rng.normal(0, 1, n), 800, 4000) * envl
    return x


SYNTH = {
    "electric_guitar": (synth_electric_guitar, 3.0),
    "banjo": (synth_banjo, 2.2),
    "keyboard": (synth_keyboard, 3.0),
    "pan_flute": (synth_pan_flute, 3.0),
    "harmonica": (synth_harmonica, 3.0),
}


def build_synth(inst):
    fn, maxlen = SYNTH[inst]
    for octave in range(1, 9):
        freq = midi_hz(12 * (octave + 1))
        x = fn(freq)
        x = finish(x, maxlen)
        write_ogg(x, OUT / inst / f"c{octave}.ogg")
    print(f"{inst}: synthetisiert")


def write_sounds_json(insts):
    data = {}
    for inst in insts:
        for o in range(1, 9):
            data[f"{inst}.c{o}"] = {"sounds": [{"name": f"jmp_instrumente:instruments/{inst}/c{o}",
                                                "attenuation_distance": 32}]}
    # Orgel (Multiblock): gleiche Samples wie die Orgel, Reichweite je nach Groesse (OrganTier.audibleDistance)
    for dist in (32, 48, 64, 96, 128):
        for o in range(1, 9):
            data[f"organ_r{dist}.c{o}"] = {"sounds": [{"name": f"jmp_instrumente:instruments/organ/c{o}",
                                                       "attenuation_distance": dist}]}
    SOUNDS_JSON.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    vsco = Path(sys.argv[1])
    only = set(sys.argv[2:])
    all_insts = list(VSCO) + list(SYNTH)
    for inst in all_insts:
        if only and inst not in only:
            continue
        if inst in VSCO:
            build_vsco(vsco, inst)
        else:
            build_synth(inst)
    write_sounds_json(all_insts)


if __name__ == "__main__":
    main()

# JMP Instrumente

Addon für [Immersive Melodies](https://github.com/Luke100000/ImmersiveMelodies) (NeoForge 1.21.1), gebaut für den
privaten Server "Jährliche Minecraft Phase". Fügt 15 Instrumente hinzu, die sich wie die Originale verhalten
(Melodien wählen, MIDI hochladen, frei spielen, im Takt mit anderen):

E-Gitarre, Banjo, Harfe, Geige, Cello, Kontrabass, Klarinette, Oboe, Panflöte, Mundharmonika, Waldhorn, Posaune,
Tuba, Keyboard, Orgel.

Dazu eine **Orgel als Multiblock** (ab 1.1.0):

- Aus **Orgelpfeifen** eine Wand bauen, den **Orgel-Spieltisch** vor die unterste Reihe stellen. Der Spieltisch
  erkennt die Größe, die Pfeifenblöcke formen sich zu einer gemeinsamen Fassade (Untergehäuse, Pfeifentürme,
  Flachfelder, Gesims, Kronen; ab 7x9 zwei Geschosse).
- Größen (Breite x Höhe): 2x2, 2x3, 4x3, 4x4, 5x5, 7x9 (Kirchenorgel), 9x12 (Kathedralenorgel).
- Größere Orgeln spielen mehr Register (Oktave darüber und darunter, Kathedrale mit Pedalbass) und sind weiter
  hörbar (32 bis 128 Blöcke).
- Spieltisch mit einem spielenden Instrument anklicken: Die Orgel übernimmt Melodie, Spuren und Takt und spielt in
  Schleife. Leere Hand: Pause oder weiter. Schleichen und leere Hand: Stopp und Wand neu erkennen (z. B. nach dem
  Vergrößern). Ein abgebauter Block löst die Fassade wieder auf. Bei gerader Breite rückt der Spieltisch
  vor einer der beiden mittleren Spalten automatisch einen halben Block zur Mitte.
- Server: keine tickenden Blöcke, die Pfeifen haben kein Block-Entity. Abgespielt wird nur auf den Clients; dafür
  nutzt die Orgel interne Klassen von Immersive Melodies (`ClientMelodyManager`, `Melody`, `Note`), ein größeres
  Update von Immersive Melodies kann sie deshalb brechen.

Die Modelle erzeugt `tools/make_organ.py` (jede Größe als ein 3D-Entwurf, zerschnitten in Blockstücke).

## Bauen

Vorher die Jar `immersive_melodies-neoforge-0.8.4+1.21.1.jar` (Modrinth) nach `libs/` legen.

```
./gradlew build
```

Die Jar liegt danach in `build/libs/`. Klänge und Grafiken werden mit Python erzeugt (numpy, scipy, Pillow, ffmpeg):

```
py tools/make_samples.py <Pfad zu VSCO-2-CE>
py tools/make_assets.py
py tools/make_organ.py
py tools/make_demo.py      # Hörproben nach demo/
```

Lokale Tests (nicht in der Jar): `bash devtest/run.sh test` (GameTests) und `bash devtest/run.sh shots`
(Screenshots aller Orgelgrößen nach `run/screenshots`).

Quellen und Lizenzen: siehe [CREDITS.md](CREDITS.md). Code GPL-3.0.

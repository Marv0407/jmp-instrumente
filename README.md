# JMP Instrumente

Addon für [Immersive Melodies](https://github.com/Luke100000/ImmersiveMelodies) (NeoForge 1.21.1), gebaut für den
privaten Server "Jährliche Minecraft Phase". Fügt 15 Instrumente hinzu, die sich wie die Originale verhalten
(Melodien wählen, MIDI hochladen, frei spielen, im Takt mit anderen):

E-Gitarre, Banjo, Harfe, Geige, Cello, Kontrabass, Klarinette, Oboe, Panflöte, Mundharmonika, Waldhorn, Posaune,
Tuba, Keyboard, Orgel.

Dazu der Block **Kirchenorgel** (ab 1.1.0): Mit einem Instrument anklicken, das gerade spielt, dann übernimmt die
Orgel Melodie, Spuren und Takt und spielt in Schleife weiter (hörbar bis etwa 64 Blöcke). Leere Hand: Pause oder
weiter, Schleichen und leere Hand: Stopp. Die Orgel tickt nur auf den Clients; dafür nutzt sie interne Klassen von
Immersive Melodies (`ClientMelodyManager`, `Melody`, `Note`), ein größeres Update von Immersive Melodies kann sie
deshalb brechen.

- Voraussetzung: Immersive Melodies 0.8.x (getestet mit 0.8.4+1.21.1), auf Client und Server.
- Registrierung nur über die offizielle Addon-API (`immersive_melodies.Items.register`), keine Mixins, keine
  tickenden Blöcke. Die Musik spielt wie bei Immersive Melodies nur auf den Clients.
- Rezepte nur aus Vanilla-Zutaten, Freischaltung mit Notenblock oder einem Instrument.

## Bauen

Vorher die Jar `immersive_melodies-neoforge-0.8.4+1.21.1.jar` (Modrinth) nach `libs/` legen.

```
./gradlew build
```

Die Jar liegt danach in `build/libs/`. Klänge und Grafiken werden mit Python erzeugt (numpy, scipy, Pillow, ffmpeg):

```
py tools/make_samples.py <Pfad zu VSCO-2-CE>
py tools/make_assets.py
py tools/make_demo.py      # Hörproben nach demo/
```

Quellen und Lizenzen: siehe [CREDITS.md](CREDITS.md). Code GPL-3.0.

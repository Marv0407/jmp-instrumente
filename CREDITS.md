# Quellen und Lizenzen

Code: GPL-3.0-only (siehe LICENSE). Die Mod nutzt die Addon-API von
[Immersive Melodies](https://github.com/Luke100000/ImmersiveMelodies) (Luke100000, GPL-3.0).

## Klänge (`assets/jmp_instrumente/sounds/instruments/`)

- Geige, Cello, Kontrabass, Harfe, Klarinette, Oboe, Waldhorn, Posaune, Tuba, Orgel:
  [VSCO-2 Community Edition](https://github.com/sgossner/VSCO-2-CE) von Versilian Studios, CC0 1.0.
  Orgel gesampelt von Simon Dalzell (Ivy Audio). Zugeschnitten, normalisiert und je Oktave auf C umgerechnet
  mit `tools/make_samples.py`.
- E-Gitarre, Banjo, Keyboard, Panflöte, Mundharmonika: eigene Synthese mit `tools/make_samples.py`, CC0 1.0.

## Grafiken

- Hand-Modelle (`models/item/*_hand.json`) und deren Texturen: abgeleitet aus den Modellen von Immersive Melodies
  (GPL-3.0), umgefärbt und skaliert mit `tools/make_assets.py`.
- Orgel (Pfeifenwand, Spieltisch): Modelle und Texturen eigene Arbeit in `tools/make_organ.py` und `tools/make_assets.py`, CC0 1.0.
- Inventar-Icons: eigene Pixel-Grafiken in `tools/make_assets.py`, CC0 1.0.

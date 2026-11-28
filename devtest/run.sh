#!/bin/bash
# Lokale Tests (nicht Teil der Mod): kopiert Testcode in src, fuehrt GameTests oder Screenshots aus, raeumt auf.
#   bash devtest/run.sh test     -> GameTests (Ergebnis in gametest.log, Zeilen JMPTEST)
#   bash devtest/run.sh shots    -> Screenshots aller Orgelgroessen nach run/screenshots
set -e
cd "$(dirname "$0")/.."
SRC=src/main/java/net/jmp/instrumente/devtest
STR=src/main/resources/data/jmp_instrumente/structure
cleanup() { rm -rf "$SRC" "$STR"; }
trap cleanup EXIT
mkdir -p "$SRC" "$STR"
cp devtest/java/*.java "$SRC"/
cp devtest/structure/*.nbt "$STR"/
if [ "$1" = "shots" ]; then
  rm -rf run/saves/orgeltest run/screenshots/orgel_*.png
  mkdir -p run/saves
  cp -r run/world run/saves/orgeltest && rm -f run/saves/orgeltest/session.lock
  printf 'lang:de_de\nmusicVolume:0\npauseOnLostFocus:false\nrenderDistance:8\n' > run/options.txt
  ./gradlew runClient --console=plain -Djmp.shots=true -PjmpShots=true > shots.log 2>&1 || true
else
  ./gradlew runGameTestServer --console=plain > gametest.log 2>&1 || true
  grep -E "JMPTEST|required tests" gametest.log
fi

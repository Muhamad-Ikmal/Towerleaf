#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/practice
javac -encoding UTF-8 -d build/practice app/src/main/java/com/towerleaf/garden/Garden.java practice/TowerLab.java practice/CheckWeek.java
if [ "${1:-}" = check ]; then
  java -cp build/practice com.towerleaf.garden.CheckWeek
else
  java -cp build/practice com.towerleaf.garden.TowerLab
fi

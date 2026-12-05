#!/usr/bin/env bash
# Holt die BRouter-Bibliothek (MIT-Lizenz) und die passende lookups.dat.
# Wird von GitHub Actions vor dem Build ausgeführt.
set -euo pipefail

VERSION="${BROUTER_VERSION:-1.7.10}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

echo "Lade BRouter $VERSION ..."
curl -fsSL -o "$TMP/brouter.zip" \
  "https://github.com/abrensch/brouter/releases/download/v${VERSION}/brouter-${VERSION}.zip"

echo "Inhalt des Archivs:"
unzip -Z1 "$TMP/brouter.zip" | grep -E '\.(jar|dat)$' || true

JAR="$(unzip -Z1 "$TMP/brouter.zip" | grep -E 'all\.jar$' | head -n 1 || true)"
if [ -z "$JAR" ]; then
  echo "Fehler: Keine *all.jar im BRouter-Archiv gefunden." >&2
  exit 1
fi

mkdir -p "$ROOT/app/libs" "$ROOT/app/src/main/assets"
rm -f "$ROOT"/app/libs/brouter*.jar
unzip -o -j "$TMP/brouter.zip" "$JAR" -d "$ROOT/app/libs"

# lookups.dat muss zu den Kartendaten auf brouter.de passen
curl -fsSL -o "$ROOT/app/src/main/assets/lookups.dat" "https://brouter.de/brouter/profiles2/lookups.dat"

echo "Fertig: $(ls "$ROOT/app/libs")  +  lookups.dat"

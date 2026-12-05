#!/usr/bin/env bash
# thought up by human, coded by ai
#
# Creates the fixed signing key for release APKs (PKCS12, works without Java).
# The key is stored OUTSIDE the repository. Afterwards the two values have to be
# added as GitHub secrets by hand (see output). Run only once: a new key means
# everybody has to uninstall the app again.
set -euo pipefail

ZIEL="$HOME/RollerNavi-Signatur"
if [ -e "$ZIEL/rollernavi.p12" ]; then
  echo "Es gibt bereits einen Schlüssel in $ZIEL – Abbruch, damit er nicht überschrieben wird."
  exit 1
fi
mkdir -p "$ZIEL"
chmod 700 "$ZIEL"
cd "$ZIEL"

# Random password, written only to a local file (never printed)
openssl rand -base64 24 | tr -d '/+=\n' > passwort.txt
PW="$(cat passwort.txt)"

openssl req -x509 -newkey rsa:4096 -sha256 -days 10000 -nodes \
  -keyout schluessel.pem -out zertifikat.pem -subj "/CN=Roller-Navi" 2>/dev/null
openssl pkcs12 -export -inkey schluessel.pem -in zertifikat.pem -name rollernavi \
  -out rollernavi.p12 -passout "pass:$PW"
rm schluessel.pem
base64 -i rollernavi.p12 | tr -d '\n' > rollernavi.p12.base64.txt
chmod 600 ./*

cat <<TEXT

Fertig. Der Schlüssel liegt in: $ZIEL
Bitte diesen Ordner sichern (z. B. im Tresor) – ohne ihn sind keine Updates mehr möglich.

Jetzt auf GitHub zwei Secrets anlegen:
  Repo → Settings → Secrets and variables → Actions → New repository secret

  1. Name: KEYSTORE_BASE64    Wert: Inhalt von $ZIEL/rollernavi.p12.base64.txt
  2. Name: KEYSTORE_PASSWORD  Wert: Inhalt von $ZIEL/passwort.txt

Inhalt in die Zwischenablage kopieren (ohne ihn anzuzeigen):
  pbcopy < "$ZIEL/rollernavi.p12.base64.txt"
  pbcopy < "$ZIEL/passwort.txt"
TEXT

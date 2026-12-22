#!/bin/bash
# GIRAFFE PUB SIMULATOR – LG webOS csomagoló (.ipk)
# Használat: ./package.sh
# Ha van webOS TV CLI (ares-package), azt használja. Ha nincs, kézzel állítja
# össze az .ipk-t (ar archívum: debian-binary + control.tar.gz + data.tar.gz,
# a data-ban usr/palm/applications/hu.giraffeland.pubsimulator/ alatt az app).
set -e
cd "$(dirname "$0")"
APP_ID="hu.giraffeland.pubsimulator"
VERSION="1.0.0"
OUT="${APP_ID}_${VERSION}_all.ipk"

echo "ES5 + CSS ellenőrzés…"
node --check js/app.js
node --check js/webostv.js
node tests/es5-check.js

if command -v ares-package >/dev/null 2>&1; then
  echo "ares-package használata…"
  ares-package . -o .
  ls -la ./*.ipk
  exit 0
fi

echo "ares-package nincs, kézi .ipk összeállítás…"
STAGE="$(mktemp -d)"
mkdir -p "$STAGE/data/usr/palm/applications/$APP_ID" "$STAGE/control"
cp -r appinfo.json index.html icon.png largeIcon.png css js \
  "$STAGE/data/usr/palm/applications/$APP_ID/"
SIZE_KB="$(du -sk "$STAGE/data" | cut -f1)"
cat > "$STAGE/control/control" <<EOF
Package: $APP_ID
Version: $VERSION
Section: misc
Priority: optional
Architecture: all
Installed-Size: $SIZE_KB
Maintainer: Giraffeland
Description: GIRAFFE PUB SIMULATOR – a kocsma, amely sosem zár be.
webOS-Package-Format-Version: 2
webOS-Packager-Version: manual
EOF
echo "2.0" > "$STAGE/debian-binary"
tar -czf "$STAGE/control.tar.gz" -C "$STAGE/control" ./control
tar -czf "$STAGE/data.tar.gz" -C "$STAGE/data" ./usr
rm -f "$OUT"
ar rcs "$OUT" "$STAGE/debian-binary" "$STAGE/control.tar.gz" "$STAGE/data.tar.gz"
rm -rf "$STAGE"
ls -la "$OUT"
echo "Kész: $OUT"
echo "Megjegyzés: kézzel összeállított .ipk, valódi TV-n nem tesztelt."
echo "Ha a TV elutasítja, telepítsd a webOS TV CLI-t és futtasd újra –"
echo "akkor az ares-package készíti a hivatalos csomagot."

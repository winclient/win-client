#!/usr/bin/env bash
# Buduje WIN Client dla Minecrafta 1.21.4 i 1.21.11. Wymaga Javy 21 i internetu (pierwszy raz pobiera Minecrafta).
set -e
cd "$(dirname "$0")"
mkdir -p dist
for V in v1_21_4 v1_21_11; do
  echo "=== Budowanie $V ==="
  (cd "$V" && chmod +x gradlew && ./gradlew build --no-daemon)
  cp "$V"/build/libs/win-client-*.jar dist/ 2>/dev/null || true
done
rm -f dist/*-sources.jar
echo
echo "Gotowe! Pliki jar sa w folderze dist/:"
ls -1 dist

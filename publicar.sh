#!/usr/bin/env bash
# Publica una versión nueva de la app:
#   sube la versión, pasa los tests, genera el APK firmado, hace commit y push
#   y crea la release en GitHub. La app instalada la detecta sola.
#
# Uso: ./publicar.sh "Qué cambia en esta versión"
set -euo pipefail
cd "$(dirname "$0")"

NOTAS="${1:-}"
[ -n "$NOTAS" ] || { echo 'Uso: ./publicar.sh "Qué cambia en esta versión"'; exit 1; }
[ -f keystore.properties ] || { echo "Falta keystore.properties (la clave de firma)."; exit 1; }
command -v gh >/dev/null || { echo "Falta la herramienta gh de GitHub."; exit 1; }
if [ -n "$(git status --porcelain)" ]; then
  echo "Hay cambios sin commit. Haz commit antes de publicar:"
  git status --short
  exit 1
fi
export JAVA_HOME="${JAVA_HOME:-$HOME/.local/toolchains/jdk17/Contents/Home}"

GRADLE=app/build.gradle.kts
CODE=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' "$GRADLE")
NAME=$(sed -nE 's/^ *versionName = "([0-9]+\.[0-9]+)".*/\1/p' "$GRADLE")
NEW_CODE=$((CODE + 1))
NEW_NAME="${NAME%.*}.$(( ${NAME#*.} + 1 ))"
sed -i '' -E "s/versionCode = $CODE\$/versionCode = $NEW_CODE/; s/versionName = \"$NAME\"/versionName = \"$NEW_NAME\"/" "$GRADLE"
echo "Versión $NAME ($CODE) → $NEW_NAME ($NEW_CODE)"

if ! ./gradlew -q testReleaseUnitTest assembleRelease; then
  git checkout -- "$GRADLE"
  echo "Han fallado los tests o la compilación. No se ha publicado nada."
  exit 1
fi

APK="app/build/outputs/apk/release/ruta-del-anillo-$NEW_CODE.apk"
cp app/build/outputs/apk/release/app-release.apk "$APK"

git add "$GRADLE"
git commit -q -m "chore(release): publica la versión $NEW_NAME"
git push -q
gh release create "v$NEW_NAME" "$APK" --repo hersadev/MediaPlay --title "Versión $NEW_NAME" --notes "$NOTAS"
echo "Publicada la versión $NEW_NAME. La app la ofrecerá al abrirse (o en Actualizaciones → Buscar actualizaciones)."

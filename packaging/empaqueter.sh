#!/usr/bin/env bash
# Construit l'installeur de Flux pour le système courant.
#
#   ./packaging/empaqueter.sh dmg        (macOS)
#   ./packaging/empaqueter.sh msi        (Windows, nécessite WiX Toolset 3)
#   ./packaging/empaqueter.sh deb        (Debian / Ubuntu)
#   ./packaging/empaqueter.sh app-image  (application prête à lancer, sans installeur)
#
# Prérequis : un JDK 21 qui contient les modules JavaFX (dossier jmods), par exemple
# « Liberica JDK Full » ou « Zulu JDK FX ». JAVA_HOME doit pointer dessus.
#
# Les étapes :
#   1. Gradle rassemble le jar de Flux et ses bibliothèques (build/paquet/lib)
#   2. jdeps liste les modules Java dont le programme a besoin
#   3. jlink fabrique un Java réduit à ces modules, JavaFX compris (build/paquet/runtime)
#   4. jpackage emballe le tout dans un installeur natif (build/installeurs)
set -euo pipefail

TYPE="${1:-}"
case "$TYPE" in
  dmg|msi|deb|app-image) ;;
  *) echo "Usage : $0 dmg|msi|deb|app-image" >&2; exit 1 ;;
esac

cd "$(dirname "$0")/.."
RACINE="$(pwd)"

if [[ -z "${JAVA_HOME:-}" ]]; then
  echo "JAVA_HOME n'est pas défini." >&2; exit 1
fi
# Sous Windows (Git Bash), on convertit C:\... en /c/...
JH="$(cygpath -u "$JAVA_HOME" 2>/dev/null || echo "$JAVA_HOME")"
if [[ ! -f "$JH/jmods/javafx.controls.jmod" ]]; then
  echo "Ce JDK ne contient pas JavaFX ($JH/jmods/javafx.controls.jmod introuvable)." >&2
  echo "Installe un JDK « avec JavaFX » (Liberica Full, Zulu FX) et fais pointer JAVA_HOME dessus." >&2
  exit 1
fi

VERSION="$(sed -n 's/^version = "\(.*\)"$/\1/p' build.gradle.kts)"
NOM="Flux"
LIB="build/paquet/lib"
RUNTIME="build/paquet/runtime"
SORTIE="build/installeurs"

echo "==> 1/4 Préparation des fichiers (version $VERSION)"
./gradlew --no-daemon --quiet preparerPaquet
JAR="flux-$VERSION.jar"

echo "==> 2/4 Modules Java nécessaires"
# On analyse le jar de Flux ; jdeps suit tout seul les bibliothèques qu'il utilise (--class-path).
MODULES="$("$JH/bin/jdeps" --ignore-missing-deps --print-module-deps --multi-release 21 \
  --class-path "$LIB/*" "$LIB/$JAR")"
# + JavaFX, + jdk.unsupported (utilisé par certaines bibliothèques), + les traductions françaises
MODULES="$MODULES,javafx.controls,jdk.unsupported,jdk.localedata"
echo "    $MODULES"

echo "==> 3/4 Java embarqué (jlink)"
rm -rf "$RUNTIME" "$SORTIE"
"$JH/bin/jlink" --module-path "$JH/jmods" --add-modules "$MODULES" \
  --include-locales=fr,en --strip-debug --no-header-files --no-man-pages --compress=zip-6 \
  --output "$RUNTIME"

echo "==> 4/4 Installeur ($TYPE)"
COMMUN=(
  --name "$NOM"
  --app-version "$VERSION"
  --vendor "Stephane Koeniguer"
  --description "Client BitTorrent leger et sans publicite"
  --input "$LIB"
  --main-jar "$JAR"
  --main-class fr.flux.Lanceur
  --runtime-image "$RUNTIME"
  --dest "$SORTIE"
)

case "$(uname -s)" in
  Darwin)
    # macOS : on crée d'abord l'application (Flux.app), on y déclare les liens magnet et les
    # fichiers .torrent, puis on l'emballe dans un .dmg.
    "$JH/bin/jpackage" --type app-image "${COMMUN[@]}" \
      --icon packaging/icones/flux.icns \
      --mac-package-identifier fr.flux.app --mac-package-name "$NOM" \
      --java-options "-Xdock:name=$NOM"

    PLIST="$SORTIE/$NOM.app/Contents/Info.plist"
    P=/usr/libexec/PlistBuddy
    "$P" -c "Delete :CFBundleURLTypes" "$PLIST" 2>/dev/null || true
    "$P" -c "Delete :CFBundleDocumentTypes" "$PLIST" 2>/dev/null || true
    "$P" -c "Add :CFBundleURLTypes array" "$PLIST"
    "$P" -c "Add :CFBundleURLTypes:0 dict" "$PLIST"
    "$P" -c "Add :CFBundleURLTypes:0:CFBundleURLName string Lien magnet" "$PLIST"
    "$P" -c "Add :CFBundleURLTypes:0:CFBundleURLSchemes array" "$PLIST"
    "$P" -c "Add :CFBundleURLTypes:0:CFBundleURLSchemes:0 string magnet" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes array" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes:0 dict" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes:0:CFBundleTypeName string Fichier torrent" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes:0:CFBundleTypeRole string Viewer" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes:0:LSHandlerRank string Default" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes:0:CFBundleTypeExtensions array" "$PLIST"
    "$P" -c "Add :CFBundleDocumentTypes:0:CFBundleTypeExtensions:0 string torrent" "$PLIST"

    # Modifier Info.plist casse la signature : on re-signe (signature « ad hoc », sans compte
    # développeur Apple). Sans ça, macOS dirait que l'application est endommagée.
    codesign --force --deep --sign - "$SORTIE/$NOM.app"

    if [[ "$TYPE" != "app-image" ]]; then
      "$JH/bin/jpackage" --type "$TYPE" --app-image "$SORTIE/$NOM.app" \
        --name "$NOM" --app-version "$VERSION" --dest "$SORTIE"
    fi
    ;;
  MINGW*|MSYS*|CYGWIN*)
    OPTIONS=(--icon packaging/icones/flux.ico)
    if [[ "$TYPE" != "app-image" ]]; then
      OPTIONS+=(
        --file-associations packaging/torrent.properties
        --win-per-user-install          # installation dans le profil : pas besoin d'être administrateur
        --win-dir-chooser
        --win-menu --win-menu-group "$NOM"
        --win-shortcut
        --win-upgrade-uuid 7c1d6f8e-3b2a-4f5e-9a41-5e2f0d8c6b13   # ne jamais changer : permet les mises à jour
      )
    fi
    "$JH/bin/jpackage" --type "$TYPE" "${COMMUN[@]}" "${OPTIONS[@]}"
    ;;
  *)
    OPTIONS=(--icon packaging/icones/flux.png)
    if [[ "$TYPE" != "app-image" ]]; then
      OPTIONS+=(
        --file-associations packaging/torrent.properties
        --linux-package-name flux
        --linux-shortcut
        --linux-menu-group Network
        --linux-app-category net
        --resource-dir packaging/linux   # raccourci personnalisé : accepte les liens magnet (%U)
      )
    fi
    "$JH/bin/jpackage" --type "$TYPE" "${COMMUN[@]}" "${OPTIONS[@]}"
    ;;
esac

echo "==> Terminé :"
ls -1 "$SORTIE"

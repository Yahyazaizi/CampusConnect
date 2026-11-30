#!/usr/bin/env bash
# À lancer sur une machine AVEC réseau (Maven Central, Google Maven, plugins.gradle.org, services.gradle.org, npm)
# et Android SDK (platform 36 + build-tools). Produit _migration/build_report.txt : résultats RÉELS, rien n'est simulé.
# Prérequis : JDK 17, ANDROID_HOME (ou local.properties sdk.dir=...), app/google-services.json (sinon build possible mais Firebase inactif).
cd "$(dirname "$0")/.." || exit 1
R=_migration/build_report.txt; : > "$R"
run() { echo "### $*" | tee -a "$R"; "$@" 2>&1 | tail -${TAIL:-40} | tee -a "$R"; echo "EXIT=${PIPESTATUS[0]}" | tee -a "$R"; }
run java -version
run python3 -I _migration/verification_jvm/check_ui.py
run python3 -I _migration/verification_jvm/check_gradle_catalog.py
chmod +x gradlew
run ./gradlew --no-daemon assembleDebug
run ./gradlew --no-daemon testDebugUnitTest
run ./gradlew --no-daemon lint
TAIL=15 run ./gradlew --no-daemon assembleRelease
( cd functions && run npm install --no-audit --no-fund && run npm test )
echo "Rapport : $R (joindre ce fichier pour la session suivante ; erreurs de compilation = coller les premières lignes « error: »)"

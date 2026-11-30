#!/usr/bin/env bash
# Vérification JVM (SANS Android/Gradle) du code Java migré. À lancer depuis la racine du projet :
#   bash _migration/verification_jvm/run.sh
# Prérequis : JDK 17+ ; junit4 + hamcrest-core (apt : junit4) ou JUNIT_CP=chemin/junit.jar:chemin/hamcrest-core.jar
# ATTENTION : les stubs (stubs/) sont écrits à la main (signatures Firebase/Play Services). Ce contrôle valide la
# cohérence interne du Java, PAS l'exactitude des vraies bibliothèques : seul `./gradlew assembleDebug testDebugUnitTest` fait foi.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CP="${JUNIT_CP:-/usr/share/java/junit4.jar:/usr/share/java/hamcrest-core.jar}"
SRC="$ROOT/app/src/main/java"; TST="$ROOT/app/src/test/java"; STUBS="$ROOT/_migration/verification_jvm/stubs"
OUT="$(mktemp -d)"; trap 'rm -rf "$OUT"' EXIT
D=com/campusconnect/app/data
echo "== 1/4 Compilation des repositories du Lot 2 contre les stubs =="
cd "$SRC"
javac --release 17 -encoding UTF-8 -Xlint:unchecked -d "$OUT" -cp "$CP" -sourcepath "$SRC:$STUBS" \
  $D/AuthRepository.java $D/AnnouncementRepository.java $D/JobsRepository.java $D/EventsRepository.java \
  $D/ChatRepository.java $D/AiRepository.java
echo "== 2/4 Tests de comportement Lot 2 =="
javac --release 17 -encoding UTF-8 -d "$OUT" -cp "$OUT:$CP" -sourcepath "$SRC:$STUBS" "$ROOT/_migration/verification_jvm/tests/Lot2RepoTest.java"
java -Dfile.encoding=UTF-8 -cp "$OUT" com.campusconnect.app.data.Lot2RepoTest
echo "== 3/4 Régression JUnit Lot 1 (234 tests attendus ; NewsRepositoryTest exclu : Retrofit) =="
cd "$TST"
TESTS=$(ls $D/*Test.java | grep -v NewsRepositoryTest)
javac --release 17 -encoding UTF-8 -d "$OUT" -cp "$CP" -sourcepath "$SRC:$STUBS" $TESTS
CLASSES=$(for f in $TESTS; do echo -n "$(echo "${f%.java}" | tr / .) "; done)
java -cp "$OUT:$CP" org.junit.runner.JUnitCore $CLASSES | tail -4
echo "== 4/4 ViewModels Java du Lot 3 : compilation (-Xlint:unchecked) + tests de comportement =="
cd "$SRC"
U=com/campusconnect/app/ui
javac --release 17 -encoding UTF-8 -Xlint:unchecked -d "$OUT" -sourcepath "$SRC:$STUBS" \
  $U/*ViewModel.java
javac --release 17 -encoding UTF-8 -Xlint:unchecked -d "$OUT" -cp "$OUT" -sourcepath "$SRC:$STUBS" "$ROOT/_migration/verification_jvm/tests/Lot3VmTest.java"
timeout 120 java -Dfile.encoding=UTF-8 -cp "$OUT" com.campusconnect.app.ui.Lot3VmTest
echo "== 4b/4 Tests de comportement des 9 ViewModels ajoutés en fin de Lot 3 =="
javac --release 17 -encoding UTF-8 -d "$OUT" -cp "$OUT" -sourcepath "$SRC:$STUBS" "$ROOT/_migration/verification_jvm/tests/Lot3VmTest2.java"
timeout 120 java -Dfile.encoding=UTF-8 -cp "$OUT" com.campusconnect.app.ui.Lot3VmTest2
echo "== 5/5 AiRepository (Assistant IA) contre un serveur simulé : paramètres, réponses, toutes les erreurs =="
javac --release 17 -encoding UTF-8 -d "$OUT" -cp "$OUT" -sourcepath "$SRC:$STUBS" "$ROOT/_migration/verification_jvm/tests/Lot4AiTest.java"
java -Dfile.encoding=UTF-8 -cp "$OUT" com.campusconnect.app.data.Lot4AiTest

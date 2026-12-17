#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
version=26.1.0.118079
app="${SONARQUBE_HOME:?Set SONARQUBE_HOME to the unpacked SonarQube 26.1.0.118079 distribution}/lib/sonar-application-$version.jar"
[[ -f "$app" ]] || { echo "Missing $app" >&2; exit 1; }

mkdir -p target
work=$(mktemp -d target/build.XXXXXXXX)
trap 'rm -rf -- "$work"' EXIT
jarfile="$work/sonarqube-community-worker-plugin-$version.jar"
package=io.github.mysstack.sonar.worker
javac --release 21 -proc:none -cp "$app" -d "$work/main" src/main/java/io/github/mysstack/sonar/worker/*.java
printf 'Premain-Class: %s.WorkerAgent\nImplementation-Version: %s\n' "$package" "$version" > "$work/manifest"
jar --create --file "$jarfile" --manifest "$work/manifest" --date=2026-01-01T00:00:00Z \
  -C "$work/main" . -C src/main/resources .
javac --release 21 -proc:none -cp "$app:$jarfile" -d "$work/test" src/test/java/io/github/mysstack/sonar/worker/*.java
# Only -javaagent loads our JAR. Putting it on -cp would mask packaging issues.
test_worker() {
  java -javaagent:"$jarfile" -cp "$app:$work/test" "$package.WorkerTest" "$1"
}
unset SQ_CE_WORKERS
test_worker 1
SQ_CE_WORKERS=2 test_worker 2
SQ_CE_WORKERS=10 test_worker 10
mv "$jarfile" target/
sha256sum "target/${jarfile##*/}"

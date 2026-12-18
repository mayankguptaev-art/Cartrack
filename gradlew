#!/usr/bin/env sh
set -eu
DIST="${GRADLE_USER_HOME:-$HOME/.gradle}/cartrack/gradle-8.9"
GRADLE="$DIST/gradle-8.9/bin/gradle"
if [ ! -x "$GRADLE" ]; then
  mkdir -p "$DIST"
  echo "Downloading Gradle 8.9. Internet connection is required for the first run."
  curl -fL https://services.gradle.org/distributions/gradle-8.9-bin.zip -o "$DIST/gradle.zip"
  unzip -oq "$DIST/gradle.zip" -d "$DIST"
fi
exec "$GRADLE" "$@"

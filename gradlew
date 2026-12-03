#!/bin/sh
# Gradlew minimal untuk MultiMuse.
# Mengunduh distribusi Gradle sesuai gradle/wrapper/gradle-wrapper.properties
# bila belum ada, lalu menjalankan build. Android Studio biasanya
# memakai wrapper-nya sendiri; skrip ini berguna untuk build lewat terminal.
set -e
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
DIST_URL=$(grep '^distributionUrl=' "$APP_HOME/gradle/wrapper/gradle-wrapper.properties" | cut -d= -f2- | sed 's/\\:/:/g')
DIST_NAME=$(basename "$DIST_URL" .zip)
DIST_DIR="$GRADLE_USER_HOME/wrapper/dists/$DIST_NAME"
GRADLE_BIN="$DIST_DIR/$DIST_NAME/bin/gradle"

if [ ! -x "$GRADLE_BIN" ]; then
  echo "Mengunduh Gradle $DIST_NAME ..."
  mkdir -p "$DIST_DIR"
  TMP_ZIP=$(mktemp /tmp/gradle-XXXXXX.zip)
  if command -v curl >/dev/null 2>&1; then
    curl -L -o "$TMP_ZIP" "$DIST_URL"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$TMP_ZIP" "$DIST_URL"
  else
    echo "Butuh curl atau wget untuk mengunduh Gradle." >&2
    exit 1
  fi
  unzip -q -o "$TMP_ZIP" -d "$DIST_DIR"
  rm -f "$TMP_ZIP"
fi

exec "$GRADLE_BIN" "$@"

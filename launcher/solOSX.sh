#!/usr/bin/env bash

cd "$(dirname "$0")" || exit 1
ARCH=$(uname -m)
if [[ "$ARCH" == "x86_64" ]]; then
  JRE=lwjreOSX/bin/java
elif [[ "$ARCH" == "arm64" ]]; then
  JRE=lwjreOSXArm/bin/java
else
  echo "Unsupported architecture $ARCH"
  exit 1
fi

[[ -x "$JRE" ]] || JRE=java
exec "$JRE" -XstartOnFirstThread -jar libs/solDesktop.jar -noSplash "$@"

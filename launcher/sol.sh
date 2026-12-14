#!/usr/bin/env sh
cd "$(dirname "$0")" || exit 1
java=lwjreLinux64/bin/java
[ -x "$java" ] || java=java
exec "$java" -jar libs/solDesktop.jar "$@"

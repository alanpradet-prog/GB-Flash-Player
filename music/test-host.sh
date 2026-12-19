#!/usr/bin/env bash
set -euo pipefail
# Optional private ROM for the Sanctuary DX regression. Resolve before changing directories.
if (( $# )); then set -- "$(realpath "$1")"; fi
cd "$(dirname "$0")"
out="$PWD/build/host"
cmake -S src/main/cpp -B "$out" -DJNI="$JAVA_HOME/include"
cmake --build "$out" --parallel 3
javac -d "$out" src/main/java/music/*.java tests/Test.java tests/TestGbt.java tests/TestLoopFinder.java
java -Xcheck:jni -ea -Djava.library.path="$out" -cp "$out" music.Test
java -ea -cp "$out" music.TestLoopFinder
java -Xcheck:jni -ea -Djava.library.path="$out" -cp "$out" music.TestGbt "$@"

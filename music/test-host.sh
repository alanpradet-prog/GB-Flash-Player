#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="$PWD/build/host"
cmake -S src/main/cpp -B "$out" -DJNI="$JAVA_HOME/include"
cmake --build "$out" --parallel 3
javac -d "$out" src/main/java/music/*.java tests/Test.java
java -Xcheck:jni -ea -Djava.library.path="$out" -cp "$out" music.Test

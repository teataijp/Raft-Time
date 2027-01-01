#!/bin/bash
# tools/ships/anchor.sh [all]: anchors before and now, without the game (see AnchorSim)
cd "$(dirname "$0")/../.."; O=$(mktemp -d); mkdir "$O/src"; J=src/main/java/com/raftime/endlessocean/ship; git show 79ee8c3f:$J/Motion.java | sed 's/\bMotion\b/MotionOld/g' > "$O/src/MotionOld.java"
javac -encoding UTF-8 -nowarn -d "$O" "$O/src/MotionOld.java" $J/Motion.java $J/Cable.java tools/ships/AnchorSim.java && nice -n 15 java -Dstdout.encoding=UTF-8 -Xmx300m -cp "$O" AnchorSim "$@"; rm -rf "$O"

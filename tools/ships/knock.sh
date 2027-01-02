#!/bin/bash
# tools/ships/knock.sh: what knocks on ground cost a hull, before and now, without the game (see KnockSim)
cd "$(dirname "$0")/../.."; O=$(mktemp -d); javac -encoding UTF-8 -nowarn -d "$O" src/main/java/com/raftime/endlessocean/ship/Knock.java tools/ships/KnockSim.java && nice -n 15 java -Dstdout.encoding=UTF-8 -Xmx200m -cp "$O" KnockSim; rm -rf "$O"

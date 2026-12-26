#!/bin/bash
# Holds a design against the construction standard with many seeds: tools/isles/check.sh GlacierShards [seeds 32] [first seed 1]
# Names every loose block, thin neck, lamp without hold, half door ... with coordinates (x, z centred, y above the sea). "(look)" = no failure, but have a look.
cd "$(dirname "$0")/../.."; I=src/main/java/com/raftime/endlessocean/isles; O=/tmp/isles/$(basename "$PWD")/check; mkdir -p "$O"; export JAVA_TOOL_OPTIONS=
javac -nowarn -d "$O" $I/build/*.java $I/design/*.java $(ls $I/design2/*.java 2>/dev/null) 2>&1 | grep -A3 error && exit 2
nice java -Xmx3g -cp "$O" com.raftime.endlessocean.isles.build.Audit "$@" 2>&1 | grep -v 'Picked up'; exit ${PIPESTATUS[0]}

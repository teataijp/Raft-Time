#!/bin/bash
# tools/isles/gloom.sh amethyst|coral SEEDS Design ...   (see Gloom.java)
cd "$(dirname "$0")/../.."; I=src/main/java/com/raftime/endlessocean/isles; O=/tmp/isles/$(basename "$PWD")/gloom; mkdir -p "$O"; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
javac -nowarn -d "$O" $I/build/*.java $I/design/*.java $I/design2/*.java tools/isles/Gloom.java 2>&1 | grep -A3 error && exit 2
nice java $GLOWOPT -Xmx${HEAP:-1100m} -cp "$O" com.raftime.endlessocean.isles.build.Gloom "$@" 2>&1

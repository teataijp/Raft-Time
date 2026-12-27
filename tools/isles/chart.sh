#!/bin/bash
# What the charts of many worlds carry, without Minecraft: tools/isles/chart.sh [charts 20] [reach 30000] [full = as if the whole register were finished]
cd "$(dirname "$0")/../.."; I=src/main/java/com/raftime/endlessocean/isles; O=/tmp/isles/$(basename "$PWD")/chart; mkdir -p "$O"; export JAVA_TOOL_OPTIONS=; D2=$(ls $I/design2/*.java 2>/dev/null)
javac -nowarn -d "$O" $I/{Atlas,Auditor,Census,Isle,IsleType,IsleStore,Layout,Layouts,Ledger,OldWorlds,Planner,Sea,Noise,Shapes}.java $I/build/*.java $I/design/*.java $D2 $(find tools/isles/stub -name '*.java') 2>&1 | grep -A3 error
java -Xmx2g -cp "$O" com.raftime.endlessocean.isles.Census "${1:-20}" "${2:-30000}" ${3:+docs/atm10/isles2/register.json} 2>&1 | grep -v 'Picked up'

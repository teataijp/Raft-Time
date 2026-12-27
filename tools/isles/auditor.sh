#!/bin/bash
# Audits every registered design: tools/isles/auditor.sh SHARD SHARDS SEEDS FIRST OUT.tsv [old = the islands of 2.0 too, for their times]
cd "$(dirname "$0")/../.."; I=src/main/java/com/raftime/endlessocean/isles; O=/tmp/isles/$(basename "$PWD")/auditor; mkdir -p "$O"; export JAVA_TOOL_OPTIONS=
javac -nowarn -d "$O" $I/{Atlas,Auditor,Census,Isle,IsleType,IsleStore,Layout,Layouts,Ledger,OldWorlds,Planner,Sea,Noise,Shapes}.java $I/build/*.java $I/design/*.java $I/design2/*.java $(find tools/isles/stub -name '*.java') 2>&1 | grep -A3 error && exit 2
java -Xmx${HEAP:-4g} -cp "$O" com.raftime.endlessocean.isles.Auditor "$@"

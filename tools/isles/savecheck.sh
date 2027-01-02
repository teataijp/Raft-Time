#!/bin/bash
# Do worlds of a released version keep the islands people have seen? tools/isles/savecheck.sh RELEASED_COMMIT     Without Minecraft; run it before every release that changes Layouts or Planner.
set -e; cd "$(dirname "$0")/../.."; T=$(mktemp -d); export JAVA_TOOL_OPTIONS=; I=src/main/java/com/raftime/endlessocean/isles; P=com.raftime.endlessocean.isles.SaveCheck
git worktree add -q --detach "$T/old" "$1"; trap 'git worktree remove --force "$T/old"; rm -rf "$T"' EXIT; H=$PWD
for w in "$T/old" "$H"; do cd "$w"; O=$T/c$([ "$w" = "$H" ] && echo new || echo old); mkdir "$O"; javac -nowarn -d "$O" $I/{Atlas,Auditor,Census,Isle,IsleType,IsleStore,Layout,Layouts,Ledger,OldWorlds,Planner,Sea,Noise,Shapes}.java $I/build/*.java $I/design/*.java $I/design2/*.java $(find tools/isles/stub -name '*.java') "$H/tools/isles/save/SaveCheck.java" 2>&1 | grep -A3 error || true; done
N=src/main/java/com/raftime/endlessocean/nether/NetherIsles.java; [ "$(grep -hE "SEA = new Sea|int LEVEL" "$T/old/$N" "$H/$N" | sort -u | wc -l)" = 2 ] || { echo "error: the chart of the Nether has changed; adapt SaveCheck.NETHER"; exit 1; }
java -cp "$T/cold" $P dump "$T/was.txt" "$T/w" 2>&1 | tail -1; java -cp "$T/cnew" $P check "$T/was.txt" "$T/w" 2>&1 | grep -v Picked | tee "$T/out"; grep -q 'of them changed 0;' "$T/out"

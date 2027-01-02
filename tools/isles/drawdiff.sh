#!/bin/bash
# Which islands are drawn differently than in a released version, and where? tools/isles/drawdiff.sh RELEASED_COMMIT OUT.tsv [SEEDS, 1,1001 to begin with]     Without Minecraft.
# DESIGN: the drawing itself changed. "escape only": only the last step, which lets people out of traps, does something else.
set -e; cd "$(dirname "$0")/../.."; T=$(mktemp -d); export JAVA_TOOL_OPTIONS=; I=src/main/java/com/raftime/endlessocean/isles; P=com.raftime.endlessocean.isles.DrawDiff; S=${3:-1,1001}; OUT=$(realpath -m "$2"); H=$PWD
git worktree add -q --detach "$T/old" "$1"; trap 'git -C "$H" worktree remove --force "$T/old"; rm -rf "$T"' EXIT
for w in old new; do [ $w = old ] && cd "$T/old" || cd "$H"; mkdir "$T/c$w"; javac -nowarn -d "$T/c$w" $I/{Atlas,Auditor,Census,Isle,IsleType,IsleStore,Layout,Layouts,Ledger,OldWorlds,Planner,Sea,Noise,Shapes}.java $I/build/*.java $I/design/*.java $I/design2/*.java $(find tools/isles/stub -name '*.java') "$H/tools/isles/save/DrawDiff.java" 2>&1 | grep -A3 error || true; done
for w in old new; do java -Xmx1600m -cp "$T/c$w" $P dump "$T/d$w" $S; done; java -Xmx1600m -cp "$T/cnew" $P diff "$T/dold" "$T/dnew" > "$OUT"; cp "$T"/d*/*.fail "$(dirname "$OUT")" 2>/dev/null || true

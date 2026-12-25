#!/bin/bash
# Runs the whole of ATM10A with this branch's jar and prints one page (exit 1 when something failed). About half an hour.
#   ci/pack.sh ["isles | big | ships | world again | loot chunks | temples temple | nether"]     from any worktree on a branch atm10 or atm10-*
#   ci/pack.sh wait                                                only waits for the run of the current commit and prints its page
# The parts are explained in .github/pack-run, the only file it commits and pushes. "base existing" measures the plain pack again (its numbers are kept in ci/base-*.tsv).
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)" || exit 1; B=$(git branch --show-current); R=teataijp/Raft-Time; f=.github/pack-run
if [ "$1" != wait ]; then n=$(( $(sed -n 's/^# run //p' $f) + 1 )); sed -i "s/^# run .*/# run $n/" $f; [ -n "$1" ] && sed -i "s/^JOBS=.*/JOBS=\"$1\"/" $f; git commit -qm "Pack run $n" $f && git push -q origin "$B" 2>/dev/null; fi
H=$(git rev-parse HEAD); for i in $(seq 1 ${POLLS:-240}); do S=$(gh api "repos/$R/actions/runs?head_sha=$H" --jq '[.workflow_runs[]|select(.name=="pack")][0]|.status+" "+(.conclusion//"")'); case "$S" in completed*) break;; esac; sleep 15; done; echo "pack $B ${H:0:7} $S"
D=/home/claude/out/pack-$B; rm -rf "$D"; mkdir -p "$D"; cp ci/base-*.tsv "$D/"
for b in $(git ls-remote --heads origin "out-pack-$B-*" | sed 's#.*refs/heads/##'); do T=$(mktemp -d); git clone -q --depth 1 -b "$b" "https://github.com/$R" "$T/o" 2>/dev/null; if [ "$(cat "$T/o/SOURCE_COMMIT.txt" 2>/dev/null)" = "$H" ]; then echo "  has ${b#out-pack-$B-}"; cat "$T/o/boots.txt" >> "$D/boots.txt" 2>/dev/null; rm -rf "$T/o/.git" "$T/o/boots.txt" "$T/o/summary.txt"; cp -r "$T/o/." "$D/"; fi; rm -rf "$T"; done
python3 ci/pack_run.py compare "$D"; python3 ci/pack_run.py summary "$D"; cat "$D/summary.txt"; echo "all of it: $D"; case "$S" in "completed success") ;; completed*) exit 1;; *) exit 2;; esac

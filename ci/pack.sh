#!/bin/bash
# Runs the whole of ATM10A with this branch's jar and prints one page (exit 1 when something failed).
#   ci/pack.sh ["isles loot ships report again"] [TYPE,TYPE..]     from any worktree on a branch atm10 or atm10-*
#   ci/pack.sh wait                                                only waits for the run of the current commit and prints its page
# It commits and pushes .github/pack-run, nothing else. "base" measures the plain pack again (its numbers are kept in ci/base-*.tsv).
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)" || exit 1; B=$(git branch --show-current); R=teataijp/Raft-Time; f=.github/pack-run
if [ "$1" != wait ]; then n=$(( $(sed -n 's/^# run //p' $f) + 1 )); sed -i "s/^# run .*/# run $n/" $f; [ -n "$1" ] && sed -i "s/^RUNS=.*/RUNS=\"$1\"/" $f; [ -n "$2" ] && sed -i "s/^ISLES=.*/ISLES=$2/" $f; git commit -qm "Pack run $n" $f && git push -q origin "$B" 2>/dev/null; fi
H=$(git rev-parse HEAD); for i in $(seq 1 ${POLLS:-800}); do S=$(gh api "repos/$R/actions/runs?head_sha=$H" --jq '[.workflow_runs[]|select(.name=="pack")][0]|.status+" "+(.conclusion//"")'); case "$S" in completed*) break;; esac; sleep 15; done; echo "pack $B ${H:0:7} $S"
case "$S" in completed*) D=/home/claude/out/pack-$B; rm -rf "$D"; git clone -q --depth 1 -b "out-pack-$B" "https://github.com/$R" "$D"; cat "$D/summary.txt"; echo "all of it: $D"; [ "$S" = "completed success" ];; *) exit 2;; esac

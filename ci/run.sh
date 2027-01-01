#!/bin/bash
# Starts a run on GitHub and fetches its results. It costs machine time, so: only the release lead, only what has changed, no repeat of what was good.
#   ci/run.sh start KIND     KIND is atm, pack, client or audit: counts up .github/KIND-run (write what is wanted into it first) and pushes that one change to the release branch
#   ci/run.sh get KIND       waits, looking every five minutes, and lays the results of the current commit into /home/claude/out/KIND
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)" || exit 1; K=$2; R=teataijp/Raft-Time; f=.github/$K-run; B=${BRANCH:-atm10-echovillage}
case "$1" in
start)
  case $K in atm|pack) python3 ci/plan.py $K || exit 1;; esac
  git fetch -q origin "$B" || exit 1; for o in atm pack client audit; do [ $o = $K ] || git diff --quiet FETCH_HEAD HEAD -- .github/$o-run || { echo "this push would start $o too: push that first with [skip ci] in the newest message"; exit 1; }; done
  [ $K = client ] && { [ -n "$(git diff HEAD --name-only -- $f)" ] || { echo "change $f first"; exit 1; }; git commit -qm "Run client" $f && git push -q origin "HEAD:refs/heads/$B" && git log --oneline -1; exit; }
  n=$(( $(sed -n 's/^# run //p' $f) + 1 )); sed -i '/^# run /d' $f; echo "# run $n" >> $f; git add $f; git commit -qm "Run $K $n: $(sed -n 's/^\(TESTS\|JOBS\)=//p' $f | cut -c1-150)" && git push -q origin "HEAD:refs/heads/$B" && git log --oneline -1;;
get)
  H=${3:-$(git log -1 --format=%H -- $f)}
  for i in $(seq 1 ${POLLS:-1}); do S=$(gh api "repos/$R/actions/runs?head_sha=$H" --jq "[.workflow_runs[]|select(.name==\"$K\")][0]|\"\(.id) \(.status) \(.conclusion // \"\")\""); case "$S" in *completed*) break;; esac; [ $i = ${POLLS:-1} ] || sleep 300; done; echo "$K ${H:0:8} $S"
  case "$S" in *completed*) D=/home/claude/out/$K; rm -rf "$D"; git clone -q --depth 1 -b out-$K "https://github.com/$R" "$D"; rm -rf "$D/.git"; [ "$(cat "$D/SOURCE_COMMIT.txt")" = "$H" ] || echo "THE RESULTS ARE OF ANOTHER COMMIT"; grep -E '^==|TEST\] (FAIL|DONE)' "$D/results.txt" | cut -c1-400;; esac;;
*) sed -n 2,5p "$0";;
esac

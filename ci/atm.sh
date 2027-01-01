#!/bin/bash
# The tests of ci/tests.txt that are named, one server each, logs to /tmp/o: ci/atm.sh NAME...     (on a GitHub machine, see .github/workflows/atm.yml)
python3 ci/plan.py lines "$@" > /tmp/tests.txt; mkdir -p run; grep -q "t.echo" /tmp/tests.txt && python3 ci/fetch_echo.py echo-warrior.jar | tee /tmp/o/echo.log
# an older version of the mod, whole commit ids only: just that commit is fetched
old() { [ -d "$2" ] && [ "$(git -C "$2" rev-parse HEAD)" = "$1" ] && return; rm -rf "$2"; git worktree prune; git fetch -q --depth 1 origin "$1" && git worktree add -f "$2" "$1" > /dev/null 2>&1; }
while read -r name level secs args <&3; do
  case "$args" in *introtest*) ;; *) args="$args -Dt.intro=false";; esac # players of a test are new to its world and would all be given the opening film
  # ~name: the same with 2.0.0-beta.5, whose world the next test (+name) then opens
  from=$(echo "$args" | sed -n 's/.*-Dt\.from=\([0-9a-f]*\).*/\1/p'); case "$name" in \~*) name=${name#\~}; from=f6f80fcf8ff3824b4fdb0f69b490341259d98e10;; esac
  # a new world has the config of a new installation too: what another test left there would count
  case "$name" in +*) name=${name#+};; *) rm -rf run/world run/config;; esac; echo eula=true > run/eula.txt
  printf 'online-mode=false\nlevel-type=%s\nlevel-seed=raft\nmax-tick-time=-1\nview-distance=8\nsimulation-distance=8\nspawn-protection=0\n' "$(echo $level | sed 's/:/\\:/')" > run/server.properties
  case "$args" in *t.view=6*) sed -i "s/-distance=8/-distance=6/" run/server.properties;; esac # a player who sees little
  rm -rf run/mods; mods=$(echo "$args" | sed -n 's/.*-Dt\.mods=\([^ ]*\).*/\1/p'); [ -n "$mods" ] && { python3 ci/fetch_mods.py run/mods ${mods//,/ } 2>&1 | tee /tmp/o/$name-mods.log; }
  (sleep $((secs-25)); for p in $(pgrep -f "DevLaunch|nogui"); do jstack $p 2>/dev/null; done > /tmp/o/$name.jstack.log) & J=$!
  # -Dt.from=COMMIT: this start uses that older version of the mod, so that the next one opens a really old world
  if [ -n "$from" ]; then
    O=/tmp/old-${from:0:7}; old $from $O || { echo "$name: version $from could not be fetched"; continue; }
    mkdir -p $O/run; rm -rf $O/run/world; [ -d run/world ] && mv run/world $O/run/; cp run/eula.txt run/server.properties $O/run/
    (cd $O && timeout $secs ./gradlew runServer $args --console=plain > /tmp/o/$name.log 2>&1 < /dev/null) || echo "$name exit $?"; mv $O/run/world run/
  else timeout $secs ./gradlew runServer $args --console=plain > /tmp/o/$name.log 2>&1 < /dev/null || echo "$name exit $?"; fi
  kill $J 2>/dev/null; pkill -9 -f DevLaunch; sleep 2
  grep -aE 'TEST\] (FAIL|DONE)' /tmp/o/$name.log | sed "s/^/$name: /"; grep -aqE 'TEST\] DONE' /tmp/o/$name.log || echo "$name: NO RESULT"
done 3< /tmp/tests.txt
# a red mark for a failed or missing result, so that green means something
! grep -LE 'TEST\] DONE [0-9]+ checks, 0 failed' $(sed 's/ .*//; s/^[~+]*//; s#.*#/tmp/o/&.log#' /tmp/tests.txt) 2>&1 | grep .

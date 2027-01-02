#!/bin/bash
# Puts the results of a run on one branch that is overwritten every time: ci/publish.sh FOLDER BRANCH     PICTURES=yes keeps pictures and sound, JAR=yes the jar
# results.txt: what every test said. Of each log only the last 200 KB. Our outputs once made this repository 6.6 GB.
set -e; cd "$1"; B=$2; T=$(mktemp); find . -name .git -prune -exec rm -rf {} +
find . -name '*.log' | sort | while read -r f; do echo "== ${f#./}"; grep -aE '(TEST|PACKREPORT)\]' "$f" | sed -E 's/^\[[^]]*\] \[[^]]*\]( \[[^]]*\]:)*//' | cut -c1-1500 || true; done > results.txt
find . -type f \( -name '*.log' -o -name '*.try*' \) -size +200k | while read -r f; do tail -c 200000 "$f" > $T; cat $T > "$f"; done
find . -type f \( -name '*.vol' -o -name '*.problems' -o -name '*.raw' -o -name 'install.log' \) -delete; find . -type f -name '*jstack*' -size +60k | while read -r f; do tail -c 60000 "$f" > $T; cat $T > "$f"; done
[ "$PICTURES" = yes ] || find . -type f \( -name '*.png' -o -name '*.jpg' -o -name '*.ogg' -o -name '*.flac' \) -delete
[ "$JAR" = yes ] || find . -type f -name '*.jar' -delete
find . -type f ! -name '*.jar' ! -name '*.png' ! -name '*.ogg' ! -name '*.flac' ! -name results.txt -size +2M -delete; find . -type f -empty -delete
# GitHub takes no file of 100 MB or more: put such a jar together again with cat NAME.part* > NAME
find . -type f -name '*.jar' | while read -r f; do sha256sum "$f" >> SHA256.txt; [ $(stat -c %s "$f") -lt 95000000 ] || { split -b 50M -d "$f" "$f.part"; rm "$f"; }; done
echo "$GITHUB_SHA" > SOURCE_COMMIT.txt; echo "$GITHUB_RUN_ID" > RUN.txt; du -sh .; git init -q -b "$B"; git add -A; git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm "Output of $GITHUB_SHA"
git push -qf "https://x-access-token:$TOKEN@github.com/$GITHUB_REPOSITORY" "$B"

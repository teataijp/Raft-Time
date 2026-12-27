# What a take has so far, on a branch out-film-NAME-live: its log and one picture of each second
D=$(mktemp -d); grep -a 'FILM\]' client.log > $D/film.log; tail -3 pack.log > $D/memory.log; tail -40 client.log > $D/tail.log; for f in run/client/film/live/*.png; do [ -f "$f" ] && ffmpeg -nostdin -loglevel error -y -i "$f" -q:v 2 $D/$(basename ${f%.png}).jpg; done
cd $D; git init -q -b "out-film-$1-live"; git add -A; git -c user.name=ci -c user.email=ci@users.noreply.github.com commit -qm live; git push -qf https://x-access-token:$GH_T@github.com/$GH_R "out-film-$1-live" 2>/dev/null; rm -rf $D

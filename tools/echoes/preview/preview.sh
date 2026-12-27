#!/bin/bash
# preview.sh FOLDER: pictures of the looks of all sixty active skills, five moments each, without the game
set -e; D=$(cd "$(dirname "$0")" && pwd); S=$D/../../../src/main/java/com/raftime/endlessocean/skill; O=${1:?folder}; T=$(mktemp -d); mkdir -p "$O"
python3 - "$D/../../../src/main/resources/data/endlessocean/echo_skills.json" > "$T/looks.txt" <<'P'
import json, sys
for k, e in json.load(open(sys.argv[1])).items():
    s = e['skills'][0]; far = min(12, max([3] + [x.get('range', 0) * .7 for x in s['steps']] + [x.get('length', 0) * .8 for x in s['steps']] + [x.get('radius', 0) * .8 for x in s['steps'] if x.get('on') != 'foe'] + [5 if x.get('on') == 'foe' else 0 for x in s['steps']]))
    print('kit', k, *e['colours'], far, int(any(x['do'] in ('dash', 'leap') for x in s['steps'])), sep='\t')
    for l in s.get('look', []): print('look', *[f'{a}={b}' for a, b in l.items()], sep='\t')
P
javac -d "$T" "$S/Look.java" "$S/Figures.java" "$S/Shapes.java" "$D/Preview.java"; java -Djava.awt.headless=true -cp "$T" Preview "$T/looks.txt" "$O"; rm -rf "$T"

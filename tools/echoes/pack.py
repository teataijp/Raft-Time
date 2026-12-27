"""Brings the exported Echoes into the mod: python3 tools/echoes/pack.py [EXPORT] [ECHOES_JSON]
Writes cast.json, one packed model a person, textures, item models and the English words (lang_people.json, read by gen_assets.py)."""
import json, os, shutil, struct, sys
import numpy as np
from PIL import Image
import rest
SRC = sys.argv[1] if len(sys.argv) > 1 else '/home/claude/out/echoes_export'; TEXTS = sys.argv[2] if len(sys.argv) > 2 else '/home/claude/out/echoes2/echoes.json'
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, '..', '..'); A = ROOT + '/src/main/resources/assets/endlessocean'; D = ROOT + '/src/main/resources/data/endlessocean'
def folder(p): os.makedirs(p, exist_ok=True); return p
people = json.load(open(TEXTS))['echoes']; cast, lang, done = [], {}, []
FAMILY = dict(duelist='sword', reach='spear', gun='gun', tank='hammer', scout='sword', thrower='thrown', buffer='staff', healer='staff', trapper='staff', repairer='tool', siege='cannon', archer='bow', crossbow='crossbow')
for p in people:
    k = p['key']; d = f'{SRC}/{k}'; have = os.path.exists(d + '/model.json'); a = p['attributes']; family = (json.load(open(d + '/data.json')).get('weapon_family') if have else None) or FAMILY[p['role']]
    cast.append(dict(id=k, number=p['number'], name=p['name'], health=a['health'], attack=a['attack'], armor=a['armor'], speed=a['speed'], steady=a['knockback_resistance'], interval=a['attack_interval_ticks'], family=family, duty=p['ship']['best']))
    lang[f'endlessocean.echo.{k}.name'] = p['name']; lang[f'hero.echo_warrior.{k}'] = p['name']; lang[f'endlessocean.echo.{k}.title'] = p['title']; lang[f'endlessocean.echo.{k}.about'] = p['personality']; lang[f'item.endlessocean.{k}_relic'] = p['relic']['item']; lang[f'item.endlessocean.{k}_relic.keepsake'] = p['relic']['keepsake']
    json.dump(dict(parent='minecraft:item/generated', textures=dict(layer0=f'endlessocean:item/echo/{k}')), open(folder(A + '/models/item') + f'/{k}_relic.json', 'w'))
    relic = d + '/relic.png' if have else f"/home/claude/out/echoes2/{p['relic']['picture']}"; im = Image.open(relic).convert('RGBA'); im = im if im.size == (16, 16) else im.resize((16, 16), Image.NEAREST); im.save(folder(A + '/textures/item/echo') + f'/{k}.png')
    if not have: continue
    done.append(k); m = json.load(open(d + '/model.json')); w, h = m['texture_size']; assert max(w, h) <= 128, k
    T = folder(A + '/textures/entity/echo'); shutil.copy(d + '/texture.png', f'{T}/{k}.png'); shutil.copy(d + '/glow.png', f'{T}/{k}_glow.png'); shutil.copy(d + '/portrait.png', folder(A + '/textures/gui/echo') + f'/{k}.png')
    for i in range(3):
        if os.path.exists(f'{d}/skill_{i}.png'): shutil.copy(f'{d}/skill_{i}.png', folder(A + '/textures/gui/echo_skills') + f'/{k}_{i}.png')
    glow = np.asarray(Image.open(d + '/glow.png').convert('RGBA'))[..., 3] > 0; names = [b['name'] for b in m['bones']]; assert len(set(names)) == len(names), k
    pose = {n: [*map(float, v['rotation']), *map(float, v['offset'])] for n, v in m['poses']['picture'].items()}; body = bytearray()
    for b in m['bones']:
        for q in b['quads']:
            u, v = q[3::5], q[4::5]; u0, v0 = int(max(0, np.floor(min(u)))), int(max(0, np.floor(min(v)))); s = glow[v0:max(v0 + 1, int(np.ceil(max(v)))), u0:max(u0 + 1, int(np.ceil(max(u))))]
            for i in range(4): body += struct.pack('>5h', *(round(c * 256) for c in q[i * 5:i * 5 + 3]), *(round(c * 64) for c in q[i * 5 + 3:i * 5 + 5]))
            body.append(1 if s.any() else 0)
    stands, calm = rest.rest(k, [(b['name'], names.index(b['parent']) if b['parent'] else -1, b['pivot'], b['kind'], np.array([q[i * 5:i * 5 + 3] for q in b['quads'] for i in range(4)], float).reshape(-1, 3)) for b in m['bones']], pose); pose.update(stands)
    head = json.dumps(dict(size=[w, h], bones=[dict(name=b['name'], parent=names.index(b['parent']) if b['parent'] else -1, pivot=b['pivot'], kind='company' if b['name'] in rest.STAY.get(k, ()) else b['kind'], quads=len(b['quads']), pose=pose.get(b['name'], [0] * 6), **(dict(rest=calm[b['name']]) if b['name'] in calm else {}), **(dict(stow=rest.stow(b['name'], b['pivot'], np.array([q[i * 5:i * 5 + 3] for q in b['quads'] for i in range(4)], float))) if b['kind'] == 'held' and b['quads'] else {})) for b in m['bones']]), separators=(',', ':')).encode()
    open(folder(A + '/echo_models') + f'/{k}.bin', 'wb').write(struct.pack('>i', len(head)) + head + body)
json.dump(cast, open(folder(D + '/echoes') + '/cast.json', 'w'), ensure_ascii=False, indent=0); json.dump(lang, open(HERE + '/lang_people.json', 'w'), ensure_ascii=False, indent=0); print(len(cast), 'people,', len(done), 'with a figure')

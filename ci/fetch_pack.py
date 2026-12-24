"""Downloads the mods of ATM10A for testing: Modrinth by fingerprint, then CurseForge. Nothing is kept or republished."""
import json,sys,os,hashlib,urllib.request,urllib.parse,concurrent.futures as cf
out,want=sys.argv[1],(set(sys.argv[2].split(',')) if len(sys.argv)>2 else None); os.makedirs(out,exist_ok=True)
L=json.load(open(os.path.dirname(os.path.abspath(__file__))+'/pack-mods.json')); UA={'User-Agent':'teataijp/raft-time-ci'}
if want: L=[m for m in L if m['id'] in want]
def get(u,data=None,h={}): return urllib.request.urlopen(urllib.request.Request(u,data,{**UA,**h}),timeout=90).read()
r=json.loads(get('https://api.modrinth.com/v2/version_files',json.dumps({'hashes':[m['sha1'] for m in L if m['sha1']],'algorithm':'sha1'}).encode(),{'Content-Type':'application/json'}))
miss=[]
def one(m):
    p=out+'/'+m['jar']
    if os.path.exists(p): return 'cached'
    if m['sha1'] in r:
        f=next((f for f in r[m['sha1']]['files'] if f['hashes']['sha1']==m['sha1']),None)
        if f:
            b=get(f['url'])
            if hashlib.sha1(b).hexdigest()==m['sha1']: open(p,'wb').write(b); return 'modrinth'
    return None
with cf.ThreadPoolExecutor(16) as ex:
    for m,x in zip(L,ex.map(lambda m: one(m),L)):
        if not x: miss.append(m)
print('mods',len(L),'got',len(L)-len(miss),'missing',len(miss)); json.dump(miss,open(out+'/../missing.json','w'),indent=0)
for m in miss: print('  MISSING',m['jar'],m['id'])

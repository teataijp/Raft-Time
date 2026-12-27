"""Fetches the optional Echo Warrior mod for the test 'echoes', by the fingerprint of the release the project uses. Never committed or republished."""
import json,sys,hashlib,urllib.request
SHA='c275e4c76d0a69dc75fb38777ca498fd44b2507a'; get=lambda u: urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'mod-test-ci'}),timeout=60).read()
try:
    v=json.loads(get('https://api.modrinth.com/v2/version_file/'+SHA)); print('project',v['project_id'],'version',v['id'],v['version_number']); f=next(f for f in v['files'] if f['hashes']['sha1']==SHA); b=get(f['url']); assert hashlib.sha1(b).hexdigest()==SHA; open(sys.argv[1],'wb').write(b); print('fetched',f['filename'])
except Exception as e: print('Echo Warrior is not available to this machine:',e)

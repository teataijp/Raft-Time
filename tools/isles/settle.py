"""Pictures of settlements with real block shapes: stairs, slabs, doors, fences, beds, lanterns.
  settle.py sheet OUT.jpg [setting ...]     every house plan, outside and with the roof lifted
  settle.py village OUT.jpg setting seed [LIVED|ABANDONED|RUINED] [yaw= pitch= zoom= at=x,y,z w= h=]
  settle.py audit FROM TO LIVED|ABANDONED|RUINED [setting]   (the engine's support audit)
  settle.py check FROM TO [setting]         faults over many seeds, no pictures
Each block is drawn as N x N x N little cubes, so a fence is a fence. Needs the design kit's vox.so (STUDIO)."""
import os,sys,subprocess,struct,gzip,numpy as np
HERE=os.path.dirname(os.path.abspath(__file__));ROOT=os.path.dirname(os.path.dirname(HERE));TMP='/tmp/isles/'+os.path.basename(ROOT)+'/settle';sys.path.insert(0,os.environ.get('STUDIO','/home/claude/studio'))
import kit;from kit import _L,P,fl,Image,ImageDraw,FONT
B=ROOT+'/src/main/java/com/raftime/endlessocean/isles/'
C=dict(glass_pane='cfe3e8',glass_blue='9cc8ec',stone='7f7f7f',cobblestone='7a7a7a',mossy_cobblestone='6c7a5a',stone_bricks='7b7b7b',mossy_stone_bricks='6f785f',cracked_stone_bricks='747474',andesite='888a88',granite='956755',polished_granite='9a6a58',diorite='bdbdbe',polished_diorite='c1c2c4',tuff='6c6d66',tuff_bricks='62665d',tuff_brick='62665d',polished_tuff='626761',polished_andesite='848786',calcite='dfe0dc',basalt='49484d',smooth_basalt='48484e',polished_basalt='58585b',blackstone='2a2329',polished_blackstone='35303a',polished_blackstone_bricks='302b32',polished_blackstone_brick='302b32',cracked_polished_blackstone_bricks='2c272d',cobbled_deepslate='4d4d51',deepslate='505052',deepslate_bricks='474748',deepslate_tiles='373738',deepslate_tile='373738',bricks='976253',brick='976253',mud_bricks='89684f',mud_brick='89684f',packed_mud='8e6b50',mud='3c393d',muddy_mangrove_roots='463b2d',mangrove_roots='4c3c27',sand='dbcfa3',red_sand='be6621',sandstone='d8cb9b',smooth_sandstone='dfd6aa',cut_sandstone='dacea0',chiseled_sandstone='d8ca9b',red_sandstone='ba631d',smooth_red_sandstone='b56120',gravel='837f7e',dirt='866043',grass_block='6f9a48',moss_block='596d2d',moss_carpet='596d2d',snow_block='f9fefe',podzol='5b3f18',terracotta='985e43',white_terracotta='d1b2a1',orange_terracotta='a15325',yellow_terracotta='ba8523',cyan_terracotta='565b5b',light_blue_terracotta='716d8a',blue_terracotta='4a3b5b',ice='91b7fd',packed_ice='8db4fa',blue_ice='74a7fd',glass='c8dce0',water='3f76e4',clay='a0a6b3',
 oak='a2834f',spruce='73553a',dark_oak='432b14',jungle='a07351',birch='c0af79',acacia='a85a32',mangrove='763631',bamboo='c1ad50',bamboo_mosaic='beaa4e',
 oak_log='6d5533',spruce_log='3b2511',jungle_log='554419',mangrove_log='54432a',stripped_oak_log='b19056',stripped_spruce_log='745a34',stripped_spruce_wood='745a34',stripped_jungle_log='ab8554',stripped_mangrove_log='773630',stripped_acacia_log='af5c3b',cut_copper='bf6b51',weathered_cut_copper='6d9170',oxidized_cut_copper='509a7e',copper='c06c50',
 barrel='876540',chest='a27326',bookshelf='77603e',crafting_table='7b5836',furnace='6e6e6e',blast_furnace='525052',smoker='575248',stonecutter='7c7672',loom='947557',fletching_table='c5b485',cartography_table='6a573f',smithing_table='3a3c4c',lectern='ae8a50',composter='724722',grindstone='8d8d8d',brewing_stand='7c6751',water_cauldron='4a5a8a',cauldron='4a494a',port_bench='a8864e',anvil='484848',decorated_pot='8f4a35',hay_block='a88b0c',beehive='b48d57',bee_nest='caa04c',honeycomb_block='e5941d',scaffolding='aa844b',campfire='d98b30',lantern='ffc45c',candle='f0dca0',chain='3e4453',ladder='7d6237',iron_bars='888b88',bell='fdeb6e',cobweb='e4e9ea',melon='6f9120',pumpkin='c67618',cactus='577f2c',sea_lantern='c4d8d0',amethyst_block='8662bf',amethyst_cluster='a47fd2',raw_iron_block='a6886b',raw_copper_block='9a694f',coal_block='101010',prismarine='63a097',sea_pickle='5a6128',farmland='51331a',iron_block='dcdcdc')
DYE=dict(white='e9ecec',orange='f07613',magenta='bd44b3',light_blue='3aafd9',yellow='f8c527',lime='70b919',pink='ed8dac',gray='3e4447',light_gray='8e8e86',cyan='158991',purple='792aac',blue='35399d',brown='724728',green='546d1b',red='a12722',black='141519')
names=[];cols=[];kinds=[];cid={}
def colour(h,k=1,sh=1.):
    key=(h,k,round(sh,2))
    if key not in cid: cid[key]=len(cols);cols.append([min(1,int(h[i:i+2],16)/255*sh) for i in(0,2,4)]);kinds.append(k)
    return cid[key]
colour('000000',0)
EXTRA=dict(coarse_dirt='77553b',farmland='6b4a2e',wheat='d8b84a',potatoes='6f9a3a',carrots='5f9a34',beetroots='6f7a34',melon_stem='7fa23c',flower_pot='7c4435',lightning_rod='c08a4a',sweet_berry_bush='4f7a3a',dead_bush='8a6a3a',large_amethyst_bud='a47ad8',allium='b684d8',blue_orchid='4ab0e0',cut_red_sandstone='bd6a24',podzol='6a4a24')
def base(n):
    n=n.split(':')[-1]
    if n in EXTRA: return EXTRA[n]
    if n in C:return C[n]
    n=n.replace('waxed_','').replace('exposed_','')
    if n in C:return C[n]
    for s in('_planks','_stairs','_slab','_fence_gate','_fence','_wall','_trapdoor','_door','_block','_log','_wood'):
        if n.endswith(s):
            m=n[:-len(s)]
            if m in C:return C[m]
            if m+'s' in C:return C[m+'s']
    for d in sorted(DYE,key=len,reverse=True):
        if n.startswith(d+'_'):return DYE[d]
    if n.startswith('potted_') or any(w in n for w in('fern','propagule','sapling','bluet','azalea')):return '5a8a34'
    if n in('autumn_leaves','leaves_autumn'):return 'ce6c26'
    if n in('golden_leaves','leaves_gold'):return 'deac34'
    if n in('grass_lush','leaves') or 'leaves' in n:return '4a7a2a'
    print('no colour for',n);return 'ff00ff'
def props(s):
    if '[' not in s:return s.split(':')[-1],{}
    n,p=s[:-1].split('[');return n.split(':')[-1],dict(q.split('=') for q in p.split(','))
ROT=dict(south=0,west=1,north=2,east=3)
def shape(s,N):
    "little cubes [z,x,y] of one block, as colour numbers; built facing south, then turned"
    n,p=props(s);a=np.zeros((N,N,N),np.uint8);h=base(n) if n not in('air',) else None;q=N//2;t=max(1,round(N*3/16));m0,m1=N//2-max(1,N//8),N//2+max(1,N//8)
    if n=='air':return a
    k=2 if n=='water' else 3 if n in('lantern','sea_lantern','campfire','shroomlight') else 1;c=colour(h,k);turn=ROT.get(p.get('facing'),0)
    if n=='water':a[:]=c;return a
    if n.endswith('_stairs'):
        top=p.get('half')=='top';a[:,:,(slice(q,N) if top else slice(0,q))]=c;o=slice(0,q) if top else slice(q,N);sh=p.get('shape','straight') # facing = high side; south = +z
        if sh=='straight':a[q:,:,o]=c
        elif sh=='outer_left':a[q:,q:,o]=c
        elif sh=='outer_right':a[q:,:q,o]=c
        elif sh=='inner_left':a[q:,:,o]=c;a[:,q:,o]=c
        else:a[q:,:,o]=c;a[:,:q,o]=c
    elif n.endswith('_slab'):ty=p.get('type','bottom');a[:,:,slice(0,N) if ty=='double' else slice(q,N) if ty=='top' else slice(0,q)]=c
    elif n.endswith('_trapdoor'):
        if p.get('open')=='true':a[:t,:,:]=c
        else:a[:,:,(slice(N-t,N) if p.get('half')=='top' else slice(0,t))]=c
    elif n.endswith('_door'):
        a[:t,:,:]=c # facing south: shut against the north side
        if p.get('half')=='upper':a[:t,N//4:N-N//4,q:N-1]=colour(h,1,1.35)
    elif n.endswith('_fence') or n.endswith('_wall') or n.endswith('_pane') or n=='iron_bars':
        w=n.endswith('_wall');f=n.endswith('_fence');r=max(1,N//8) if f else N//4 if w else max(1,N//16)
        if n.endswith('pane'):c=colour(h if n!='glass_pane' else 'cfe3e8',1,1.1)
        def arm(d,lo,hi,z):
            b=np.zeros((N,N,N),bool);g=max(1,N//16) if f else max(1,N*3//16) if w else z;b[:q,q-g:q+g,lo:hi]=1;return {'north':b,'east':np.rot90(b,-1,(0,1)),'south':np.rot90(b,2,(0,1)),'west':np.rot90(b,1,(0,1))}[d]
        if not w or p.get('up','true')=='true':a[q-r:q+r,q-r:q+r,:]=c
        for d in('north','east','south','west'):
            v=p.get(d,'false')
            if v in('true','low','tall'):
                if f:a[arm(d,N*6//16,N*9//16,1)]=c;a[arm(d,N*12//16,N*15//16,1)]=c
                elif w:a[arm(d,0,N if v=='tall' else N*14//16,1)]=c
                else:a[arm(d,0,N,max(1,N//16))]=c
        return a
    elif n.endswith('_bed'):
        a[:,:,q//2:q+1]=c;a[:2,:2,:2]=colour(C['oak']);a[:2,-2:,:2]=colour(C['oak'])
        if p['part']=='head':a[N//2:,1:N-1,q+1 if q+1<N else q]=colour('f0f0f0')
    elif n.endswith('carpet') or n=='snow':a[:,:,:max(1,N//16)]=c
    elif n in('lantern','soul_lantern'):
        g=max(1,N*3//16);a[q-g:q+g,q-g:q+g,(slice(1,1+N*7//16))]=c
        if p.get('hanging')=='true':a[q-1:q+1,q-1:q+1,q:]=colour(C['chain'])
    elif n=='chain':
        ax=p.get('axis','y');i=[slice(q-1,q+1)]*3;i[dict(z=0,x=1,y=2)[ax]]=slice(0,N);a[tuple(i)]=c
    elif n=='ladder':a[:t,:,:][:,::2,:]=c;a[:t,:,::3]=c
    elif n.startswith('potted_') or n=='flower_pot':a[q-1:q+1,q-1:q+1,:q-1]=colour('7c4535');a[q-1:q+1,q-1:q+1,q-1:N-1]=c;a[q-2:q+2,q-2:q+2,q:N-2][::2,::2]=c
    elif n in('candle','sea_pickle','amethyst_cluster','bell','brewing_stand'):a[q-1:q+1,q-1:q+1,:N-1]=c;a[q-2:q+2,q-2:q+2,:q]=c
    elif n in('chest','barrel','decorated_pot') and n!='barrel':a[1:-1,1:-1,:N*14//16]=c;a[-1,q-1:q+1,q:q+2]=colour('d8d8d8')
    elif n=='cobweb':a[::3,::3,::2]=c;a[1::3,1::3,1::2]=c
    elif n=='campfire':a[:,:,:N//4]=colour(C['spruce_log']);a[2:-2,2:-2,N//4:q+1]=c
    elif n in('cauldron','water_cauldron','composter'):
        a[:,:,1:]=colour('4a494a' if 'cauldron' in n else C['composter']);a[1:-1,1:-1,N//4:]=0
        a[1:-1,1:-1,N//4:N*13//16]=colour('3f66b4' if n=='water_cauldron' else '4a494a' if n=='cauldron' else '5a4020')
    elif n in('lectern','stonecutter','grindstone','anvil','port_bench'):a[:,:,:N*9//16]=c;a[2:-2,2:-2,N*9//16:N*13//16]=colour(h,1,1.25)
    elif n=='scaffolding':a[:,:,-1]=c;a[::N-1,::N-1,:]=c
    elif n=='farmland':a[:,:,:N-1]=c
    else:
        a[:]=c
        if n in('bookshelf','furnace','blast_furnace','smoker','loom','barrel','beehive','bee_nest','fletching_table','cartography_table','smithing_table','crafting_table'):
            f=np.zeros((N,N),bool);f[1:-1,1:-1]=1;a[-1][f]=colour(h,1,.72)
            if n in('furnace','blast_furnace','smoker'):a[-1,2:-2,1:N//2]=colour('ff9a30' if p.get('lit')=='true' else '222222',3 if p.get('lit')=='true' else 1)
        elif n.endswith('_log'):
            ax=p.get('axis','y');e=colour(h,1,.86);i=dict(y=1,x=2,z=1)[ax]
            if ax=='y':a[:,::3,:]=e;a[::3,:,:]=e
            elif ax=='x':a[:,:,::3]=e
            else:a[:,:,::3]=e
        elif any(w in n for w in('bricks','tiles','planks','cobble','mosaic','calcite')) or n in('spruce','bricks'):
            e=colour(h,1,.90);a[:,:,q-1:q]=e if 'plank' in n or 'brick' in n or 'tile' in n else c
    return np.rot90(a,-turn,(0,1)) if turn else a
def load(fn):
    b=gzip.open(fn).read();nx,nz,ny,sea,k=struct.unpack('>5i',b[:20]);pal=b[20:20+k].decode().split('\n');v=np.frombuffer(b,'>i2',nx*nz*ny,20+k).reshape(nz,nx,ny).astype(np.int32);return v,pal,sea
def fine(v,pal,N,jit=True):
    T=np.stack([shape(s,N) for s in pal]);nz,nx,ny=v.shape;o=np.zeros((nz*N,nx*N,ny*N),np.uint8)
    for z in range(nz):o[z*N:z*N+N]=T[v[z]].transpose(2,0,3,1,4).reshape(N,nx*N,ny*N)
    return o
def shot(o,sea,W,H,yaw=30,pitch=32,zoom=1.,at=(.5,.4,.5),ss=2,N=8,night=False):
    nz,nx,ny=o.shape;y,p=np.radians(yaw+180),np.radians(pitch);c,q=np.cos(y),np.sin(y);su=(.62,.74,.42);sw=np.array([su[0]*c+su[2]*q,su[1],su[0]*q-su[2]*c],np.float32);sw/=np.linalg.norm(sw);out=np.empty((H*ss,W*ss,3),np.uint8);f=W*ss/((nx+nz)*.61)*zoom
    PAL=np.array(cols,np.float32);K=np.array(kinds,np.uint8);PAL=np.vstack([PAL,np.zeros((256-len(PAL),3),np.float32)]);K=np.append(K,np.zeros(256-len(K),np.uint8));k=[np.array(e,np.float32) for e in((.055,.20,.36),(.20,.55,.60),(1.12,1.03,.90),(.52,.58,.68))];o=np.ascontiguousarray(o)
    _L.render(nx,ny,nz,max(1,sea),P(o),P(PAL),P(K),P(out),W*ss,H*ss,fl(y),fl(p),fl(at[0]*nx),fl(at[1]*ny),fl(at[2]*nz),fl(f),P(sw),P(k[0]),P(k[1]),P(k[2]),P(k[3]),fl(4.6*N),0);return Image.fromarray(out[:,::-1]).resize((W,H),Image.BOX)
def run(*a):
    c=TMP+'/classes';os.makedirs(c,exist_ok=True);src=[B+d+'/'+f for d in('build','design','design2') for f in os.listdir(B+d) if f.endswith('.java')]+[HERE+'/SettleDump.java'];env={k:v for k,v in os.environ.items() if k not in('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS')}
    subprocess.run(['javac','-nowarn','-d',c]+src,check=True,env=env);subprocess.run(['nice','java','-Xmx3g','-cp',c,'com.raftime.endlessocean.isles.design2.SettleDump']+list(map(str,a)),check=True,env=env)
def text(im,t,xy=(6,4),s=14):
    d=ImageDraw.Draw(im);w=d.textlength(t,font=FONT(s));d.rectangle((xy[0]-4,xy[1]-2,xy[0]+w+4,xy[1]+s+4),fill=(12,20,30));d.text(xy,t,font=FONT(s),fill=(245,245,240));return im
def house(fn,W=250,H=200,N=8):
    v,pal,sea=load(fn);y0=int(fn.split('.')[-2]);o=fine(v,pal,N);nz,nx,ny=v.shape;top=max(np.nonzero(~np.isin(v,[i for i,s in enumerate(pal) if s=='air']).all((0,1)))[0]);lo=sea+y0-4;d=o[N:-N,N:-N,lo*N:(top+2)*N];m=max(nx,nz)-2;hh=top+2-lo;s=1/(.62*(1+nz/nx)) if 0 else 1.
    a=shot(d,1,W,H,28,28,.80*min(1.,m*.95/hh),(.5,.44,.5),N=N);b=shot(o[2*N:-2*N,2*N:-2*N,(sea+y0-1)*N:(sea+y0+2)*N],1,W,H,0,80,min(.95,.95*(nx+nz-8)*.61*H/W/((nz-4)*1.04)*1.0),(.5,.3,.5),N=N);return a,b
if __name__=='__main__':
    m,args=sys.argv[1],sys.argv[2:]
    if m in('check','audit'):run(m,*args)
    elif m=='sheet':
        ks=args[1:] or ['temperate','tropical','mangrove','glacial','volcanic','desert','highland','crystal'];rows=[]
        for k in ks:
            d=TMP+'/plans/'+k;subprocess.run(['rm','-rf',d]);run('plans',k,3,'LIVED',d);order=['home','work','stall','store','hall'];fs=sorted(os.listdir(d),key=lambda f:(order.index(f.split('.')[1]),f));cells=[]
            for f in fs:
                a,b=house(d+'/'+f);im=Image.new('RGB',(250,402),(24,32,42));im.paste(a,(0,0));im.paste(b,(0,202));cells.append(text(im,f.split('.')[2].replace('_',' ')+' ('+f.split('.')[1]+')'))
            row=Image.new('RGB',(252*12+4,430),(24,32,42));[row.paste(c,(2+252*i,26)) for i,c in enumerate(cells)];text(row,k,(8,3),17);rows.append(row);print(k,len(cells),flush=True)
        S=Image.new('RGB',(rows[0].width,sum(r.height for r in rows)));y=0
        for r in rows:S.paste(r,(0,y));y+=r.height
        S.save(args[0],quality=88)
    else:
        out,k,seed=args[:3];wear=next((a for a in args if a in('LIVED','ABANDONED','RUINED')),'LIVED');o=dict(a.split('=') for a in args[3:] if '=' in a);fn=f'{TMP}/{k}_{seed}_{wear}.gz';run('village',k,seed,wear,fn);v,pal,sea=load(fn);N=int(o.get('n',6));g=fine(v,pal,N);at=tuple(map(float,o['at'].split(','))) if 'at' in o else (.5,.25,.46)
        im=shot(g,sea*N,int(o.get('w',1500)),int(o.get('h',950)),float(o.get('yaw',25)),float(o.get('pitch',38)),float(o.get('zoom',1.35)),at,N=N);text(im,f'{k} {seed} {wear.lower()}',s=18);im.save(out,quality=90)

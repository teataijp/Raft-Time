#!/usr/bin/env python3
"""Look at an island with a real camera and exact block shapes (stairs, slabs, trapdoors, chains, fences, lanterns).
  look.py island.vol out.png eye=x,y,z yaw=30 pitch=-5 [fov=70] [size=1200x760] [sun=135,40] [fog=1500] [wild=0]
eye in island coordinates (centred x and z, y above the sea). yaw 0 looks north, 90 east; pitch below 0 looks down.
  target=x,y,z dist=120 instead of eye: stands that far from the target, at that yaw and pitch, looking at it.
As a module:
  V = make(v, sea, tag=None, exact={index: "minecraft:oak_stairs[facing=east]"}, looks={"log": "minecraft:mangrove_wood"})
      v is uint8 [z, x, y] of material ids, index = (z * nx + x) * ny + y. V = load(file) does it from a .vol file.
  shot(V, eye=(x, y, z), yaw=.., pitch=..) or shot(V, target=.., dist=..) gives a PIL picture.
Blocks it does not know are printed and drawn in magenta, so typos show."""
import os,sys,struct,gzip,re,ctypes,subprocess,numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,os.environ.get('STUDIO','/home/claude/studio'));sys.path.insert(0,HERE)
from preview import NAMES,PAL,KIND
def lib():
    so='/tmp/isles/look_%d.so'%int(os.path.getmtime(HERE+'/look.c'));os.makedirs('/tmp/isles',exist_ok=True)
    if not os.path.exists(so): t=so+str(os.getpid());subprocess.run(['gcc','-O3','-ffast-math','-march=native','-fopenmp','-shared','-fPIC',HERE+'/look.c','-o',t,'-lm'],check=True);os.replace(t,so)
    return ctypes.CDLL(so)
L=lib()
C=dict(stone='80807e',cobblestone='7a7a78',mossy_cobblestone='6c7a5c',stone_brick='7e7c7a',stone_bricks='7e7c7a',mossy_stone_brick='6a7a5e',mossy_stone_bricks='6a7a5e',cracked_stone_bricks='767472',chiseled_stone_bricks='7a7876',smooth_stone='a0a0a0',andesite='8a8c8a',polished_andesite='868a8a',diorite='bcbcbc',polished_diorite='c4c6c6',granite='986a56',polished_granite='9a6c5a',tuff='6c6e66',polished_tuff='646a64',tuff_brick='646a62',tuff_bricks='646a62',calcite='e0e2dc',
 deepslate='4e4e54',cobbled_deepslate='4e4e52',polished_deepslate='4a4a4c',deepslate_brick='48484a',deepslate_bricks='48484a',deepslate_tile='38383a',deepslate_tiles='38383a',chiseled_deepslate='38383a',blackstone='2c2630',polished_blackstone='36323a',polished_blackstone_brick='322e36',polished_blackstone_bricks='322e36',basalt='505058',smooth_basalt='48484e',polished_basalt='5a5a5e',
 sandstone='d8c894',smooth_sandstone='dcd0a0',cut_sandstone='d8cc9c',red_sandstone='b8621e',brick='965a4a',bricks='965a4a',mud_brick='8a6a50',mud_bricks='8a6a50',packed_mud='8e6a50',mud='3c383c',muddy_mangrove_roots='463a30',mangrove_roots='4a3a28',prismarine='62a696',prismarine_brick='62ac9e',prismarine_bricks='62ac9e',dark_prismarine='345c4e',quartz='ece6de',smooth_quartz='ece6de',quartz_block='ece6de',quartz_pillar='ece6de',quartz_bricks='ece6de',
 oak='a68450',spruce='745630',birch='c4b47c',jungle='a27452',acacia='aa5c34',dark_oak='442c16',mangrove='763630',cherry='e2b2ac',bamboo='c2ae52',bamboo_mosaic='bca84e',crimson='66304a',warped='2c6a68',oak_log='6c5432',spruce_log='3c2812',birch_log='d6d4ce',jungle_log='584620',acacia_log='68625a',dark_oak_log='3c2e1a',mangrove_log='543a2a',cherry_log='38202a',oak_wood='6c5432',spruce_wood='3c2812',mangrove_wood='564234',jungle_wood='584620',dark_oak_wood='3c2e1a',cherry_wood='38202a',birch_wood='d6d4ce',
 stripped_oak_log='b29058',stripped_spruce_log='745a34',stripped_birch_log='c6b278',stripped_jungle_log='ac8456',stripped_dark_oak_log='4a3a24',stripped_mangrove_log='783830',stripped_cherry_log='d8929a',stripped_oak_wood='b29058',stripped_spruce_wood='745a34',stripped_cherry_wood='d8929a',stripped_mangrove_wood='783830',stripped_dark_oak_wood='4a3a24',stripped_jungle_wood='ac8456',bamboo_block='8a9a3a',stripped_bamboo_block='c2ae52',
 oak_leaves='3e7a2a',spruce_leaves='2c5436',birch_leaves='6a9438',jungle_leaves='2c861e',mangrove_leaves='4a8a28',cherry_leaves='f0acca',azalea_leaves='5a742c',flowering_azalea_leaves='7a7050',moss='5c742e',moss_block='5c742e',grass_block='6ea046',dirt='866042',coarse_dirt='775539',rooted_dirt='90684c',podzol='70522a',mycelium='76686e',gravel='86807e',sand='e2d4a0',clay='a0a6b4',farmland='54340e',dirt_path='9c824a',
 lantern='ffbe60',soul_lantern='56e0e8',torch='ffc85c',wall_torch='ffc85c',campfire='ffa040',soul_campfire='56e0e8',sea_lantern='bee8e0',glowstone='ffd682',shroomlight='fa9c4e',ochre_froglight='fae8b0',verdant_froglight='d8f0d0',pearlescent_froglight='f0e0ec',candle='f0d8a0',jack_o_lantern='e08a20',glow_lichen='708478',redstone_lamp='d0a070',lava='ff7e18',magma_block='d65c18',
 iron='dedede',iron_block='dedede',iron_bars='8a8c8a',iron_trapdoor='c8c8c8',chain='383c46',gold_block='fad240',copper_block='c06c50',cut_copper='c06c50',exposed_cut_copper='a07c68',weathered_cut_copper='6c986e',oxidized_cut_copper='50a288',copper='c06c50',exposed_copper='a27e6a',weathered_copper='6c996e',oxidized_copper='52a284',lightning_rod='c06c50',amethyst_block='8661bf',lapis_block='1e438c',bone_block='e4e0cc',
 glass='c8e4ec',glass_pane='c8e4ec',tinted_glass='2c262c',bookshelf='745630',chiseled_bookshelf='a68450',crafting_table='77492a',barrel='86643a',chest='a27a2a',composter='704722',lectern='a68450',cartography_table='6a5a4a',fletching_table='c4b47c',smithing_table='38393a',loom='8e775c',stonecutter='7a7a78',grindstone='8a8a8a',furnace='6e6e6e',blast_furnace='5a5a60',smoker='645a46',cauldron='4a4a4c',water_cauldron='4a4a4c',brewing_stand='7a6a50',beehive='b49050',bee_nest='caa050',bell='fad240',anvil='484848',flower_pot='7c4434',
 hay_block='a68c0c',dried_kelp_block='32382a',target='e2aa9c',melon='72921e',pumpkin='c87818',honeycomb_block='e5941d',slime_block='6fc05c',scaffolding='c8a45c',snow='f2f7fa',snow_block='f2f7fa',packed_ice='8cb2f4',blue_ice='70a4fa',ice='a0c0f8',terracotta='985e44',water='2864aa',cobweb='e0e0e0',end_rod='f0e8e0',decorated_pot='9a5a40',bubble_column='2864aa',ladder='a08050',vine='3a6e24',lily_pad='20803c',string='e0e0e0',tripwire_hook='808080',
 short_grass='6ea046',tall_grass='6ea046',fern='5a8a3e',large_fern='5a8a3e',poppy='d03020',dandelion='f0d020',azure_bluet='d8e0d0',oxeye_daisy='e0e0d0',cornflower='4a6ae0',blue_orchid='30a8f0',lilac='b090c0',peony='e0a0d0',pink_petals='f0b0d0',azalea='6a8a30',flowering_azalea='a08060',big_dripleaf='6a9030',small_dripleaf='6a9030',moss_carpet='5c742e',hanging_roots='a07860',spore_blossom='d870b0',brown_mushroom='9a7452',red_mushroom='d03028',sugar_cane='8cbc58',seagrass='3a7a20',tall_seagrass='3a7a20',kelp='42762c',kelp_plant='42762c',cave_vines='6a8030',cave_vines_plant='6a8030',mangrove_propagule='5a9a40',wheat='caa840',carrots='4a8a28',potatoes='4a8a28',beetroots='6a7a28',sweet_berry_bush='3a5a30',dead_bush='90642c')
DYE=dict(white='eaecec',orange='f07613',magenta='bd44b3',light_blue='3aafd9',yellow='f8c627',lime='70b919',pink='ed8dac',gray='3e4447',light_gray='8e8e86',cyan='158991',purple='792aac',blue='35399d',brown='724728',green='546d1b',red='a12722',black='141519')
CROSS=set('short_grass tall_grass fern large_fern poppy dandelion azure_bluet oxeye_daisy cornflower blue_orchid lilac peony small_dripleaf hanging_roots brown_mushroom red_mushroom sugar_cane seagrass tall_seagrass kelp kelp_plant cave_vines cave_vines_plant mangrove_propagule wheat carrots potatoes beetroots sweet_berry_bush dead_bush'.split())
GLOW=set('sea_lantern glowstone shroomlight ochre_froglight verdant_froglight pearlescent_froglight jack_o_lantern lava magma_block'.split())
hexc=lambda h:[int(h[i:i+2],16)/255 for i in(0,2,4)];BAD=set()
SUF=['_stairs','_slab','_trapdoor','_fence_gate','_fence','_wall_hanging_sign','_hanging_sign','_wall_sign','_sign','_wall','_door','_button','_pressure_plate','_planks','_pillar','_block']
def color(n):
    if n in C:return hexc(C[n])
    n=re.sub('^(waxed_|infested_|potted_)','',n)
    if n in C:return hexc(C[n])
    for d in sorted(DYE,key=len,reverse=True):
        if n.startswith(d+'_'):
            c=np.array(hexc(DYE[d]));return list(c*.6+np.array([.60,.38,.28])*.4 if 'terracotta' in n else c)
    for s in SUF:
        if n.endswith(s):
            b=n[:-len(s)]
            if b in C:return hexc(C[b])
            if b+'s' in C:return hexc(C[b+'s'])
    BAD.add(n);return [1,0,1]
OP=dict(north='south',south='north',east='west',west='east');CW=dict(north='east',east='south',south='west',west='north')
def side(f,t,y0=0,y1=16): return dict(north=(0,y0,0,16,y1,t),south=(0,y0,16-t,16,y1,16),west=(0,y0,0,t,y1,16),east=(16-t,y0,0,16,y1,16))[f]
def quad(a,b,y0,y1):
    x0,z0,x1,z1=0,0,16,16
    for f in(a,b):
        if f=='north':z1=8
        if f=='south':z0=8
        if f=='west':x1=8
        if f=='east':x0=8
    return (x0,y0,z0,x1,y1,z1)
def arms(p,w,y0,y1):
    a,b=8-w,8+w;return [q for f,q in(('north',(a,y0,0,b,y1,8)),('south',(a,y0,8,b,y1,16)),('west',(0,y0,a,8,y1,b)),('east',(8,y0,a,16,y1,b))) if p.get(f) in('true','low','tall')]
def shape(state):
    "boxes as x0 y0 z0 x1 y1 z1 r g b cut, and the kind"
    m=re.match(r'(?:(\w+):)?(\w+)(?:\[(.*)\])?$',state);n=m[2];p=dict(x.split('=') for x in m[3].split(',')) if m[3] else {};c=color(n);f=p.get('facing','north');k=1;cut=0;B=None;X=[]
    if n.endswith('_stairs'):
        top=p.get('half')=='top';y0,y1=(8,16) if top else (0,8);z0,z1=(0,8) if top else (8,16);B=[(0,y0,0,16,y1,16)];s=p.get('shape','straight');l=OP[CW[f]];r=CW[f]
        B+=[quad(f,f,z0,z1)] if s=='straight' else [quad(f,l if 'left' in s else r,z0,z1)] if s[:5]=='outer' else [quad(f,f,z0,z1),quad(OP[f],l if 'left' in s else r,z0,z1)]
    elif n.endswith('_slab'): t=p.get('type','bottom');B=[(0,0,0,16,8,16)] if t=='bottom' else [(0,8,0,16,16,16)] if t=='top' else [(0,0,0,16,16,16)]
    elif n.endswith('_trapdoor'): B=[side(OP[f],3)] if p.get('open')=='true' else [(0,13,0,16,16,16)] if p.get('half')=='top' else [(0,0,0,16,3,16)]
    elif n.endswith('_fence'): B=[(6,0,6,10,16,10)]+arms(p,1,6,9)+arms(p,1,12,15)
    elif n.endswith('_fence_gate'): B=[(7,5,0,9,15,16)] if f in('east','west') else [(0,5,7,16,15,9)]
    elif n.endswith('_wall'): B=([(4,0,4,12,16,12)] if p.get('up','true')=='true' else [])+arms(p,3,0,14)
    elif n.endswith('_door'):
        g=f
        if p.get('open')=='true': g=CW[f] if p.get('hinge','left')=='left' else OP[CW[f]]
        B=[side(OP[g],3)]
    elif n=='iron_bars' or n.endswith('pane'): B=[(7,0,7,9,16,9)]+arms(p,1,0,16);cut=.35 if n=='iron_bars' else .6
    elif n=='chain': a=p.get('axis','y');B=[(6.5,0,6.5,9.5,16,9.5)] if a=='y' else [(0,6.5,6.5,16,9.5,9.5)] if a=='x' else [(6.5,6.5,0,9.5,9.5,16)];cut=.2
    elif n in('lantern','soul_lantern'): h=p.get('hanging')=='true';y=1 if h else 0;B=[(5,y,5,11,y+7,11),(6,y+7,6,10,y+9,10)]+([(7,y+9,7,9,16,9)] if h else []);k=3
    elif n=='ladder': B=[side(OP[f],1.5)];cut=.35
    elif n=='torch': B=[(7,0,7,9,10,9)];k=3
    elif n=='wall_torch': B=[dict(south=(7,3,0,9,13,5),north=(7,3,11,9,13,16),east=(0,3,7,5,13,9),west=(11,3,7,16,13,9))[f]];k=3
    elif n.endswith('campfire'): B=[(0,0,1,16,4,5),(0,0,11,16,4,15),(1,3,0,5,7,16),(11,3,0,15,7,16)]+([(5,4,5,11,14,11)] if p.get('lit','true')=='true' else []);k=3
    elif n.endswith('carpet') or n=='pink_petals': B=[(0,0,0,16,1,16)]
    elif n=='lily_pad': B=[(1,0,1,15,1.5,15)]
    elif n.endswith('_bed'): B=[(0,3,0,16,9,16)]
    elif n in('chest','trapped_chest','ender_chest'): B=[(1,0,1,15,14,15)]
    elif n.endswith('_button'): fc=p.get('face','wall');B=[(5,0,6,11,2,10)] if fc=='floor' else [(5,14,6,11,16,10)] if fc=='ceiling' else [dict(south=(5,6,0,11,10,2),north=(5,6,14,11,10,16),east=(0,6,5,2,10,11),west=(14,6,5,16,10,11))[f]]
    elif n.endswith('pressure_plate'): B=[(1,0,1,15,1,15)]
    elif n.endswith('hanging_sign'): e=f in('east','west');B=[(7,0,1,9,10,15),(6,14,0,10,16,16)] if e else [(1,0,7,15,10,9),(0,14,6,16,16,10)]
    elif n.endswith('wall_sign'): B=[side(OP[f],2,4,12)]
    elif n.endswith('wall_banner'): B=[side(OP[f],2)]
    elif n.endswith('_sign'): B=[(0,9,7,16,16,9),(7,0,7,9,9,9)]
    elif n.endswith('_banner'): B=[(7,0,7,9,16,9),(2,4,6,14,16,7)]
    elif n=='scaffolding': B=[(0,14,0,16,16,16),(0,0,0,2,14,2),(14,0,0,16,14,2),(0,0,14,2,14,16),(14,0,14,16,14,16)]
    elif n in('composter','cauldron','water_cauldron'): B=[(0,0,0,16,3,16),(0,3,0,2,16,16),(14,3,0,16,16,16),(2,3,0,14,16,2),(2,3,14,14,16,16)];X=[((2,12,2,14,13,14),hexc('2864aa' if 'water' in n else '3a2a1a'))] if n!='cauldron' else []
    elif n=='lectern': B=[(0,0,0,16,2,16),(4,2,4,12,13,12),(1,12,2,15,16,14)]
    elif n.endswith('anvil'): B=[(2,0,2,14,4,14),(4,4,5,12,10,11),(0,10,3,16,16,13)]
    elif n=='bell': B=[(4,4,4,12,13,12),(5,13,5,11,16,11)]
    elif n=='brewing_stand': B=[(1,0,1,15,2,15),(7,2,7,9,14,9)]
    elif n=='grindstone': B=[(4,4,2,12,16,14),(2,0,6,4,13,10),(12,0,6,14,13,10)]
    elif n=='stonecutter': B=[(0,0,0,16,9,16),(1,9,7,15,16,9)]
    elif n=='decorated_pot': B=[(1,0,1,15,16,15)]
    elif n=='flower_pot' or n.startswith('potted_'): B=[(5,0,5,11,6,11)];c=hexc(C['flower_pot']);X=[((6,6,6,10,14,10),hexc('3e7a2a'))] if n!='flower_pot' else []
    elif n.endswith('candle'): B=[(7,0,7,9,7,9)];k=3
    elif n in('lightning_rod','end_rod'): a=p.get('facing','up');B=[(7,0,7,9,12,9),(6,12,6,10,16,10)] if a in('up','down') else [(0,7,7,16,9,9)] if a in('east','west') else [(7,7,0,9,9,16)]
    elif n=='vine': B=[side(g,1) for g in OP if p.get(g)=='true'] or [side('north',1)];cut=.35;k=4
    elif n in('cobweb','string'): B=[(7,0,0,9,16,16),(0,0,7,16,16,9)];cut=.7
    elif n in CROSS: h=8 if n in('brown_mushroom','red_mushroom') else 13;B=[(7,0,1,9,h,15),(1,0,7,15,h,9)];cut=.5;k=4
    elif n in('azalea','flowering_azalea'): B=[(0,8,0,16,16,16),(6,0,6,10,8,10)];cut=.2;k=4
    elif n=='big_dripleaf': B=[(0,11,0,16,13,16),(7,0,7,9,11,9)]
    elif n=='snow': B=[(0,0,0,16,2*int(p.get('layers','1')),16)]
    elif n in('farmland','dirt_path'): B=[(0,0,0,16,15,16)]
    elif n.endswith('leaves'): cut=.18;k=4
    elif n=='mangrove_roots': cut=.45;k=4
    elif 'glass' in n: cut=.6
    elif n=='water': k=2
    else: k=3 if n in GLOW or n=='redstone_lamp' and p.get('lit')=='true' else 5
    if B is None: B=[(0,0,0,16,16,16)]
    return [[*(v/16 for v in b),*c,cut] for b in B]+[[*(v/16 for v in b),*cc,0] for b,cc in X],k
MATS_AS=dict(lantern='lantern',soul_fire='soul_lantern',torch='torch',vine='vine[north=true]',flowers='poppy',wheat='short_grass',chest='chest',path='dirt_path',kelp='kelp_plant')
class Vol: pass
def make(v,sea,tag=None,exact=None,looks=None,wild=True,anchors=()):
    V=Vol();V.nz,V.nx,V.ny=v.shape;V.sea=sea;V.v=v;V.tag=np.zeros_like(v) if tag is None else tag;V.anchors=list(anchors);box=[];at=[0,0];kind=[0];lut=np.zeros(256,np.uint16);looks={a.lower():b for a,b in (looks or {}).items()}
    def add(bx,k): box.extend(bx);at.append(len(box));kind.append(k);return len(kind)-1
    for i,nm in enumerate(NAMES):
        if i==0:continue
        if nm in looks: bx,k=shape(looks[nm])
        elif nm in MATS_AS: bx,k=shape(MATS_AS[nm])
        elif nm=='water': bx,k=[[0,0,0,1,1,1,*map(float,PAL[i]),0]],2
        else: k=int(KIND[i]);bx=[[0,0,0,1,1,1,*map(float,PAL[i]),.18 if k==4 else 0]];k=5 if k==1 else k
        lut[i]=add(bx,k)
    S=lut[v]
    if exact:
        num={};a=np.fromiter(exact.keys(),np.int64,len(exact));b=np.empty(len(exact),np.uint16)
        for j,s in enumerate(exact.values()):
            if s not in num:num[s]=add(*shape(s))
            b[j]=num[s]
        S.reshape(-1)[a]=b
    if not wild: k=V.tag==2;S[k]=0;k[:,:,sea:]=False;S[k]=lut[NAMES.index('water')]
    V.S=np.ascontiguousarray(S);V.box=np.array(box,np.float32);V.at=np.array(at,np.int32);V.kind=np.array(kind,np.uint8)
    if BAD:print('blocks look.py does not know:',sorted(BAD))
    return V
def load(fn,wild=True):
    "a .vol file; exact states follow the two block arrays when the writer put them there (count, number of names, names, index and name of each)"
    b=open(fn,'rb').read();b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b;n=struct.unpack('>i',b[:4])[0];T=b[4:4+n].decode().split('\n');h=T[0].split();nx,nz,ny,sea=map(int,h[:4]);s=nx*nz*ny;o=4+n;v=np.frombuffer(b,np.uint8,s,o).reshape(nz,nx,ny);o+=s;tag=np.frombuffer(b,np.uint8,s,o).reshape(v.shape) if len(b)>=o+s else None;o+=s;ex={}
    if len(b)>=o+8:
        c,m=struct.unpack('>ii',b[o:o+8]);o+=8;names=[]
        for _ in range(m): q=struct.unpack('>H',b[o:o+2])[0];names.append(b[o+2:o+2+q].decode());o+=2+q
        a=np.frombuffer(b,'>i4',2*c,o).reshape(-1,2);ex=dict(zip(a[:,0].tolist(),(names[i] for i in a[:,1].tolist())))
    V=make(v,sea,tag,ex,dict(l[5:].split('>',1) for l in T[1:] if l.startswith('look=')),wild,[l.split('|') for l in T[1:] if '|' in l]);V.pal=h[-1];V.exact=ex;return V
def shot(V,eye=None,yaw=0,pitch=-10,fov=70,W=1200,H=760,target=None,dist=100,sun=(135,42),fog=1500,ss=2,warm=0):
    "sun = compass direction relative to the camera and height, in degrees"
    y,p=np.radians(yaw),np.radians(pitch)
    if target is not None: F=np.array([np.sin(y)*np.cos(p),np.sin(p),-np.cos(y)*np.cos(p)]);eye=np.array(target,float)-F*dist
    e=np.array([eye[0]+V.nx/2,eye[1]+V.sea,eye[2]+V.nz/2],np.float32);az,el=np.radians(sun[0]+yaw),np.radians(sun[1]);s=np.array([np.sin(az)*np.cos(el),np.sin(el),-np.cos(az)*np.cos(el)],np.float32);s[np.abs(s)<1e-3]=1e-3
    W,H,ss=int(W),int(H),int(ss);out=np.empty((H*ss,W*ss,3),np.uint8);P=lambda a:a.ctypes.data_as(ctypes.c_void_p);fl=ctypes.c_float
    L.look(V.nx,V.ny,V.nz,V.sea,P(V.S),P(V.kind),P(V.at),P(V.box),P(out),W*ss,H*ss,P(e),fl(y),fl(p),fl(np.radians(fov)),P(s),fl(fog),fl(warm));return Image.fromarray(out).resize((W,H),Image.BOX)
def spot(V,text,kind='label'):
    "place of a label (part of its text) or another anchor: x, y, z"
    for a in V.anchors:
        if a[0]==kind and text in a[4]:return float(a[1]),float(a[2]),float(a[3])
    raise KeyError(text)
if __name__=='__main__':
    a=dict(x.split('=',1) for x in sys.argv[3:]);V=load(sys.argv[1],a.pop('wild','1')!='0');q={}
    for k,x in a.items():
        if k=='size':q['W'],q['H']=map(int,x.split('x'))
        elif k in('eye','target','sun'):q[k]=tuple(map(float,x.split(',')))
        else:q[k]=float(x)
    shot(V,**q).save(sys.argv[2])

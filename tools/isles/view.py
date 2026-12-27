"""See an island the way a player does: perspective, exact stairs, slabs, glass and lanterns, sky and lamp light as in the game (no shaders).
  view.py ISLAND.vol out.jpg "eye=x,y,z look=x,y,z" ...      several cameras make a sheet; more keys: fov=70 haze=900 light=day|sunset|storm|night|cold label=text
  view.py ISLAND.vol out.jpg "cam=tunnel"                    from the labels "eye: tunnel" and "aim: tunnel" of the design
  view.py ISLAND.vol out.jpg "around=High_lip dist=80 to=90 pitch=-20"   a label (or x,y,z) seen from a distance
  view.py ISLAND.vol - check                                 lists what is not joined to the ground
from another script: import view; I=view.load(fn); I.shot(eye,look)"""
import os,sys,struct,gzip,ctypes,subprocess,numpy as np
from PIL import Image,ImageDraw
HERE=os.path.dirname(os.path.abspath(__file__));sys.path.insert(0,os.environ.get('STUDIO','/home/claude/studio'))
import preview as pv
def lib():
    so='/tmp/isles/view_%s.so'%os.path.basename(os.path.dirname(os.path.dirname(HERE)));src=HERE+'/view.c';os.makedirs('/tmp/isles',exist_ok=True)
    if not os.path.exists(so) or os.path.getmtime(so)<os.path.getmtime(src):
        t=so+str(os.getpid());subprocess.run(['gcc','-O3','-ffast-math','-march=native','-fopenmp','-shared','-fPIC','-o',t,src,'-lm'],check=True);os.replace(t,so)
    return ctypes.CDLL(so)
class T(ctypes.Structure): _fields_=[('rgb',ctypes.c_float*3),('kind',ctypes.c_uint8),('tex',ctypes.c_uint8),('n',ctypes.c_uint8),('glow',ctypes.c_uint8),('b',(ctypes.c_uint8*6)*8)]
F3=ctypes.c_float*3
class Cam(ctypes.Structure): _fields_=[(k,F3) for k in('eye','r','u','f')]+[('tan',ctypes.c_float)]+[(k,F3) for k in('sun','sc','amb','zen','hor','deep','shal')]+[('haze',ctypes.c_float),('sea',ctypes.c_int)]
# colour (hex) and pattern of blocks named exactly; patterns: 1 planks 2 bricks 3 log 4 ice 5 grass 6 leaves 7 soft 8 glass 9 cobble 10 ore 11 bedded
B={'spruce_planks':('735431',1),'oak_planks':('a88754',1),'dark_oak_planks':('432b14',1),'birch_planks':('c5b77b',1),'jungle_planks':('a17350',1),'acacia_planks':('a95b33',1),'mangrove_planks':('763731',1),'cherry_planks':('e3b3ad',1),'bamboo_planks':('c3ae51',1),'crimson_planks':('653147',1),'warped_planks':('2b6963',1),
 'cobblestone':('807f80',9),'mossy_cobblestone':('6e775f',9),'stone':('7e7e7e',0),'smooth_stone':('9f9f9f',0),'andesite':('898989',0),'polished_andesite':('858786',0),'diorite':('bdbdbe',0),'polished_diorite':('c1c1c3',0),'granite':('966856',0),'tuff':('6d6e67',0),'polished_tuff':('626963',0),'tuff_brick':('636761',2),'deepslate':('515154',11),'cobbled_deepslate':('4e4e51',9),'polished_deepslate':('494949',0),'deepslate_brick':('474747',2),'deepslate_tile':('373738',2),'blackstone':('2b242a',9),'polished_blackstone':('36313a',0),'polished_blackstone_brick':('312c36',2),'stone_brick':('7b7a7b',2),'mossy_stone_brick':('747a6a',2),'brick':('976253',2),'mud_brick':('8a6950',2),'sandstone':('d9cc9d',11),'smooth_sandstone':('e0d6aa',0),'cut_sandstone':('dacf9f',2),'red_sandstone':('bb6320',11),'smooth_red_sandstone':('b5611f',0),'prismarine':('63a394',9),'prismarine_brick':('63ac9e',2),'dark_prismarine':('345b4c',2),'quartz':('ece6df',0),'smooth_quartz':('ece6df',0),'purpur':('aa7eaa',2),'end_stone_brick':('dbe2a4',2),'nether_brick':('2c151a',2),'red_nether_brick':('460709',2),'cut_copper':('c06b4f',2),'exposed_cut_copper':('9b7a65',2),'weathered_cut_copper':('6d917b',2),'oxidized_cut_copper':('509a7e',2),
 'coal_ore':('7e7e7e',10,'1c1c1c'),'iron_ore':('7e7e7e',10,'d8a88a'),'copper_ore':('7e7e7e',10,'d0764a'),'lightning_rod':('c56e54',0),'chiseled_deepslate':('363637',2),'cracked_deepslate_brick':('404041',2),'chiseled_stone_brick':('777677',2),'cracked_stone_brick':('767576',2),'chiseled_tuff':('595f57',2),'chiseled_tuff_brick':('636961',2),'gravel':('837f7e',9),'lantern':('ffcc73',0),'soul_lantern':('56e0e8',0),'glowstone':('ffd682',0),'sea_lantern':('ccecdf',0),'raw_iron_block':('a88a6c',9),'chain':('333a4a',0),'iron_bars':('8a8c8a',0),'iron':('dcdcdc',0),'iron_block':('dcdcdc',0),'copper_block':('c06b4f',0),'gold_block':('f6d03e',0),'mushroom_stem':('cbc4b9',0),'bamboo_mosaic':('be aa4e'.replace(' ',''),1),'cut_red_sandstone':('bd6520',2),'brain_coral_wall_fan':('cb5a9d',0),'fire_coral_wall_fan':('a3232e',0),'waxed_oxidized_copper_grate':('52a284',0),'chiseled_sandstone':('d8ca9b',2),'large_amethyst_bud':('a17ad0',0),'warped_nylium':('2b7265',0),'red_terracotta':('8f3d2f',0),'blue_terracotta':('4a3c5b',0),'lapis_ore':('6b7a94',10,'1c4fc4'),'dried_kelp_block':('3d4a2b',7),'smooth_red_sandstone':('b5621f',0),'smooth_sandstone':('dfd6aa',0),'coarse_dirt':('77553b',9),'rooted_dirt':('90684d',0),'coal_block':('101010',0),'farmland':('51321c',0),'waxed_exposed_copper':('a17d68',0),'chiseled_polished_blackstone':('353039',2),'polished_basalt':('59595c',3),'pink_concrete':('d5658f',0),'white_concrete':('cfd5d6',0),'pearlescent_froglight':('f5f0ef',0),'calcite':('dfe0dc',0),'shroomlight':('f09246',0),'warped_wart_block':('167679',0),'warped_stem':('3a8e8c',0),'chiseled_quartz_block':('e7e2da',0),'polished_granite':('9a6b59',0),'tube_coral_wall_fan':('3257ce',0),'bubble_coral_wall_fan':('a11a9f',0),'horn_coral_wall_fan':('d1ba3e',0),'dead_tube_coral_wall_fan':('7d7672',0),'dead_bubble_coral_wall_fan':('847c77',0),'waxed_weathered_copper':('6c9a6e',0),'waxed_oxidized_copper':('52a284',0),'ochre_froglight':('fbf1cd',0),'red_mushroom_block':('c82e2d',0),'smooth_basalt':('48484e',0),'hay_block':('b2971d',3),'barrel':('86633a',1),'chest':('a5702d',1),'crafting_table':('8a6138',1),'furnace':('707070',9),'smoker':('5a5145',9),'campfire':('4a3a28',3),'bookshelf':('77603a',1),'lectern':('a5814f',1),'cartography_table':('5d4a37',1),'composter':('70461f',1),'cauldron':('4a4a4a',0),'grindstone':('8c8c8c',0),'stonecutter':('7a7572',0),'loom':('8e7458',1),'fletching_table':('c5b485',1),'smithing_table':('3a3a47',0),'anvil':('484848',0),'bell':('fdd84a',0),'ladder':('7d6237',1),'scaffolding':('ab8544',1),'snow':('f6fbfb',7),'snow_block':('f6fbfb',7),'powder_snow':('f6fbfb',7),'packed_ice':('8db4fa',4),'blue_ice':('74a8fd',4),'ice':('91b7fd',4),'moss':('596d2d',7),'moss_block':('596d2d',7),'moss_carpet':('596d2d',7),'rooted_dirt':('906d50',0),'coarse_dirt':('775539',0),'dirt':('866043',0),'mud':('3c393c',7),'packed_mud':('8e6a50',7),'clay':('a0a6b3',7),'bone_block':('e5e1cf',3),'melon':('6f9023',6),'pumpkin':('c67618',3),'sugar_cane':('94c065',0),'sweet_berry_bush':('3a6b34',0),'fern':('5f8f3e',0),'large_fern':('5f8f3e',0),'azalea':('657b2f',6),'flowering_azalea':('8a7a55',6),'lily_pad':('208030',7),'cobweb':('e4e9ea',0),'candle':('e8cb9a',0),'flower_pot':('7c4535',0),'decorated_pot':('925940',0),'target':('e2aa9e',0),'note_block':('583a28',1),'jukebox':('5d4033',1),'sponge':('c3c04a',9),'dried_kelp_block':('32372a',7),'honeycomb_block':('e5941d',2),'amethyst_cluster':('a47fcf',0),'pointed_dripstone':('866b5c',11),'dripstone_block':('866b5c',11),'conduit':('9f8b71',0),'lodestone':('939598',2),'respawn_anchor':('26183f',2),'beacon':('76ddd7',8),'tripwire_hook':('8b7a5a',0),'rail':('7d7056',0),'lever':('6f5a3a',0)}
DYE=dict(white='cfd5d6',orange='e06101',magenta='a9309f',light_blue='2489c7',yellow='f1af15',lime='5ea919',pink='d6658f',gray='373a3e',light_gray='7d7d73',cyan='157788',purple='651f9c',blue='2d2f8f',brown='603c20',green='495b24',red='8e2121',black='080a0f')
WOOL=dict(white='eaeded',orange='f17614',light_blue='3aafd9',yellow='f9c628',lime='70b91a',gray='3f4448',light_gray='8e8e87',cyan='158a91',blue='35399d',brown='724829',green='556e1c',red='a12723',black='15151a',pink='ee8dac',purple='7a2aad',magenta='be45b4')
WOOD=dict(oak=('6d5533','b8945f'),spruce=('3b2611','735431'),birch=('d8d7d2','c5b77b'),jungle=('554420','a17350'),acacia=('676157','a95b33'),dark_oak=('3c2f1a','4a3218'),mangrove=('544329','763731'),cherry=('37212c','d9918d'))
LEAF=dict(oak='3f7a26',spruce='2f5a38',birch='6a8a3e',jungle='2f8a1e',acacia='7f8f36',dark_oak='356b1f',mangrove='5f8a34',autumn='ce6c26',golden='deac34',cherry='efb0cc',azalea='5a7030',flowering_azalea='8a7050')
TEX=dict(stone=0,andesite=0,sand=7,red_sand=7,snow=7,gravel=9,dirt=0,planks=1,planks_dark=1,planks_red=1,brick=2,brick_mossy=2,brick_deep=2,brick_black=2,brick_nether=2,brick_red=2,brick_end=2,prismarine_brick=2,prismarine_dark=2,prismarine=9,sandstone=11,ice=4,packed_ice=4,blue_ice=4,deepslate=11,log=3,log_dark=3,log_pale=3,log_cherry=3,crimson_stem=3,warped_stem=3,bone=3,mud=7,clay=7,moss=7,wool_white=7,wool_red=7,wool_blue=7,chest=1,basalt=3,glass_blue=8,bamboo=3)
GLOW=dict(magma=6,lava=15,sea_lantern=15,glowstone=15,lantern=15,soul_fire=10,portal=11,torch=14,shroomlight=15)
hexc=lambda h:[int(h[i:i+2],16)/255 for i in(0,2,4)]
FULL=[(0,0,0,16,16,16)];C4={'north':0,'east':1,'south':2,'west':3}
def turn(b,k):
    "boxes drawn for facing north, turned clockwise k quarter turns"
    for _ in range(k%4): b=[(16-z1,y0,x0,16-z0,y1,x1) for x0,y0,z0,x1,y1,z1 in b]
    return b
def shape(n,p):
    f=C4.get(p.get('facing','north'),0)
    if n.endswith('_slab') : return {'bottom':[(0,0,0,16,8,16)],'top':[(0,8,0,16,16,16)]}.get(p.get('type','bottom'),FULL)
    if n.endswith('_stairs'):
        top=p.get('half')=='top';lo=(8,16) if top else (0,8);hi=(0,8) if top else (8,16);s=p.get('shape','straight');b=[(0,lo[0],0,16,lo[1],16)]
        up={'straight':[(0,0,16,8)],'outer_left':[(0,0,8,8)],'outer_right':[(8,0,16,8)],'inner_left':[(0,0,16,8),(0,8,8,16)],'inner_right':[(0,0,16,8),(8,8,16,16)]}[s];return turn(b+[(x0,hi[0],z0,x1,hi[1],z1) for x0,z0,x1,z1 in up],f)
    if n=='chain': a=p.get('axis','y');return [{'y':(7,0,7,9,16,9),'x':(0,7,7,16,9,9),'z':(7,7,0,9,9,16)}[a]]
    if n in('lantern','soul_lantern'): return [(5,1,5,11,8,11),(6,8,6,10,10,10)]+([(7,10,7,9,16,9)] if p.get('hanging')=='true' else [])
    if n.endswith('_trapdoor'):
        if p.get('open')=='true': return turn([(0,0,13,16,16,16)],f)
        return [(0,13,0,16,16,16)] if p.get('half')=='top' else [(0,0,0,16,3,16)]
    if n.endswith('_fence') or n.endswith('_wall') and not n.startswith('w') or n.endswith('_pane') or n=='iron_bars':
        w=(6,10,(6,15)) if n.endswith('_fence') else (4,12,(0,14)) if n.endswith('_wall') else (7,9,(0,16));a,b,(y0,y1)=w;o=[(a,0,a,b,16,b)];c=(7,9) if n.endswith('_fence') else (5,11) if n.endswith('_wall') else (7,9);yes=lambda k:p.get(k,'false') not in('false','none')
        if yes('north'):o.append((c[0],y0,0,c[1],y1,a))
        if yes('south'):o.append((c[0],y0,b,c[1],y1,16))
        if yes('west'):o.append((0,y0,c[0],a,y1,c[1]))
        if yes('east'):o.append((b,y0,c[0],16,y1,c[1]))
        return o
    if n.endswith('_fence_gate'): return turn([(0,5,7,16,16,9)],f)
    if n.endswith('_door'): return turn([(0,0,13,16,16,16)],f+(1 if p.get('open')=='true' else 0))
    if n.endswith('_carpet') : return [(0,0,0,16,1,16)]
    if n=='snow': return [(0,0,0,16,2*int(p.get('layers','1')),16)]
    if n=='lightning_rod': return [(7,0,7,9,12,9),(6,12,6,10,16,10)]
    if n=='chest': return [(1,0,1,15,14,15)]
    if n.endswith('_bed'): return [(0,3,0,16,9,16)]
    if n=='ladder': return turn([(0,0,13,16,16,16)],f)
    if n in('campfire','soul_campfire'): return [(0,0,0,16,7,16)]
    if n in('torch','soul_torch'): return [(7,0,7,9,10,9)]
    if n in('wall_torch','soul_wall_torch'): return turn([(7,3,11,9,13,16)],f)
    if n.endswith('_button'): return turn([(5,6,14,11,10,16)],f) if p.get('face','wall')=='wall' else [(5,0,6,11,2,10)] if p['face']=='floor' else [(5,14,6,11,16,10)]
    if n.endswith('_sign') : return turn([(0,4,14,16,12,16)],f) if 'wall' in n else [(0,9,7,16,16,9),(7,0,7,9,9,9)]
    if n.endswith('_banner'): return turn([(1,0,14,15,16,16)],f)
    if n=='lectern': return [(0,0,0,16,2,16),(4,2,4,12,14,12),(0,12,0,16,15,16)]
    if n=='flower_pot' or n.startswith('potted_'): return [(5,0,5,11,6,11)]
    if n.endswith('candle'): return [(6,0,6,10,6,10)]
    if n=='pointed_dripstone': return [(4,0,4,12,16,12)] if p.get('thickness') in('base','middle') else [(5,0,5,11,11,11)] if p.get('vertical_direction')=='up' else [(5,5,5,11,16,11)]
    if n=='lily_pad': return [(1,0,1,15,1,15)]
    if n=='rail': return [(0,0,0,16,1,16)]
    if n=='cauldron': return [(0,3,0,16,16,2),(0,3,14,16,16,16),(0,3,2,2,16,14),(14,3,2,16,16,14),(2,3,2,14,5,14)]
    if n in('stonecutter',): return [(0,0,0,16,9,16)]
    if n=='dirt_path' or n=='farmland': return [(0,0,0,16,15,16)]
    if n=='scaffolding': return [(0,14,0,16,16,16),(0,0,0,2,14,2),(14,0,0,16,14,2),(0,0,14,2,14,16),(14,0,14,16,14,16)]
    if n=='grindstone': return [(4,4,2,12,16,14)]
    if n=='tripwire_hook': return turn([(6,2,10,10,10,16)],f)
    return FULL
PLANTS=('short_grass','dry_grass','grass','fern','poppy','dandelion','cornflower','oxeye_daisy','azure_bluet','allium','tulip','sugar_cane','sweet_berry_bush','kelp','seagrass','sapling','large_fern','tall_grass','dead_bush','cobweb','brown_mushroom','red_mushroom','lilac','peony','rose_bush','amethyst_cluster','bamboo_sapling','_coral','_coral_fan','wheat','nether_sprouts','roots','fungus','glow_lichen','sea_pickle','torchflower','cave_vines','cave_vines_plant')
FLOWER=dict(dry_grass='d6ba54',poppy='e0402a',dandelion='f4d840',cornflower='466aeb',oxeye_daisy='e6e6da',azure_bluet='e2eadf',allium='b878ec',tulip='e07030',lilac='c69ac8',peony='e6b8e2',rose_bush='a82a1e',red_mushroom='c02020',brown_mushroom='99745a',cave_vines='c8862a')
def look(state,stand):
    "T for an exact state; stand = the T of the material that stands in for it"
    LEAF.update({k:''.join('%02x'%int(255*c) for c in pv.PAL[pv.NAMES.index('leaves')]) for k in('oak','jungle','acacia','dark_oak','mangrove')})   # tinted by the climate
    s=state.split(':')[-1].replace('potted_','') if 'potted_' in state else state.split(':')[-1];pot='potted_' in state;n,_,q=s.partition('[');p=dict(k.split('=') for k in q.rstrip(']').split(',') if '=' in k);t=T();t.kind=1;t.glow=0;b=n;col=None;tex=0;ns=state.split(':')[0]
    if ns!='minecraft' and ':' in state and not b.endswith('_leaves'): b='?'
    for suf in('_slab','_stairs','_wall','_fence_gate','_fence','_trapdoor','_door','_button','_pressure_plate','_wall_sign','_wall_hanging_sign','_hanging_sign','_sign'):
        if b.endswith(suf): b=b[:-len(suf)];break
    if b.startswith('waxed_'): b=b[6:]
    if b.startswith('infested_'): b=b[9:]
    for k in(b,b+'s',b+'_planks',b+'_block',b.replace('bricks','brick'),b.replace('tiles','tile')):
        if k in B: col,tex=B[k][:2];break
    if col is None:
        w=b.replace('stripped_','')
        for k in WOOD:
            if w in(k+'_log',k+'_wood'): col=WOOD[k][1 if b.startswith('stripped') else 0];tex=3 if w.endswith('_log') else 11
            if w==k+'_leaves': col=LEAF[k];tex=6;t.kind=5
        if b in('autumn_leaves','golden_leaves','azalea_leaves','flowering_azalea_leaves'): col=LEAF[b[:-7]];tex=6;t.kind=5
        for k in DYE:
            r=b[len(k)+1:] if b.startswith(k+'_') else ''
            if r in('concrete','concrete_powder'): col=DYE[k]
            elif r in('wool','carpet','bed','banner','wall_banner','candle','shulker_box'): col=WOOL.get(k,DYE[k]);tex=7
            elif r in('terracotta','glazed_terracotta'): c=hexc(DYE[k]);col=''.join('%02x'%int(255*(.45*v+.55*w)) for v,w in zip(c,(.60,.37,.27)))
            elif r in('stained_glass','stained_glass_pane'): col=WOOL.get(k,DYE[k]);tex=8;t.kind=3
        if b in('glass','glass_pane','tinted_glass'): col='dcecf0' if b!='tinted_glass' else '2c2630';tex=8;t.kind=3
    if any(n==k or n.endswith(k) and k[0]=='_' or n.endswith('_'+k) for k in PLANTS) and not n.endswith('_block') and n!='wheat_block':
        t.kind=4;f=next((c for k,c in FLOWER.items() if k in n),None);f=f or (''.join('%02x'%min(255,int(300*c)) for c in pv.PAL[pv.NAMES.index('grass')]) if n in('short_grass','tall_grass','fern','large_fern','sugar_cane') else None);col=f or col or '5f8f3e';tex=0
    if col is None:
        ctypes.memmove(ctypes.byref(t),ctypes.byref(stand),ctypes.sizeof(T));
        if n not in LOOK.miss: LOOK.miss.add(n)
    else: t.rgb=F3(*hexc(col));t.tex=tex
    if b in('coal_ore','iron_ore','copper_ore'): t.b[7][:3]=[int(255*v) for v in hexc(B[b][2])]
    bx=shape(n,p);t.n=len(bx)
    for i,q in enumerate(bx[:7]): t.b[i][:]=q
    g=dict(sea_lantern=15,glowstone=15,lantern=15,shroomlight=15,torch=14,wall_torch=14,campfire=15,soul_lantern=10,soul_torch=10,end_rod=14,ochre_froglight=15,pearlescent_froglight=15,verdant_froglight=15,redstone_torch=7,amethyst_cluster=5,sea_pickle=9,jack_o_lantern=15,lava=15,magma_block=3,crying_obsidian=10,glow_lichen=7,cave_vines=14,cave_vines_plant=14).get(n,0)
    if p.get('berries')=='false': g=0
    if p.get('lit')=='false': g=0
    if n in('furnace','smoker','blast_furnace') and p.get('lit')=='true': g=13
    if n.endswith('candle') and p.get('lit')=='true': g=3*int(p.get('candles',1))
    if g>9 and n in('lantern','torch','wall_torch'): t.rgb=F3(1,.80,.45)
    if g>9 and n=='sea_lantern': t.rgb=F3(.80,.93,.90)
    if n in('campfire',): t.rgb=F3(.85,.45,.15)
    t.glow=g
    if pot: t.kind=1;t.n=2;t.b[0][:]=(5,0,5,11,6,11);t.b[1][:]=(6,6,6,10,14,10)
    return t
class LOOK: miss=set()
def base():
    o=[]
    for i,n in enumerate(pv.NAMES):
        t=T();k=int(pv.KIND[i]);t.rgb=F3(*[float(c) for c in pv.PAL[i]]);t.n=1;t.b[0][:]=FULL[0];t.tex=TEX.get(n,5 if n.startswith('grass') or n in('podzol','mycelium','crimson','warped') else 6 if n.startswith('leaves') or n in('crimson_cap','warped_cap') else 0)
        t.kind=0 if i==0 else 2 if k==2 else 4 if n in('flowers','wheat','kelp','vine') else 3 if n=='glass_blue' else 5 if k==4 else 1;t.glow=GLOW.get(n,0)
        if n in('crimson','warped'): t.b[7][:3]=(97,38,38)   # netherrack shows at the sides
        if n in('lantern','torch','soul_fire','chest','path'):
            for j,q in enumerate(shape({'path':'dirt_path','soul_fire':'soul_lantern'}.get(n,n),{})): t.b[j][:]=q;t.n=j+1
        o.append(t)
    return o
SKY=dict(day=((.55,.70,.42),(1.02,.94,.78),(.62,.70,.80),(.22,.44,.80),(.70,.82,.92),(.02,.13,.24),(.10,.42,.46)),sunset=((.80,.30,.38),(1.15,.62,.34),(.50,.44,.54),(.24,.28,.52),(.95,.62,.42),(.03,.10,.20),(.16,.32,.38)),storm=((.45,.75,.35),(.22,.24,.28),(.46,.50,.56),(.26,.30,.36),(.48,.52,.56),(.03,.09,.13),(.10,.24,.27)),night=((.40,.72,.42),(.12,.15,.24),(.10,.12,.20),(.01,.02,.06),(.05,.07,.14),(.005,.02,.05),(.02,.06,.09)),cold=((.72,.42,.45),(1.02,.92,.78),(.58,.68,.84),(.26,.46,.76),(.80,.86,.90),(.02,.12,.22),(.10,.40,.48)))
class View:
    def __init__(s,fn):
        s.v,s.tag,s.sea,s.view,s.L=pv.load(fn);b=open(fn,'rb').read();b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b;s.nz,s.nx,s.ny=s.v.shape;at=4+struct.unpack('>i',b[:4])[0]+2*s.v.size;s.types=base();a=s.v.astype(np.uint16).copy();s.states={};s.exact={}
        for l in s.L[1:]:
            if l.startswith('look='): k,_,w=l[5:].partition('>');i=pv.NAMES.index(k.lower());s.types[i]=look(w,s.types[i])
        if len(b)>at+4:
            n,=struct.unpack('>i',b[at:at+4]);at+=4;f=a.reshape(-1)
            for _ in range(n):
                i,l=struct.unpack('>iH',b[at:at+6]);t=b[at+6:at+6+l].decode();at+=6+l;k=(t,int(f[i]) if i not in s.exact else 0)
                if k not in s.states: s.states[k]=len(s.types);s.types.append(look(t,s.types[k[1]]))
                f[i]=s.states[k];s.exact[i]=t
        # living coral that touches no water is grey before anybody comes
        names=[pv.NAMES[i] if i<len(pv.NAMES) else None for i in range(len(s.types))];
        for (t,_),i in s.states.items(): names[i]=t
        for i,n in enumerate(names):
            if n is None or 'coral' not in n or 'dead_' in n or 'waterlogged=true' in n: continue
            q=np.argwhere(a==i)
            if not len(q): continue
            wet=np.zeros(len(q),bool);w=pv.NAMES.index('water')
            for d in((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
                e=np.clip(q+d,0,np.array(a.shape)-1);v=a[tuple(e.T)];wet|=(v==w)|(v==0)&(s.tag[tuple(e.T)]==2)&(e[:,2]<s.sea)|np.isin(v,[k for k,m in enumerate(names) if m and('waterlogged=true' in m or m.endswith(':water') or 'kelp' in m or 'seagrass' in m)])
            if not wet.all():
                t=T();ctypes.memmove(ctypes.byref(t),ctypes.byref(s.types[i]),ctypes.sizeof(T));t.rgb=F3(.52,.49,.47);s.types.append(t);dry=q[~wet];a[tuple(dry.T)]=len(s.types)-1
        s.a=np.ascontiguousarray(a);s.T=(T*len(s.types))(*s.types);s.lib=lib();s.lib.prepare(s.nx,s.ny,s.nz,s.a.ctypes.data_as(ctypes.c_void_p),s.T);s.labels={}
        for l in s.L[1:]:
            f=l.split('|')
            if len(f)>4: s.labels.setdefault(f[4] or f[0],(float(f[1]),float(f[2]),float(f[3])))
    def shot(s,eye,to,W=960,H=540,fov=70,light=None,ss=2,expo=1.,haze=900):
        light=light or s.view['light'];light=light if light in SKY else 'day';sun,sc,amb,zen,hor,deep,shal=SKY[light];e=np.array([eye[0]+s.nx/2,eye[1]+s.sea,eye[2]+s.nz/2],float);t=np.array([to[0]+s.nx/2,to[1]+s.sea,to[2]+s.nz/2],float);f=t-e;f/=np.linalg.norm(f);r=np.cross(f,(0,1,0));r/=np.linalg.norm(r);u=np.cross(r,f);sn=np.array(sun);sn=sn/np.linalg.norm(sn)
        q=Cam();s.lib.prepare(s.nx,s.ny,s.nz,s.a.ctypes.data_as(ctypes.c_void_p),s.T) if View.last is not s else None;View.last=s
        for k,x in dict(eye=e,r=r,u=u,f=f,sun=sn,sc=sc,amb=amb,zen=zen,hor=hor,deep=deep,shal=shal).items(): setattr(q,k,F3(*[float(c) for c in x]))
        q.tan=float(np.tan(np.radians(fov/2)));q.sea=s.sea;q.haze=float(haze);out=np.empty((H*ss,W*ss,3),np.uint8);s.lib.picture(ctypes.byref(q),out.ctypes.data_as(ctypes.c_void_p),W*ss,H*ss,ctypes.c_float(expo));return Image.fromarray(out).resize((W,H),Image.BOX)
    def around(s,at,dist=100,to=0,pitch=-25,**k):
        "look at a place (or label) from dist blocks away; to = compass direction of the view in degrees (0 north, 90 east), pitch below the horizon is negative"
        at=at if not isinstance(at,str) else next(v for n,v in s.labels.items() if at in n);y,p=np.radians(to),np.radians(pitch);f=np.array([np.sin(y)*np.cos(p),np.sin(p),-np.cos(y)*np.cos(p)]);return s.shot(tuple(np.array(at,float)-f*dist),at,**k)
    def cam(s,text,**k):
        o=dict(k);lab=None
        for w in text.split():
            a,_,x=w.partition('=')
            if a in('eye','look'): o['eye' if a=='eye' else 'to']=tuple(map(float,x.split(',')))
            elif a=='cam': x=x.replace('_',' ');o['eye'],o['to']=s.labels['eye: '+x],s.labels['aim: '+x];o['eye']=(o['eye'][0],o['eye'][1]+1.62,o['eye'][2]);lab=lab or x
            elif a=='around': o['around']=x.replace('_',' ') if ',' not in x else tuple(map(float,x.split(',')))
            elif a=='label': lab=x.replace('_',' ')
            elif a=='light': o[a]=x
            else: o[a]=float(x) if a!='ss' else int(x)
        at=o.pop('around',None);im=s.around(at,**o) if at is not None else s.shot(**o);return pv.titled(im,lab) if lab else im
    def loose(s):
        "solid blocks not joined face to face to the bottom, as clusters: (count, x, y, z, names)"
        skip=np.ascontiguousarray((s.tag==2).astype(np.uint8));m=np.zeros(s.v.shape,np.uint8);s.lib.floating.restype=ctypes.c_long;n=s.lib.floating(s.nx,s.ny,s.nz,s.a.ctypes.data_as(ctypes.c_void_p),s.T,skip.ctypes.data_as(ctypes.c_void_p),m.ctypes.data_as(ctypes.c_void_p));from scipy import ndimage as nd
        L,k=nd.label(m);out=[]
        for i,sl in enumerate(nd.find_objects(L)):
            q=L[sl]==i+1;z,x,y=[int(w.start) for w in sl];names={}
            for a,b,c in np.argwhere(q)[:400]: idx=((z+a)*s.nx+x+b)*s.ny+y+c;t=s.exact.get(int(idx)) or pv.NAMES[s.v[z+a,x+b,y+c]];names[t]=names.get(t,0)+1
            out.append((int(q.sum()),x-s.nx//2,y-s.sea,z-s.nz//2,names))
        return sorted(out,key=lambda e:-e[0])
View.last=None
def load(fn): return View(fn)
if __name__=='__main__':
    I=load(sys.argv[1])
    if sys.argv[3:]==['check']:
        for e in I.loose(): print(e)
        sys.exit()
    ims=[I.cam(c) for c in sys.argv[3:]];pv.grid(ims,min(2,len(ims))).save(sys.argv[2],quality=92)
    if LOOK.miss: print('no colour for',sorted(LOOK.miss))

// Asks the block grid of one island the questions a player would ask. Built and called by isle_inspect.py: walk FILE.vol MATS.txt > findings.tsv
// Findings: kind, severity guess (1..3, 4 = only have a look), x, y, z, blocks, sentence. x z centred, y above the sea, as in check.sh and view.py.
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>
#include <map>
#include <set>
#include <algorithm>
#include <unordered_map>
#include <cmath>
#include <array>
using namespace std; typedef unsigned char u8; typedef int I;
enum { PASS=1, FLOOR=2, THIN=4, CLIMB=8, WET=16, SOLID=32, LEAF=64, HALF=128 };   // PASS body goes through, FLOOR one can stand on top, THIN carries at its own bottom, HALF slab: carries half way up
enum { SOIL=1, ROCK=2, MADE=4, WOOD=8, WOOL=16, LAMP=32, STAIR=64, FINE=128 };     // SOIL grass, dirt, sand; ROCK plain or coloured stone that may be either; MADE surely built; FINE furniture and worked shapes
int nx,nz,ny,sea,N,X0,Z0; vector<u8> v,tag,a,k; unordered_map<int,string> ex; vector<string> mname; vector<int> mrgb; vector<u8> raw; int D[4];
static bool has(const string&s,const char*t){return s.find(t)!=string::npos;} static bool ends(const string&s,const char*t){size_t n=strlen(t);return s.size()>=n&&s.compare(s.size()-n,n,t)==0;}
static void out(const char*kind,int sev,int i,int n,const string&s){int c=i/ny;printf("%s\t%d\t%d\t%d\t%d\t%d\t%s\n",kind,sev,c%nx-X0,i%ny-sea,c/nx-Z0,n,s.c_str());}
static void classify(const string&full,u8&p,u8&q,int kind){ // p shape, q what it is
  string s=full;if(s.compare(0,10,"minecraft:")==0)s=s.substr(10);string n=s.substr(0,s.find('['));p=SOLID|FLOOR;q=MADE;
  if(n=="air"||n=="cave_air"){p=PASS;q=0;return;} if(n=="water"||n=="bubble_column"||has(n,"kelp")||n=="seagrass"||n=="tall_seagrass"){p=PASS|WET;q=0;return;} if(n=="lava"){p=0;q=0;return;}
  if(ends(n,"_leaves")){p=LEAF;q=0;return;} bool wood=false;for(const char*w:{"oak","spruce","birch","jungle","acacia","cherry","mangrove","bamboo","crimson","warped","ladder","barrel","chest","bookshelf"})if(has(n,w))wood=true;if(wood)q|=WOOD;
  if(ends(n,"_wool")||ends(n,"_carpet")||has(n,"banner")){q|=WOOL;} if(n=="ladder"||n=="scaffolding"||has(n,"vine")){p=PASS|CLIMB;if(n=="ladder"||n=="scaffolding")q|=FINE;else q=0;return;}
  if(ends(n,"_slab")){if(has(s,"type=double"));else if(has(s,"type=top"));else p=PASS|HALF;q|=STAIR;return;} if(ends(n,"_stairs")){q|=STAIR;return;}
  if(ends(n,"_carpet")||n=="snow"||has(n,"pressure_plate")){p=PASS|THIN;return;} if(ends(n,"_trapdoor")){q|=FINE;if(has(s,"open=true"))p=PASS;else if(has(s,"half=top"))p=FLOOR|SOLID;else p=PASS|THIN;return;}
  if(ends(n,"_door")||ends(n,"_fence_gate")||has(n,"sign")||has(n,"banner")||has(n,"torch")||has(n,"button")||n=="lever"||has(n,"rail")||n=="tripwire_hook"||has(n,"skull")||has(n,"wall_fan")||n=="flower_pot"||has(n,"potted")){p=PASS;q|=FINE;if(has(n,"torch"))q|=LAMP;return;}
  if(ends(n,"_fence")||ends(n,"_wall")||n=="iron_bars"||ends(n,"_pane")||n=="chain"||n=="lightning_rod"||n=="end_rod"||n=="pointed_dripstone"){p=SOLID;q|=FINE;return;} if(ends(n,"lantern")&&n!="sea_lantern"&&n!="jack_o_lantern"){p=SOLID;q|=LAMP|FINE;return;}
  if(ends(n,"candle")||n=="amethyst_cluster"||ends(n,"_bud")||n=="cobweb"||n=="bell"||n=="grindstone"||n=="brewing_stand"||n=="conduit"||n=="heavy_core"||n=="decorated_pot"){p=SOLID;q|=FINE;return;}
  for(const char*w:{"chest","barrel","_bed","table","furnace","smoker","lectern","loom","anvil","cauldron","campfire","stonecutter","composter","beehive","hopper","jukebox","note_block","enchant","respawn_anchor","lodestone","beacon"})if(has(n,w)){q|=FINE;return;}
  if(ends(n,"wart_block")||n=="bamboo_block"){q=ROCK;return;}
  if(kind==4||has(n,"flower")||n=="poppy"||n=="dandelion"||has(n,"tulip")||has(n,"sapling")||n=="short_grass"||n=="tall_grass"||n=="fern"||n=="large_fern"||n=="wheat"||n=="carrots"||n=="potatoes"||n=="beetroots"||has(n,"bush")||has(n,"orchid")||has(n,"petals")||n=="sugar_cane"||n=="nether_wart"||n=="lily_pad"||n=="fire"||n=="soul_fire"||n=="allium"||n=="azure_bluet"||n=="cornflower"||has(n,"roots")||has(n,"fungus")||n=="brown_mushroom"||n=="red_mushroom"||n=="dead_bush"||ends(n,"_coral")||ends(n,"_fan")){p=PASS;q=0;return;}
  for(const char*w:{"grass_block","dirt","podzol","mycelium","sand","red_sand","snow_block","mud","clay","gravel","moss_block","coarse_dirt","rooted_dirt","farmland","dirt_path","soul_sand","soul_soil","crimson_nylium","warped_nylium"})if(n==w){q=SOIL;return;}
  if(has(n,"brick")||has(n,"polished")||has(n,"smooth")||has(n,"cut_")||has(n,"chiseled")||has(n,"tile")||has(n,"cobble"))return;
  for(const char*w:{"stone","andesite","diorite","granite","deepslate","tuff","calcite","dripstone_block","basalt","blackstone","obsidian","magma_block","sandstone","red_sandstone","ice","packed_ice","blue_ice","netherrack","end_stone"})if(n==w){q=ROCK;return;}
  if(ends(n,"terracotta")||ends(n,"coral_block")||ends(n,"_ore")||ends(n,"wart_block")){q=ROCK;return;}
}
static inline bool pass(I i){return a[i]&PASS;} static inline bool wet(I i){return a[i]&WET;}
static bool stands(I i){int y=i%ny;if(y<1||y>=ny-2||!pass(i)||!pass(i+1))return false;return (a[i-1]&FLOOR)||(a[i]&(THIN|HALF|CLIMB|WET))||(a[i-1]&CLIMB);}
static int h2(I i){return 2*(i%ny)+((a[i]&HALF)?1:0);} // height of the soles in halves
static inline int nb(I i,int d){int c=i/ny,x=c%nx,z=c/nx;if(d==0?x==nx-1:d==1?x==0:d==2?z==nz-1:z==0)return -1;return i+D[d];}
template<class F> static void steps(I i,F f){ // every place one can go to from here
  int y=i%ny;for(int d=0;d<4;d++){int e=nb(i,d);if(e<0)continue;for(int dy=1;dy>=-24;dy--){int j=e+dy;if(y+dy<1||y+dy>=ny-2)continue;if(dy==1){if(!pass(i+2)&&!(a[i]&WET&&0))continue;if(!stands(j)||h2(j)-h2(i)>2)continue;f(j);continue;}
      if(!pass(e+1))break;if(!pass(j))break;if(stands(j)){if(dy>=-3||wet(j))f(j);if(!(a[j]&(CLIMB|WET))||(a[j-1]&FLOOR))break;if(wet(j))break;}}}
  if((a[i]&(CLIMB|WET))&&y<ny-3){if((a[i+1]&(CLIMB|WET))||stands(i+1))if(pass(i+2))f(i+1);} if(y>1&&(a[i-1]&(CLIMB|WET))&&pass(i-1))f(i-1);
}
static string where(I i){char b[60];int c=i/ny;snprintf(b,60,"%d %d %d",c%nx-X0,i%ny-sea,c/nx-Z0);return b;}
static vector<u8> isx,gl;static string name(I i){if(!isx[i])return mname[v[i]];auto e=ex.find(i);{string s=e->second;return s.substr(s.find(':')+1,s.find('[')==string::npos?string::npos:s.find('[')-s.find(':')-1);}return mname[v[i]];}
// how much ground lies beyond these cells when the ones in `shut` may not be used; stops at cap. fine: something worth coming for lies beside it
static int beyond(const vector<I>&from,const vector<int>&mark,int id,int cap,bool&sealed,bool&fine){static vector<unsigned short> seen;static int run=0;if((int)seen.size()!=N)seen.assign(N,0);if(++run>65000){run=1;seen.assign(N,0);}vector<I> q(from);for(I i:q)seen[i]=run;int n=0;sealed=true;fine=false;
  for(size_t p=0;p<q.size()&&n<cap;p++){I i=q[p];steps(i,[&](I j){if(seen[j]==run||mark[j]==id)return;seen[j]=run;q.push_back(j);n++;if(wet(j)&&j%ny>=sea-2)sealed=false;});for(int d=0;d<6;d++){I j=d<4?nb(i,d):d==4?i+1:i-1;if(j>=0&&j<N&&(k[j]&FINE)&&!(k[j]&LAMP)&&(mark[j]!=id))fine=true;}} if(!sealed)n=max(n,cap);return n;}
static I low(const vector<I>&q){I b=q[0];for(I i:q)if(i%ny<b%ny)b=i;return b;}
static I mid(const vector<I>&q){double x=0,z=0,y=0;for(I i:q){x+=i/ny%nx;z+=i/ny/nx;y+=i%ny;}x/=q.size();z/=q.size();y/=q.size();I b=q[0];double m=1e18;for(I i:q){double d=pow(i/ny%nx-x,2)+pow(i/ny/nx-z,2)+pow(i%ny-y,2);if(d<m)m=d,b=i;}return b;}
template<class T> static vector<vector<I>> parts(T in,int mode){ // 6 = faces, 26 = corners too
  vector<u8> s(N,0);vector<vector<I>> r;vector<I> st;const size_t BIG=2000000;for(I i=0;i<N;i++)if(!s[i]&&in(i)){vector<I> q;bool big=false;st.assign(1,i);s[i]=1;while(!st.empty()){I e=st.back();st.pop_back();if(!big){q.push_back(e);if(q.size()>BIG){big=true;vector<I>().swap(q);}}int c=e/ny,x=c%nx,z=c/nx,y=e%ny;for(int dz=-1;dz<2;dz++)for(int dx=-1;dx<2;dx++)for(int dy=-1;dy<2;dy++){if(!dx&&!dy&&!dz||mode==6&&abs(dx)+abs(dy)+abs(dz)>1)continue;if(x+dx<0||x+dx>=nx||z+dz<0||z+dz>=nz||y+dy<0||y+dy>=ny)continue;I j=e+(dz*nx+dx)*ny+dy;if(!s[j]&&in(j)){s[j]=1;st.push_back(j);}}}if(!big)r.push_back(move(q));}return r;}

static bool all_low(const vector<I>&q){for(I i:q)if(i%ny>=sea+2)return false;return true;}
int main(int n,char**g){
  FILE*f=fopen(g[2],"r");char b[256];while(fgets(b,256,f)){char m[80],bl[80];int kd,rgb;sscanf(b,"%79s %d %x %79s",m,&kd,&rgb,bl);mname.push_back(string(bl));mrgb.push_back(rgb);}fclose(f);vector<int> mk;f=fopen(g[2],"r");while(fgets(b,256,f)){char m[80],bl[80];int kd,rgb;sscanf(b,"%79s %d %x %79s",m,&kd,&rgb,bl);mk.push_back(kd);}fclose(f);
  f=fopen(g[1],"rb");if(!f)return 2;auto i4=[&]{u8 q[4];if(fread(q,1,4,f)!=4)return 0;return q[0]<<24|q[1]<<16|q[2]<<8|q[3];};int hl=i4();string h(hl,0);if(!fread(&h[0],1,hl,f))return 2;sscanf(h.c_str(),"%d %d %d %d",&nx,&nz,&ny,&sea);N=nx*nz*ny;v.resize(N);tag.resize(N);if(!fread(&v[0],1,N,f)||!fread(&tag[0],1,N,f))return 2;int nb_=i4();for(int i=0;i<nb_;i++){int q=i4();u8 l[2];if(!fread(l,1,2,f))break;string s(l[0]<<8|l[1],0);if(!fread(&s[0],1,s.size(),f))break;ex[q]=s;}fclose(f);
  X0=nx/2;Z0=nz/2;
  if(N>35000000){ // great islands: only the part above the deep, and only where something stands
    int a0=nx,a1=0,b0=nz,b1=0,h1=0;for(int c=0;c<nx*nz;c++)for(int y=ny-1;y>=sea-2;y--)if(v[c*ny+y]&&mk[v[c*ny+y]]!=2){a0=min(a0,c%nx);a1=max(a1,c%nx);b0=min(b0,c/nx);b1=max(b1,c/nx);h1=max(h1,y);break;}
    a0=max(0,a0-6);b0=max(0,b0-6);a1=min(nx-1,a1+6);b1=min(nz-1,b1+6);int y0=max(0,sea-16);h1=min(ny-1,h1+6);int mx=a1-a0+1,mz=b1-b0+1,my=h1-y0+1;vector<u8> p((size_t)mx*mz*my);
    for(int t=0;t<2;t++){vector<u8>&o=t?tag:v;p.assign((size_t)mx*mz*my,0);for(int z=0;z<mz;z++)for(int x=0;x<mx;x++)memcpy(&p[((size_t)z*mx+x)*my],&o[(((size_t)z+b0)*nx+x+a0)*ny+y0],my);o.swap(p);}vector<u8>().swap(p);
    unordered_map<int,string> e2;for(auto&e:ex){int c=e.first/ny,y=e.first%ny-y0,x=c%nx-a0,z=c/nx-b0;if(x<0||z<0||y<0||x>=mx||z>=mz||y>=my)continue;e2[(z*mx+x)*my+y]=e.second;}ex.swap(e2);X0-=a0;Z0-=b0;nx=mx;nz=mz;ny=my;sea-=y0;N=nx*nz*ny;
    for(int c=0;c<nx*nz;c++)if(!v[c*ny])v[c*ny]=1; // what was cut off held it up
  }
  D[0]=ny;D[1]=-ny;D[2]=nx*ny;D[3]=-nx*ny;map<int,string> looks;vector<array<double,3>> starts;{size_t p=h.find('\n')+1;while(p<h.size()){size_t e=h.find('\n',p);if(e==string::npos)e=h.size();string l=h.substr(p,e-p);p=e+1;if(l.compare(0,5,"look=")==0){size_t q=l.find('>');string m=l.substr(5,q-5);FILE*t=fopen(g[2],"r");int id=0;while(fgets(b,256,t)){char mm[80];sscanf(b,"%79s",mm);if(m==mm)looks[id]=l.substr(q+1);id++;}fclose(t);}else{size_t q=l.find('|');string kd=l.substr(0,q);if(q!=string::npos&&(kd=="landing"||kd=="spawn"||kd=="mooring")){double x,y,z;if(sscanf(l.c_str()+q+1,"%lf|%lf|%lf",&x,&y,&z)==3)starts.push_back({x,y,z});}}}}
  int M=mname.size();vector<u8> mp(M),mq(M);for(int i=0;i<M;i++){classify(looks.count(i)?looks[i]:mname[i],mp[i],mq[i],mk[i]);if(mk[i]==4&&mname[i].find("leaves")!=string::npos)mp[i]=LEAF,mq[i]=0;if(looks.count(i))mname[i]=looks[i].substr(looks[i].find(':')+1);}
  isx.assign(N,0);for(auto&e:ex)isx[e.first]=1;gl.resize(256);for(int i=0;i<M;i++)gl[i]=has(mname[i],"glass");raw=mq;a.resize(N);k.resize(N);for(I i=0;i<N;i++){int m=v[i]<M?v[i]:0;a[i]=mp[m];k[i]=mq[m];if(tag[i]==1&&(k[i]&ROCK))k[i]=MADE;if(tag[i]==2){bool w=i%ny<sea&&mk[M>0?0:0]==0;a[i]=w?PASS|WET:PASS;k[i]=0;}} // plants of the preview are not placed in the game
  for(auto&e:ex){u8 p,q;classify(e.second,p,q,0);if(has(e.second,"waterlogged=true")&&(p&PASS))p|=WET;a[e.first]=p;k[e.first]=q;}

  // ---- where a player gets to: from the open sea and from the landing, steps of one block, swimming, ladders, falls of three
  vector<u8> R(N,0);{vector<I> q;auto add=[&](I i){if(i>=0&&i<N&&!R[i]&&stands(i)){R[i]=1;q.push_back(i);}};for(int c=0;c<nx*nz;c++){int x=c%nx,z=c/nx;if(x<2||z<2||x>nx-3||z>nz-3)add(c*ny+sea-1);}for(auto&s:starts){int x=(int)floor(s[0]+X0),z=(int)floor(s[2]+Z0);if(x<0||z<0||x>=nx||z>=nz)continue;for(int y=max(1,(int)s[1]+sea-2);y<min(ny-2,(int)s[1]+sea+3);y++)add((z*nx+x)*ny+y);}
    for(size_t p=0;p<q.size();p++)steps(q[p],[&](I j){if(!R[j]){R[j]=1;q.push_back(j);}});}

  // ---- A1 flights of steps
  {vector<int> mark(N,0);int id=0;struct Fl{int d;vector<I> cells,bot,top;bool sure;};vector<Fl> fl;
    vector<int> ch(N,-1);for(int d=0;d<4;d++){if(d)fill(ch.begin(),ch.end(),-1);struct Ch{vector<I> c;I b,t;int fine;bool loose;};vector<Ch> cs;
      auto nextup=[&](I i,vector<I>&way)->I{way.clear();I e=i;for(int s=0;s<3;s++){I q=nb(e,d);if(q<0)return -1;I j=-1;for(int dy=1;dy>=0;dy--)if(stands(q+dy)&&!wet(q+dy)){int r=h2(q+dy)-h2(e);if(r>=0&&r<=2){j=q+dy;break;}}if(j<0||(j%ny>e%ny&&!pass(e+2)))return -1;way.push_back(j);if(h2(j)>h2(e))return j;e=j;}return -1;};
      (void)0;
      for(I i=ny;i<N;i++){if(!stands(i)||wet(i)||(a[i]&CLIMB)||ch[i]>=0)continue;I pr=nb(i,d^1);bool begins=true;if(pr>=0){for(int dy=0;dy>=-1;dy--)if(stands(pr+dy)&&!wet(pr+dy)){int r=h2(i)-h2(pr+dy);if(r>0&&r<=2){vector<I> w;/*a riser right behind: only a start if that one is no made step*/ if((k[i-1]|k[i])&(MADE|ROCK)&&!((k[i-1]|k[i])&SOIL))begins=false;}}}
        vector<I> w;I j=nextup(i,w);if(j<0||w.size()!=1)continue;/*bottom cell stands right before the first riser*/ if(!begins)continue;Ch c;c.b=i;c.c.push_back(i);c.fine=0;I e=i;int soil=0;while((j=nextup(e,w))>=0){bool ok=true;for(I q:w){I u=(a[q]&(HALF|THIN))?q:q-1;if(k[u]&SOIL&&!(k[u]&MADE))soil++,ok=false;if(k[u]&STAIR||k[u]&MADE&&(ex.count(u)||!(raw[v[u]]&ROCK)))c.fine++;}if(!ok&&h2(j)-h2(i)<8&&soil>0)break;if(!ok)break;for(I q:w)c.c.push_back(q);e=j;}
        c.t=e;if(h2(e)-h2(i)<6)continue;c.loose=c.fine*2<(int)c.c.size();for(I q:c.c)if(ch[q]<0)ch[q]=cs.size();cs.push_back(move(c));}
      // side by side: one flight
      vector<int> up(cs.size());for(size_t i=0;i<up.size();i++)up[i]=i;auto root=[&](int i){while(up[i]!=i)i=up[i]=up[up[i]];return i;};for(size_t i=0;i<cs.size();i++)for(I q:cs[i].c)for(int s=0;s<4;s++){if(s/2==d/2)continue;I e=nb(q,s);if(e<0)continue;for(int dy=-1;dy<2;dy++){if(e%ny+dy<0||e%ny+dy>=ny)continue;int o=ch[e+dy];if(o>=0&&abs(h2(e+dy)-h2(q))<=1)up[root(o)]=root(i);}}
      map<int,vector<int>> gr;for(size_t i=0;i<cs.size();i++)gr[root(i)].push_back(i);
      for(auto&e:gr){Fl q;q.d=d;int same=0,loose=0;map<int,int> hb;for(int i:e.second){hb[h2(cs[i].b)*1000+(int)cs[i].c.size()]++;loose+=cs[i].loose;q.cells.insert(q.cells.end(),cs[i].c.begin(),cs[i].c.end());q.bot.push_back(cs[i].b);q.top.push_back(cs[i].t);}for(auto&x:hb)same=max(same,x.second);q.sure=loose*2<(int)e.second.size();if(!q.sure){ // plain rock: only what is cut as evenly as a stair, side by side with the same foot and the same length
        map<int,vector<int>> ev;for(int i:e.second)ev[h2(cs[i].b)*1000+(int)cs[i].c.size()].push_back(i);
        Fl bw;int br=0;for(auto&g:ev){if(g.second.size()<3)continue;int rs=h2(cs[g.second[0]].t)-h2(cs[g.second[0]].b);if(rs<=br)continue;Fl w;w.d=d;w.sure=false;map<string,int> nm;int t=0,m=0;for(int i:g.second){w.cells.insert(w.cells.end(),cs[i].c.begin(),cs[i].c.end());w.bot.push_back(cs[i].b);w.top.push_back(cs[i].t);}for(I i:w.cells){I u=(a[i]&(HALF|THIN))?i:i-1;t++;m=max(m,++nm[name(u)]);}
          int c0=1<<30,c1=0,f0=1<<30,f1=0;for(I i:w.bot){int u=d<2?i/ny/nx:i/ny%nx,f=d<2?i/ny%nx:i/ny/nx;c0=min(c0,u);c1=max(c1,u);f0=min(f0,f);f1=max(f1,f);}if(m*5<t*4||f1!=f0||c1-c0+1!=(int)w.bot.size())continue;br=rs;w.cells=q.cells;bw=move(w);}if(br)fl.push_back(move(bw));
        continue;}fl.push_back(move(q));}
    }
    const char*DN[]={"east","west","south","north"};
    for(auto&q:fl){id++;for(I i:q.cells)mark[i]=id;for(I i:q.bot)mark[i]=id;int lo=1<<30,hi=0;for(I i:q.bot)lo=min(lo,h2(i));for(I i:q.top)hi=max(hi,h2(i));vector<I> bot,top;for(I i:q.bot)if(h2(i)<=lo+2)bot.push_back(i);for(I i:q.top)if(h2(i)>=hi-2)top.push_back(i);
      int reach=0;for(I i:q.cells)reach+=R[i];bool sb,fb,st,ft;int nbt=beyond(bot,mark,id,40,sb,fb),ntp=beyond(top,mark,id,40,st,ft);bool badb=nbt<24&&!fb,badt=ntp<24&&!ft;if(!badb&&!badt)continue;set<int> wd;for(I i:q.bot)wd.insert((q.d<2?i/ny/nx:i/ny%nx));int rise=(hi-lo)/2;
      // a roof: nobody gets there and one end is a ridge, the other the eaves
      bool roof=!reach&&!(badb&&!badt&&q.sure&&ntp>=40);int sev=roof?4:reach?1:2;if(roof)continue;if(!q.sure&&sev<3&&(int)wd.size()<5)sev=3;{int fine=0;for(I i:q.cells)if(k[(a[i]&(HALF|THIN))?i:i-1]&STAIR)fine++;if((int)wd.size()==1&&fine*2<(int)q.cells.size())continue;}
      {int ho=0;for(I i:q.cells){int g=0;for(int y=2;y<7&&(i-y)%ny>1;y++)if(pass(i-y)&&!wet(i-y))g++;if(g>1)ho++;}if((int)wd.size()>11&&rise<6&&sev<3)sev=3;if(ho*2>(int)q.cells.size()&&(int)wd.size()>4)sev=4;}char s[300];I at=mid(badb?bot:top);int around=0,air=0;for(I i:badb?bot:top)for(int d=0;d<4;d++){I e=nb(i,d);if(e<0||mark[e]==id)continue;if(!pass(e)||!pass(e+1))around++;else if(!stands(e)&&!(a[e-1]&FLOOR))air++;}
      snprintf(s,300,"%s up %s, %d high, %d wide%s: the %s end leads nowhere (%d blocks of ground beyond, %s)%s",(int)wd.size()>11&&rise<6?"stepped roof or very wide steps":"stairs",DN[q.d],rise,(int)wd.size(),reach?"":", not reached on foot",badb&&badt?"lower and the upper":badb?"lower":"upper",badb?nbt:ntp,around>=air?"closed in by walls or soil":"open drop",badb&&badt?" both ends":"");out("A1",sev,at,q.cells.size(),s);}
    // ladders
    auto L=parts([&](I i){return (a[i]&CLIMB)&&(k[i]&FINE);},6);for(auto&q:L){if(q.size()<3)continue;id++;for(I i:q)mark[i]=id;I lo=low(q),hi=lo;for(I i:q)if(i%ny>hi%ny)hi=i;bool s1,f1,s2,f2;vector<I> A,B;for(I i:q){if(i%ny<=lo%ny+1)A.push_back(i);if(i%ny>=hi%ny-1)B.push_back(i);}if(pass(hi+1)&&hi%ny<ny-3){B.push_back(hi+1);}int nl=beyond(A,mark,id,30,s1,f1),nh=beyond(B,mark,id,30,s2,f2);bool r=false;for(I i:q)r|=R[i];
      if(nl<4&&!f1)out("A1",r?1:2,lo,q.size(),"ladder: no way off at the bottom");if(nh<4&&!f2)out("A1",r?1:2,hi,q.size(),"ladder: no way off at the top");if(!r&&nl>=4&&nh>=4)out("A1",3,lo,q.size(),"ladder nobody gets to on foot (secret? then fine)");}
  }

  // ---- A2 boats in walls, trees in houses, soil in rooms
  {auto wood=[&](I i){return (k[i]&WOOD)&&(k[i]&MADE)&&!(a[i]&PASS)&&tag[i]!=2;};auto stone=[&](I i){return (a[i]&SOLID)&&!(k[i]&(WOOD|WOOL|FINE))&&(k[i]&(MADE|ROCK|SOIL));};
    auto W=parts([&](I i){return (k[i]&WOOL)&&(a[i]&SOLID)&&i%ny>=sea;},26);set<I> done;
    for(auto&w:W){if(w.size()<8)continue; // a sail: look for the mast beside or under it, follow it down to the deck
      I m=-1;for(I i:w){for(int d=0;d<5&&m<0;d++){I e=d<4?nb(i,d):i-1;if(e>=0&&wood(e)&&wood(e-1)&&wood(e-2)&&!wood(nb(e,0)<0?e:nb(e,0)))m=e;}if(m>=0)break;}if(m<0)continue;while(m%ny>1&&wood(m-1)&&name(m-1)==name(m))m--;I base=m-1;if(!wood(base))base=m; // hull: the planks the mast stands on
      string hn;map<string,int> cnt;for(int dz=-2;dz<3;dz++)for(int dx=-2;dx<3;dx++)for(int dy=-3;dy<3;dy++){I j=m+(dz*nx+dx)*ny+dy;if(j>=0&&j<N&&wood(j)&&has(name(j),"planks"))cnt[name(j)]++;}int bc=0;for(auto&e:cnt)if(e.second>bc)bc=e.second,hn=e.first;if(hn.empty())continue;string fam=hn.substr(0,hn.find("_planks"));
      I s0=-1;for(int r=0;r<4&&s0<0;r++)for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++)for(int dy=-3;dy<3;dy++){I j=m+(dz*nx+dx)*ny+dy;if(j>=0&&j<N&&wood(j)&&name(j)==hn)s0=j;}if(s0<0||done.count(s0))continue;vector<I> q{s0};set<I> in{s0};for(size_t p=0;p<q.size()&&q.size()<6000;p++){I e=q[p];int x=e/ny%nx,z=e/ny/nx,y=e%ny;for(int dz=-1;dz<2;dz++)for(int dx=-1;dx<2;dx++)for(int dy=-1;dy<2;dy++){if(x+dx<0||x+dx>=nx||z+dz<0||z+dz>=nz||y+dy<0||y+dy>=ny)continue;I j=e+(dz*nx+dx)*ny+dy;if(!in.count(j)&&wood(j)&&has(name(j),fam.c_str())){in.insert(j);q.push_back(j);}}}
      int wt=0;for(I i:q)for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&wet(e))wt++;}if(wt<8)continue;for(I i:q)done.insert(i);
      // pieces of the same hull across a wall count too
      vector<I> hit;int both=0;for(I i:q){if(i%ny<sea-1)continue;for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&stone(e)){hit.push_back(e);break;}}}set<I> uh(hit.begin(),hit.end());for(I e:uh)for(int ax=0;ax<4;ax+=2){bool p1=false,p2=false;for(int r=1;r<4;r++){I x=e+D[ax]*r,y=e+D[ax+1]*r;if(x>=0&&x<N&&in.count(x))p1=true;if(y>=0&&y<N&&in.count(y))p2=true;}if(p1&&p2){both++;break;}}
      int sail=0;for(I i:w)for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&stone(e)){sail++;break;}}
      if(uh.size()>=3){char s[200];snprintf(s,200,"boat (%d blocks of %s) stuck in stone: %d blocks of wall or rock touch the hull above water",(int)q.size(),hn.c_str(),(int)uh.size());out("A2",both>2||uh.size()>8?1:2,mid(hit),uh.size(),s);}if(sail>1)out("A2",sail>5?1:2,mid(w),sail,"sail cuts into a wall or rock");
    }
    auto T=parts([&](I i){if(tag[i]==2)return false;bool leaf=a[i]&LEAF;if(!leaf)return false;int m=0;for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&(k[e]&MADE)&&(a[e]&SOLID)&&!(k[e]&FINE)&&!has(name(e),"log")&&!has(name(e),"stem")&&!has(name(e),"wood"))m++;}if((k[i+1]&MADE)&&(a[i+1]&SOLID)&&!has(name(i+1),"log"))m++;return m>=2;},26);for(auto&q:T)if(q.size()>=4)out("A2",3,mid(q),q.size(),"leaves grow into a building");
    // soil on the floor of a roofed and walled room
    auto S=parts([&](I i){if(!stands(i)||wet(i)||!(k[i-1]&SOIL)||has(name(i-1),"path")||has(name(i-1),"gravel")||has(name(i-1),"farmland")||has(name(i-1),"moss"))return false;bool r=false;for(int y=2;y<14&&i%ny+y<ny;y++)if(a[i+y]&SOLID){r=k[i+y]&MADE;break;}if(!r)return false;int w=0;for(int d=0;d<4;d++){I e=i+1;for(int s=0;s<10;s++){e=nb(e,d);if(e<0)break;if(a[e]&SOLID){if(k[e]&MADE)w++;break;}}}return w>=3;},26);for(auto&q:S)if(q.size()>=3)out("A2",3,mid(q),q.size(),"soil on the floor of a built room: "+name(mid(q)-1));
  }

  // ---- A3 doors and windows
  for(auto&e:ex){const string&s=e.second;I i=e.first;if(has(s,"_door[")&&has(s,"half=lower")){int fd=has(s,"facing=east")?0:has(s,"facing=west")?1:has(s,"facing=south")?2:3;for(int t=0;t<2;t++){I o=nb(i,t?fd:fd^1);if(o<0)continue;const char*w=t?"far side":"near side";if(!pass(o)||!pass(o+1)){out("A3",1,i,1,string("door opens against ")+name(pass(o)?o+1:o)+" on its "+w);continue;}int dr=0;while(dr<12&&(o-dr)%ny>1&&!stands(o-dr))dr++;if(dr>1)out("A3",dr>3?1:2,i,1,string("door opens over a drop of ")+to_string(dr)+" on its "+w);}if(!R[i])out("A3",2,i,1,"door nobody gets to on foot");}}
  {auto G=parts([&](I i){return (a[i]&SOLID)&&(isx[i]?has(name(i),"glass"):gl[v[i]]);},26);for(auto&q:G){int bl=0,so=0;for(I i:q){for(int ax=0;ax<4;ax+=2){I x=nb(i,ax),y=nb(i,ax+1);if(x<0||y<0)continue;bool gx=has(name(x),"glass"),gy=has(name(y),"glass");bool ox=pass(x),oy=pass(y),kx=!ox&&!gx,ky=!oy&&!gy;if(ox!=oy&&(kx||ky)){bl++;if(k[kx?x:y]&(SOIL|ROCK))so++;}}}if(bl&&bl*2>=(int)q.size()&&q.size()<60)out("A3",so?2:4,mid(q),q.size(),so?"window looks into soil or rock":"window with a block right before it");}}

  // ---- A4 loose, stray, unsupported
  {auto firm=[&](I i){return (a[i]&(SOLID|LEAF))||((k[i]&MADE)&&!wet(i)&&a[i]!=0&&(a[i]&(HALF|THIN|CLIMB|PASS)));};auto F=parts([&](I i){return firm(i)&&tag[i]!=2;},6);for(auto&q:F){if(low(q)%ny==0)continue;map<string,int> nm;int corner=0;for(I i:q)nm[name(i)]++;string t;for(auto&e:nm){if(t.size()<70)t+=(t.empty()?"":", ")+e.first+" "+to_string(e.second);}set<I> in(q.begin(),q.end());int plant=0;for(I i:q){int x=i/ny%nx,z=i/ny/nx;for(int dz=-1;dz<2;dz++)for(int dx=-1;dx<2;dx++)for(int dy=-1;dy<2;dy++){if(x+dx<0||x+dx>=nx||z+dz<0||z+dz>=nz||i%ny+dy<0||i%ny+dy>=ny)continue;I j=i+(dz*nx+dx)*ny+dy;if(!in.count(j)&&firm(j)&&tag[j]!=2)corner++;if(tag[j]==2&&v[j])plant++;}}{int lv=0;for(I i:q)for(int d=0;d<5;d++){I e=d<4?nb(i,d):i-1;if(e>=0&&name(e)=="lava")lv++;}if(lv>1)continue;}bool lf=a[q[0]]&LEAF;if(lf&&corner)continue;{int wb=0;for(I i:q)if(i%ny==sea-1&&!(a[i]&PASS))for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&wet(e))wb++;}if(wb>=8&&q.size()>=30&&(k[q[0]]&WOOD))continue;}bool sm=true;for(I i:q)if(i%ny>=sea-1||!has(name(i),"coral"))sm=false;if(sm&&q.size()<9)continue;out("A4",corner?(q.size()>3?3:4):q.size()>3?1:2,mid(q),q.size(),string(corner?"holds only by corners: ":plant?"floats free once the preview's own plants are gone: ":"floats free: ")+t+(all_low(q)?" (at or under the water line)":""));}
    int stray=0;I at=0;for(I i=1;i<N-1;i++)if((k[i]&(MADE|WOOL))&&(a[i]&SOLID)&&!(k[i]&(FINE|LAMP))&&i%ny>=sea&&(k[i-1]&SOIL)&&!(k[i-1]&MADE)&&(a[i-1]&SOLID)&&pass(i+1)){bool al=true;int x=i/ny%nx,z=i/ny/nx;for(int dz=-1;dz<2;dz++)for(int dx=-1;dx<2;dx++){if(!dx&&!dz)continue;if(x+dx<0||x+dx>=nx||z+dz<0||z+dz>=nz)continue;I j=i+(dz*nx+dx)*ny;if((k[j]&(MADE|WOOL))||(k[j-1]&MADE)||(k[j+1]&MADE))al=false;}if(al){if(!(raw[v[i]]&ROCK)){stray++;at=i;}if(stray<=6)out("A4",(raw[v[i]]&ROCK)?4:3,i,1,"single "+name(i)+" on the lawn");}}if(stray>6)out("A4",2,at,stray,"many single worked blocks strewn on the ground");
  }

  // ---- A5 decks over water, bridges
  {auto deck=[&](I i){if(!stands(i)||wet(i)||i%ny<sea)return false;I u=(a[i]&(HALF|THIN))?i:i-1;if(!(k[u]&MADE))return false;int e=0;for(int y=1;y<4&&u-y>0;y++)if(pass(u-y))e++;return e>=2;};
    vector<u8> s(N,0);for(I i=0;i<N;i++)if(!s[i]&&deck(i)){vector<I> q{i};s[i]=1;for(size_t p=0;p<q.size();p++)for(int d=0;d<4;d++)for(int dy=-1;dy<2;dy++){I e=nb(q[p],d);if(e<0)continue;e+=dy;if(!s[e]&&deck(e)){s[e]=1;q.push_back(e);}}if(q.size()<8)continue;int over=0,wd=0,hi=0;for(I j:q){I u=j-1;int y=0;while(u>0&&y<8&&!wet(u)){u--;y++;}if(wet(u))over++;I w=(a[j]&(HALF|THIN))?j:j-1;if(k[w]&WOOD)wd++;hi=max(hi,j%ny-sea);}{int ir=0;for(I j:q){string nn=name((a[j]&(HALF|THIN))?j:j-1);if(has(nn,"iron")||has(nn,"chain")||has(nn,"copper")||has(nn,"gold"))ir++;}if(ir*2>(int)q.size())continue;}if(over*2<(int)q.size()||wd*2<(int)q.size()&&q.size()<12)continue;
      set<I> in(q.begin(),q.end());vector<I> land;bool r=false;for(I j:q){r|=R[j]>0;steps(j,[&](I e){if(!in.count(e)&&!wet(e)&&abs(e%ny-j%ny)<=1)land.push_back(e);});}bool boat=false;for(I j:q){for(int y=1;y<20&&j%ny+y<ny;y++)if(k[j+y]&WOOL)boat=true;if(boat)break;}
      if(land.empty()&&!boat)out("A5",r?1:2,mid(q),q.size(),string(wd*2>(int)q.size()?"pier or plank deck":"deck")+" over water does not join any ground within a step");else if(!r&&!boat&&q.size()>12)out("A5",3,mid(q),q.size(),"deck over water nobody gets to on foot");}
  }

  // ---- A6 pits and sawn faces
  {vector<int> H(nx*nz),fillv(nx*nz,1<<30);vector<int> top(nx*nz);for(int c=0;c<nx*nz;c++){int y=ny-1;while(y>0&&!(a[c*ny+y]&(SOLID|FLOOR)))y--;H[c]=y;} set<pair<int,int>> q;for(int c=0;c<nx*nz;c++){int x=c%nx,z=c/nx;if(!x||!z||x==nx-1||z==nz-1){fillv[c]=max(H[c],sea-1);q.insert({fillv[c],c});}}int dd[4]={1,-1,nx,-nx};while(!q.empty()){auto t=*q.begin();q.erase(q.begin());int c=t.second,x=c%nx,z=c/nx;for(int d=0;d<4;d++){if(d==0&&x==nx-1||d==1&&!x||d==2&&z==nz-1||d==3&&!z)continue;int e=c+dd[d],w=max(t.first,max(H[e],sea-1));if(w<fillv[e]){q.erase({fillv[e],e});fillv[e]=w;q.insert({w,e});}}}
    vector<u8> s(nx*nz,0);for(int c=0;c<nx*nz;c++)if(!s[c]&&fillv[c]-H[c]>=3&&!wet(c*ny+min(H[c]+1,ny-1))){vector<int> p{c};s[c]=1;for(size_t e=0;e<p.size();e++)for(int d=0;d<4;d++){int j=p[e]+dd[d];if(j<0||j>=nx*nz||s[j]||fillv[j]-H[j]<3||wet(j*ny+min(H[j]+1,ny-1)))continue;s[j]=1;p.push_back(j);}if(p.size()<4||p.size()>400)continue;int x0=nx,x1=0,z0=nz,z1=0,lo=ny,soil=0,wall=0;set<int> in(p.begin(),p.end());for(int e:p){x0=min(x0,e%nx);x1=max(x1,e%nx);z0=min(z0,e/nx);z1=max(z1,e/nx);lo=min(lo,H[e]);for(int d=0;d<4;d++){int j=e+dd[d];if(in.count(j))continue;for(int y=H[e]+1;y<=min(H[j],H[e]+4);y++){wall++;if(!(k[j*ny+y]&(MADE|WOOD)))soil++;}}}
      double fr=p.size()/double((x1-x0+1)*(z1-z0+1));if(wall==0||soil*3<wall||fr<.7)continue;int b=p[0];for(int e:p)if(H[e]==lo)b=e;char t[200];snprintf(t,200,"square pit %d by %d, %d deep, open to the sky, walls of %s",x1-x0+1,z1-z0+1,fillv[b]-H[b],soil*10>wall*8?"bare soil or rock":"soil and masonry");out("A6",R[b*ny+H[b]+1]?1:2,b*ny+H[b]+1,p.size(),t);}
    // straight upright faces of soil or rock, seen from open air
    for(int d=0;d<4;d++){auto face=[&](I i){if(i%ny<sea)return false;I o=nb(i,d);return o>=0&&(k[i]&(SOIL|ROCK))&&!(k[i]&MADE)&&tag[i]==0&&(a[i]&SOLID)&&pass(o)&&!wet(o)&&!(a[o]&CLIMB)&&(k[i-1]&(SOIL|ROCK));};int al=d<2?nx*ny:ny,L=d<2?nz:nx;vector<u8> z(N,0);for(I i=0;i<N;i++){if(z[i]||!face(i))continue;int c=i/ny;int p=d<2?c/nx:c%nx;int ht=0;while(i%ny+ht<ny-1&&face(i+ht))ht++;if(ht<3)continue;int wd=0;while(p+wd<L){bool ok=true;for(int y=0;y<3;y++)if(!face(i+wd*al+y)||z[i+wd*al+y])ok=false;if(!ok)break;wd++;}if(wd<9)continue;int hh=3;for(;i%ny+hh<ny-1;hh++){int n1=0;for(int w=0;w<wd;w++)n1+=face(i+w*al+hh);if(n1*10<wd*8)break;}for(int w=0;w<wd;w++)for(int y=-2;y<hh+6;y++){I j=i+w*al+y;if(j>=0&&j<N)z[j]=1;}bool so=k[i+hh/2+(wd/2)*al]&SOIL;char t[160];snprintf(t,160,"sawn face, %d wide and %d high, of bare %s",wd,hh,name(i+hh/2+(wd/2)*al).c_str());out("A6",so&&hh>3?2:so||wd>13&&hh>4?3:4,i+(wd/2)*al+hh/2,wd*hh,t);}}
  }

  // ---- A7 closed rooms, chests out of reach, signs against walls
  {auto O=parts([&](I i){return pass(i)&&!wet(i);},6);for(auto&q:O){if(q.size()<12||q.size()>20000)continue;bool r=false;int made=0;for(I i:q){if(R[i])r=true;for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&(k[e]&MADE)&&(a[e]&SOLID))made++;}}if(r||made<8)continue;int st=0;bool fine=false;for(I i:q){st+=stands(i);for(int d=0;d<4;d++){I e=nb(i,d);if(e>=0&&(k[e]&FINE))fine=true;}}if(st<3)continue;out("A7",fine?1:st>12?2:3,low(q),q.size(),fine?"furnished room with no way in":"hollow with built walls and no way in");}
    for(I i=1;i<N-1;i++){if(!(k[i]&FINE))continue;bool ch=has(name(i),"chest")&&!has(name(i),"chestn")||name(i)=="barrel";if(!ch&&!(k[i]&FINE&&(has(name(i),"sign")||name(i)=="lectern")))continue;bool r=false;int x=i/ny%nx,z=i/ny/nx;for(int dz=-3;dz<4&&!r;dz++)for(int dx=-3;dx<4&&!r;dx++)for(int dy=-4;dy<4;dy++){if(x+dx<0||x+dx>=nx||z+dz<0||z+dz>=nz||i%ny+dy<0||i%ny+dy>=ny)continue;if(R[i+(dz*nx+dx)*ny+dy]){r=true;break;}}if(!r)out("A7",ch&&name(i)!="barrel"?1:2,i,1,name(i)+" out of reach on foot");if(ch&&(a[i+1]&SOLID)&&!(k[i+1]&(STAIR|FINE))&&name(i)=="chest")out("A7",2,i,1,"chest cannot open: "+name(i+1)+" right above");}
  }

  // ---- B speckle: single blocks of a very different colour in a wall
  {long fc=0,sp=0;map<string,int> nm;map<string,I> at;for(I i=1;i<N-1;i++){if(i%ny<sea+1||!(k[i]&(MADE|SOIL|ROCK))||!(a[i]&SOLID)||isx[i])continue;for(int d=0;d<4;d++){I o=nb(i,d);if(o<0||!pass(o))continue;I s1=nb(i,d<2?2:0),s2=nb(i,d<2?3:1);if(s1<0||s2<0)break;I q[4]={s1,s2,i-1,i+1};int far=0,mw=0;for(I e:q){if(!(a[e]&SOLID))continue;if(k[e]&MADE)mw++;int c1=mrgb[v[i]],c2=mrgb[v[e]];if(v[i]!=v[e]&&abs((c1>>16&255)-(c2>>16&255))+abs((c1>>8&255)-(c2>>8&255))+abs((c1&255)-(c2&255))>150)far++;}if(mw<3)break;fc++;if(far==4){sp++;nm[name(i)]++;at[name(i)]=i;}break;}}
    if(fc>400&&sp*100>fc){string t,b;int m=0;for(auto&e:nm){if(e.second>m)m=e.second,b=e.first;}char s[200];snprintf(s,200,"noise-like speckle: %ld of %ld wall blocks stand alone in a very different colour, most %s (%d)",sp,fc,b.c_str(),m);out("B",sp*40>fc?2:3,at[b],sp,s);}}
}

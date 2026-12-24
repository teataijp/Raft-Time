#include <math.h>
#include <stdint.h>
#include <stdlib.h>
typedef uint8_t u8;
static inline uint32_t hs(int x,int y,int z,uint32_t s){uint32_t a=x*374761393u+y*668265263u+z*2246822519u+s*3266489917u;a=(a^(a>>13))*1274126177u;a^=a>>16;a*=2654435761u;return a^(a>>15);}
static inline float hf(int x,int y,int z,uint32_t s){return hs(x,y,z,s)/4294967296.f;}
static float vn3(float x,float y,float z,uint32_t s){int i=floorf(x),j=floorf(y),k=floorf(z);float a=x-i,b=y-j,c=z-k;a=a*a*(3-2*a);b=b*b*(3-2*b);c=c*c*(3-2*c);
 float q=0;for(int u=0;u<2;u++)for(int v=0;v<2;v++)for(int w=0;w<2;w++)q+=hf(i+u,j+v,k+w,s)*(u?a:1-a)*(v?b:1-b)*(w?c:1-c);return q;}
// out[nz][nx][ny], range -1..1
void fbm3(float*o,int nx,int ny,int nz,float sx,float sy,float sz,int oct,uint32_t seed,float ox,float oy,float oz){
#pragma omp parallel for schedule(dynamic,4)
 for(int z=0;z<nz;z++)for(int x=0;x<nx;x++)for(int y=0;y<ny;y++){float t=0,n=0,a=.5,f=1;for(int q=0;q<oct;q++){t+=a*vn3((x+ox)/sx*f,(y+oy)/sy*f,(z+oz)/sz*f,seed+17*q);n+=a;a*=.5;f*=2;}o[((long)z*nx+x)*ny+y]=t/n*2-1;}}
typedef struct{int nx,ny,nz,sea;const u8*v;const float*pal;const u8*kind;}G; // kind:0 air 1 solid 2 fluid 3 emissive 4 glassy(leaf-like, no AO)
static inline u8 at(const G*g,int x,int y,int z){if(x<0||z<0||x>=g->nx||z>=g->nz||y>=g->ny)return 0;if(y<0)return 1;return g->v[((long)z*g->nx+x)*g->ny+y];}
static float shadow(const G*g,float px,float py,float pz,const float*s,int maxd){ // DDA to the sun
 int x=floorf(px),y=floorf(py),z=floorf(pz),sx=s[0]>0?1:-1,sz=s[2]>0?1:-1;float tx=((sx>0?x+1:x)-px)/s[0],ty=((y+1)-py)/s[1],tz=((sz>0?z+1:z)-pz)/s[2],dx=fabsf(1/s[0]),dy=1/s[1],dz=fabsf(1/s[2]);
 for(int i=0;i<maxd;i++){if(tx<ty&&tx<tz){x+=sx;tx+=dx;}else if(ty<tz){y++;ty+=dy;}else{z+=sz;tz+=dz;}if(y>=g->ny||x<0||z<0||x>=g->nx||z>=g->nz)return 1;u8 m=at(g,x,y,z);if(m&&g->kind[m]!=2&&g->kind[m]!=3)return 0;}return 1;}
// orthographic view. yaw/pitch in radians; cx,cy,cz = look-at; scale = px per block
void render(int nx,int ny,int nz,int sea,const u8*v,const float*pal,const u8*kind,u8*out,int W,int H,float yaw,float pitch,float cx,float cy,float cz,float scale,const float*sun,const float*deep,const float*shal,const float*suncol,const float*ambcol,float clarity,int glow){
 G g={nx,ny,nz,sea,v,pal,kind};float cyw=cosf(yaw),syw=sinf(yaw),cp=cosf(pitch),sp=sinf(pitch);
 float R[3]={cyw,0,syw},F[3]={-syw*cp,-sp,cyw*cp},U[3]={-syw*sp,cp,cyw*sp};
#pragma omp parallel for schedule(dynamic,4)
 for(int j=0;j<H;j++)for(int i=0;i<W;i++){
  float a=(i+.5f-W/2.f)/scale,b=(H/2.f-j-.5f)/scale;float o[3]={cx+R[0]*a+U[0]*b,cy+U[1]*b,cz+R[2]*a+U[2]*b};
  float t0=(o[1]-(ny+.01f))/sp; // start on the top plane of the grid
  float p[3]={o[0]+F[0]*t0,ny+.01f,o[2]+F[2]*t0};
  float col[3]={0,0,0},tr[3]={1,1,1};int done=0;float seaT=(p[1]-sea)/sp;float sxp=p[0]+F[0]*seaT,szp=p[2]+F[2]*seaT;
  // clip to box in x,z
  float te=0,tx1=1e9;for(int q=0;q<3;q+=2){float n=q?nz:nx,ta=(0-p[q])/F[q],tb=(n-p[q])/F[q];if(ta>tb){float w=ta;ta=tb;tb=w;}if(ta>te)te=ta;if(tb<tx1)tx1=tb;}
  float tend=(ny)/sp;if(te<tx1&&te<tend&&p[1]+F[1]*te>=sea-.02f){
   te+=1e-3f;float q[3]={p[0]+F[0]*te,p[1]+F[1]*te,p[2]+F[2]*te};int x=floorf(q[0]),y=floorf(q[1]),z=floorf(q[2]),sx=F[0]>0?1:-1,sz=F[2]>0?1:-1;
   float dx=fabsf(1/F[0]),dy=fabsf(1/F[1]),dz=fabsf(1/F[2]),tx=((sx>0?x+1:x)-q[0])/F[0],ty=(y-q[1])/F[1],tz=((sz>0?z+1:z)-q[2])/F[2],t=0;int ax=1;float wet=-1;
   while(y>=0){if(x>=0&&z>=0&&x<nx&&z<nz&&y<ny){u8 m=v[((long)z*nx+x)*ny+y];if(m){int k=kind[m];
      if(k==2){if(wet<0){wet=t;float h[3]={q[0]+F[0]*t,q[1]+F[1]*t,q[2]+F[2]*t};float r=vn3(h[0]/5,0,h[2]/3,5)*.6f+vn3(h[0]/17,0,h[2]/11,6)*.4f;float sh=shadow(&g,h[0]-F[0]*.01f,h[1]+.02f,h[2],sun,260);float sp_=r>.78f?.05f*sh:0;for(int c=0;c<3;c++){col[c]+=tr[c]*((.10f*(ambcol[c]+.4f*suncol[c]*sh))+sp_);tr[c]*=.88f;}}}
      else{float d=wet>=0?t-wet:0;const float*P=pal+3*m;float h[3]={q[0]+F[0]*t,q[1]+F[1]*t,q[2]+F[2]*t};float N[3]={0,0,0};N[ax]=ax==0?-sx:ax==2?-sz:1;float jt=.93f+.14f*hf(x,y,z,9);float c0[3];
       if(k==3){for(int c=0;c<3;c++)c0[c]=P[c]*(1.02f+.15f*(jt-1)*3);}
       else{float e[3]={h[0]+N[0]*.01f,h[1]+N[1]*.01f,h[2]+N[2]*.01f};float nl=N[0]*sun[0]+N[1]*sun[1]+N[2]*sun[2];float sh=nl>0?shadow(&g,e[0],e[1],e[2],sun,320):0;
        int bx=x+(ax==0?-sx:0),by=y+(ax==1),bz=z+(ax==2?-sz:0);float oc=0,wt=0,gl=0;for(int u=-2;u<=2;u++)for(int w=-2;w<=2;w++){int X=bx+(ax==0?0:u),Y=by+(ax==1?0:(ax==0?u:w)),Z=bz+(ax==2?0:w);if(ax==2){X=bx+u;Y=by+w;Z=bz;}float ww=1.f/(1+u*u+w*w);u8 mm=at(&g,X,Y,Z);wt+=ww;if(mm){if(kind[mm]==3)gl+=ww;else if(kind[mm]!=2)oc+=ww;}}
        float ao=1-.75f*oc/wt;if(glow){for(int u=1;u<=7;u+=2)for(int s=0;s<6;s++){int d6[6][3]={{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,1,0},{0,-1,0}};u8 mm=at(&g,bx+d6[s][0]*u,by+d6[s][1]*u,bz+d6[s][2]*u);if(mm&&kind[mm]==3)gl+=.5f/u;}}
        float sky=.55f+.45f*N[1]+(ax==1?0:.18f);for(int c=0;c<3;c++)c0[c]=P[c]*jt*(suncol[c]*fmaxf(nl,0)*sh+ambcol[c]*sky*ao)+P[c]*fminf(gl,1.5f)*(c==0?.75f:c==1?.45f:.18f);}
       if(wet>=0){float dep=d*sp;{float hx=q[0]+F[0]*wet,hz=q[2]+F[2]*wet;float ed=fminf(fminf(hx,nx-hx),fminf(hz,nz-hz));ed=fminf(fmaxf((ed-3)/16,0),1);dep=dep/fmaxf(ed*ed,.02f);}float k1=expf(-dep/clarity);for(int c=0;c<3;c++){float w=shal[c]*k1+deep[c]*(1-k1);float k2=expf(-dep/clarity*(c==0?1.7f:c==1?.75f:.6f));c0[c]=c0[c]*k2+w*(1-k2);}}
       for(int c=0;c<3;c++)col[c]+=tr[c]*c0[c];done=1;break;}}}
    if(tx<ty&&tx<tz){x+=sx;t=tx;tx+=dx;ax=0;}else if(ty<tz){y--;t=ty;ty+=dy;ax=1;}else{z+=sz;t=tz;tz+=dz;ax=2;}
    if(t+te>tend||(sx>0?x>=nx:x<0)||(sz>0?z>=nz:z<0))break;}
   if(!done&&wet<0){tr[0]=tr[1]=tr[2]=1;col[0]=col[1]=col[2]=0;}
  }
  if(!done){float r=vn3(sxp/5,0,szp/3,5)*.6f+vn3(sxp/17,0,szp/11,6)*.4f;for(int c=0;c<3;c++)col[c]=col[c]>0&&tr[c]<1?col[c]+tr[c]*deep[c]:deep[c]*.88f+.10f*(ambcol[c]+.4f*suncol[c])+(r>.78f?.05f:0);}
  for(int c=0;c<3;c++){float w=col[c];w=w/(1+.18f*w)*1.10f;w=powf(fminf(fmaxf(w,0),1),1/1.12f);out[3*((long)j*W+i)+c]=(u8)(w*255);} } }
// top-most visible voxel per column: out m[nz][nx], h[nz][nx]
void tops(int nx,int ny,int nz,const u8*v,const u8*kind,u8*m,int16_t*h){for(long i=0;i<(long)nx*nz;i++){int y=ny-1;while(y>0&&(!v[i*ny+y]))y--;h[i]=y;m[i]=v[i*ny+y];}}
void floor_(int nx,int ny,int nz,const u8*v,const u8*kind,int16_t*h){for(long i=0;i<(long)nx*nz;i++){int y=ny-1;while(y>0&&(!v[i*ny+y]||kind[v[i*ny+y]]==2||kind[v[i*ny+y]]==4))y--;h[i]=y;}}

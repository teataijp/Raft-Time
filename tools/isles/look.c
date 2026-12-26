/* Perspective view of an island volume with exact block shapes. Built on first use by look.py. */
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
typedef uint8_t u8; typedef uint16_t u16;
/* s: 0 empty, else shape; at[s]..at[s+1] boxes of 10 floats: x0 y0 z0 x1 y1 z1 r g b cut; kind per shape: 1 solid 2 water 3 glow 4 leafy 5 full cube */
typedef struct{int nx,ny,nz,sea;const u16*s;const u8*kind;const int*at;const float*box;}G;
static inline float hf(int x,int y,int z,uint32_t s){uint32_t a=x*374761393u+y*668265263u+z*2246822519u+s*3266489917u;a=(a^(a>>13))*1274126177u;a^=a>>16;a*=2654435761u;return (a^(a>>15))/4294967296.f;}
static float vn(float x,float z,uint32_t s){int i=floorf(x),k=floorf(z);float a=x-i,c=z-k;a=a*a*(3-2*a);c=c*c*(3-2*c);return (hf(i,0,k,s)*(1-a)+hf(i+1,0,k,s)*a)*(1-c)+(hf(i,0,k+1,s)*(1-a)+hf(i+1,0,k+1,s)*a)*c;}
static inline u16 at(const G*g,int x,int y,int z){if(x<0||z<0||x>=g->nx||z>=g->nz||y>=g->ny||y<0)return 0;return g->s[((long)z*g->nx+x)*g->ny+y];}
/* nearest box hit inside a cell; o relative to the cell */
static int cell(const G*g,int s,int X,int Y,int Z,const float*o,const float*d,float t0,float t1,float*T,int*ax,int*bi){int hit=0,ax0=*ax;for(int b=g->at[s];b<g->at[s+1];b++){const float*q=g->box+10*b;float a=t0,e=t1;int A=-1;for(int c=0;c<3;c++){float i=1/d[c],l=(q[c]-o[c])*i,h=(q[c+3]-o[c])*i;if(l>h){float w=l;l=h;h=w;}if(l>a){a=l;A=c;}if(h<e)e=h;}
  if(a<e-1e-6f){if(A<0)A=ax0;if(q[9]>0){float p[3];for(int c=0;c<3;c++)p[c]=o[c]+d[c]*(a+1e-4f);if(hf(X*16+(int)(p[0]*16*.999f),Y*16+(int)(p[1]*16*.999f),Z*16+(int)(p[2]*16*.999f),A)<q[9])continue;}t1=a;*T=a;*ax=A;*bi=b;hit=1;}}return hit;}
static float shadow(const G*g,const float*p,const float*s,int maxd){int x=floorf(p[0]),y=floorf(p[1]),z=floorf(p[2]),sx=s[0]>0?1:-1,sz=s[2]>0?1:-1;float tx=((sx>0?x+1:x)-p[0])/s[0],ty=((y+1)-p[1])/s[1],tz=((sz>0?z+1:z)-p[2])/s[2],dx=fabsf(1/s[0]),dy=1/s[1],dz=fabsf(1/s[2]),t=0;
 for(int i=0;i<maxd;i++){float te=fminf(tx,fminf(ty,tz));u16 m=at(g,x,y,z);if(m){int k=g->kind[m];if(k!=2&&k!=3){if(k==5)return 0;float o[3]={p[0]-x,p[1]-y,p[2]-z},T;int A=1,B;if(cell(g,m,x,y,z,o,s,t,te,&T,&A,&B))return 0;}}t=te;if(tx<ty&&tx<tz){x+=sx;tx+=dx;}else if(ty<tz){y++;ty+=dy;}else{z+=sz;tz+=dz;}if(y>=g->ny||x<0||z<0||x>=g->nx||z>=g->nz)return 1;}return 1;}
static void sky(const float*d,const float*sun,float*c){float h=fmaxf(d[1],0);float a=powf(1-h,3);float z[3]={.30f,.52f,.86f},o[3]={.74f,.86f,.95f};for(int i=0;i<3;i++)c[i]=z[i]*(1-a)+o[i]*a;float s=d[0]*sun[0]+d[1]*sun[1]+d[2]*sun[2];if(s>.996f)for(int i=0;i<3;i++)c[i]+=(s-.996f)*150;}
void look(int nx,int ny,int nz,int sea,const u16*s,const u8*kind,const int*bat,const float*box,u8*out,int W,int H,const float*eye,float yaw,float pitch,float fov,const float*sun,float fog,float warm){
 G g={nx,ny,nz,sea,s,kind,bat,box};float cy=cosf(yaw),sy=sinf(yaw),cp=cosf(pitch),sp=sinf(pitch);/* yaw 0 looks north (-z), 90 east */
 float F[3]={sy*cp,sp,-cy*cp},R[3]={cy,0,sy},U[3]={-sy*sp,cp,cy*sp};float k=tanf(fov/2)/(W/2.f);
#pragma omp parallel for schedule(dynamic,2)
 for(int j=0;j<H;j++)for(int i=0;i<W;i++){float a=(i+.5f-W/2.f)*k,b=(H/2.f-j-.5f)*k,d[3];float n=0;for(int c=0;c<3;c++){d[c]=F[c]+R[c]*a+U[c]*b;n+=d[c]*d[c];}n=sqrtf(n);for(int c=0;c<3;c++){d[c]/=n;if(fabsf(d[c])<1e-6f)d[c]=1e-6f;}
  float col[3]={0,0,0},wet=-1;float t=0;const float lim[3]={nx,ny,nz};float tin=0,tout=1e9;for(int c=0;c<3;c++){float l=(0-eye[c])/d[c],h=(lim[c]-eye[c])/d[c];if(l>h){float w=l;l=h;h=w;}if(l>tin)tin=l;if(h<tout)tout=h;}
  int under=eye[1]<sea-.1f;if(under)wet=0;float seaT=(sea-.11f-eye[1])/d[1];int done=0;float hitT=1e9;float sk[3];sky(d,sun,sk);
  if(tin<tout){t=tin+1e-3f;float q[3]={eye[0]+d[0]*t,eye[1]+d[1]*t,eye[2]+d[2]*t};int x=floorf(q[0]),y=floorf(q[1]),z=floorf(q[2]),sx=d[0]>0?1:-1,syy=d[1]>0?1:-1,sz=d[2]>0?1:-1;float dx=fabsf(1/d[0]),dy=fabsf(1/d[1]),dz=fabsf(1/d[2]);float tx=((sx>0?x+1:x)-eye[0])/d[0],ty=((syy>0?y+1:y)-eye[1])/d[1],tz=((sz>0?z+1:z)-eye[2])/d[2];int ax=1;
   for(int it=0;it<4000;it++){float te=fminf(tx,fminf(ty,tz));u16 m=at(&g,x,y,z);if(m){int kd=kind[m];
     if(kd==2){if(wet<0&&!under)wet=t;}
     else{float o[3]={eye[0]-x,eye[1]-y,eye[2]-z},T;int A=ax,B=0;if(cell(&g,m,x,y,z,o,d,t,te,&T,&A,&B)){const float*P=box+10*B+6;float h[3];for(int c=0;c<3;c++)h[c]=eye[c]+d[c]*T;float N[3]={0,0,0};N[A]=d[A]>0?-1:1;float c0[3];
       float tex=1;{int u=floorf(h[(A+1)%3]*16),w=floorf(h[(A+2)%3]*16);float near=fminf(1,40/(T+1));tex=1+(hf(u,w,A,3)-.5f)*.20f*near+(hf(u>>2,w>>2,A+7,3)-.5f)*.12f*near;}tex*=.95f+.10f*hf(x,y,z,9);
       if(kd==3&&P[0]+P[1]>1.1f){for(int c=0;c<3;c++)c0[c]=P[c]*1.25f*tex;}
       else{float e[3];for(int c=0;c<3;c++)e[c]=h[c]+N[c]*.02f;float nl=N[0]*sun[0]+N[1]*sun[1]+N[2]*sun[2];float sh=nl>0?shadow(&g,e,sun,420):0;int bx=floorf(e[0]),by=floorf(e[1]),bz=floorf(e[2]);float oc=0,wt=0,gl=0;
        for(int u=-2;u<=2;u++)for(int w=-2;w<=2;w++){int X=bx,Y=by,Z=bz;if(A==0){Y+=u;Z+=w;}else if(A==1){X+=u;Z+=w;}else{X+=u;Y+=w;}float fu=A==0?h[1]:h[0],fw=A==2?h[1]:h[2];fu-=floorf(fu);fw-=floorf(fw);float du=u+.5f-fu,dw=w+.5f-fw;float ww=1/(.6f+du*du+dw*dw);u16 mm=at(&g,X,Y,Z);wt+=ww;if(mm){int q2=kind[mm];if(q2==5||q2==4)oc+=ww;else if(q2==1)oc+=.35f*ww;}}
        int up=0;for(int u=1;u<24;u++){u16 mm=at(&g,bx,by+u,bz);if(mm&&(kind[mm]==5||kind[mm]==4||kind[mm]==1)){up=1;break;}}
        if(T<200)for(int u=-5;u<=5;u++)for(int v=-4;v<=4;v++)for(int w=-5;w<=5;w++){if((u+v+w)&1&&T>60)continue;u16 mm=at(&g,bx+u,by+v,bz+w);if(mm&&kind[mm]==3){float r=1+u*u+v*v+w*w;gl+=(T>60?4.4f:2.2f)/r;}}
        float ao=1-.72f*oc/wt;float skyf=(.60f+.40f*N[1])*(up?.62f:1);float S[3]={1.18f,1.06f*(1-.12f*warm),.92f*(1-.35f*warm)},M[3]={.46f,.54f,.68f};for(int c=0;c<3;c++)c0[c]=P[c]*tex*(S[c]*fmaxf(nl,0)*sh+M[c]*skyf*ao+.05f)+P[c]*fminf(gl,1.1f)*(c==0?.85f:c==1?.60f:.32f);}
       if(wet>=0){float dep=(T-wet);float K[3]={.16f,.055f,.040f},D[3]={.05f,.22f,.34f};for(int c=0;c<3;c++){float q3=expf(-dep*K[c]);c0[c]=c0[c]*q3+D[c]*(1-q3);}}
       float fg=1-expf(-powf(T/fog,1.5f));for(int c=0;c<3;c++)col[c]=c0[c]*(1-fg)+sk[c]*fg;hitT=T;done=1;break;}}}
    t=te;if(tx<ty&&tx<tz){x+=sx;tx+=dx;ax=0;if(sx>0?x>=nx:x<0)break;}else if(ty<tz){y+=syy;ty+=dy;ax=1;if(syy>0?y>=ny:y<0)break;}else{z+=sz;tz+=dz;ax=2;if(sz>0?z>=nz:z<0)break;}}}
  if(!done){for(int c=0;c<3;c++)col[c]=sk[c];if(d[1]<0&&!under&&seaT>0){float D[3]={.055f,.20f,.33f};float fg=1-expf(-powf(seaT/fog,1.5f));if(wet<0)wet=seaT;for(int c=0;c<3;c++)col[c]=D[c]*(1-fg)+sk[c]*fg;}else if(under){float D[3]={.05f,.24f,.36f};for(int c=0;c<3;c++)col[c]=D[c];}}
  if(wet>0&&!under){float hx=eye[0]+d[0]*wet,hz=eye[2]+d[2]*wet;float fr=.05f+.6f*powf(1-fabsf(d[1]),4);float r=vn(hx/2.2f,hz/1.4f,5)*.5f+vn(hx/7,hz/5,6)*.5f;float fg=1-expf(-powf(wet/fog,1.5f));float p[3]={hx,eye[1]+d[1]*wet+.1f,hz};float sh=shadow(&g,p,sun,420);for(int c=0;c<3;c++){float w=(sk[c]*.8f+.1f)*(.75f+.25f*sh);col[c]=col[c]*(1-fr)+w*fr+(r>.72f?.05f*sh:0);col[c]=col[c]*(1-fg*.6f)+sk[c]*fg*.6f;}}
  for(int c=0;c<3;c++){float w=col[c];w=w/(1+.16f*w)*1.10f;w=powf(fminf(fmaxf(w,0),1),1/1.12f);out[3*((long)j*W+i)+c]=(u8)(w*255);}}
}

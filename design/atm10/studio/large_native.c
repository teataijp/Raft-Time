#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
typedef uint8_t u8;
static inline uint32_t hs(int x,int y,int z,uint32_t s){uint32_t a=x*374761393u+y*668265263u+z*2246822519u+s*3266489917u;a=(a^(a>>13))*1274126177u;a^=a>>16;a*=2654435761u;return a^(a>>15);}
static float vn3(float x,float y,float z,uint32_t s){int i=floorf(x),j=floorf(y),k=floorf(z);float a=x-i,b=y-j,c=z-k;a=a*a*(3-2*a);b=b*b*(3-2*b);c=c*c*(3-2*c);float q=0;for(int u=0;u<2;u++)for(int v=0;v<2;v++)for(int w=0;w<2;w++)q+=hs(i+u,j+v,k+w,s)/4294967296.f*(u?a:1-a)*(v?b:1-b)*(w?c:1-c);return q*2-1;}
typedef struct{float k;int i;}N;
static void push(N*q,int*n,N e){int i=(*n)++;while(i&&q[(i-1)/2].k>e.k){q[i]=q[(i-1)/2];i=(i-1)/2;}q[i]=e;}
static N pop(N*q,int*n){N r=q[0],e=q[--(*n)];int i=0;for(;;){int c=2*i+1;if(c>=*n)break;if(c+1<*n&&q[c+1].k<q[c].k)c++;if(q[c].k>=e.k)break;q[i]=q[c];i=c;}if(*n)q[i]=e;return r;}
static const int DX[8]={1,-1,0,0,1,1,-1,-1},DZ[8]={0,0,1,-1,1,-1,1,-1};
// drainage: priority flood from the sea (h<=0 or border). f filled height, rc receiver, ord downstream-first order. returns land cell count
static int drain(int nx,int nz,const float*h,float*f,int*rc,int*ord,N*q,u8*seen){int n=nx*nz,nq=0,no=0;memset(seen,0,n);
 for(int i=0;i<n;i++){int x=i%nx,z=i/nx;f[i]=h[i];rc[i]=i;if(h[i]<=0||!x||!z||x==nx-1||z==nz-1){seen[i]=1;push(q,&nq,(N){h[i],i});}}
 while(nq){N e=pop(q,&nq);int i=e.i,x=i%nx,z=i/nx;int base=rc[i]==i&&(h[i]<=0||!x||!z||x==nx-1||z==nz-1);
  if(!base){ord[no++]=i;float best=-1;for(int d=0;d<8;d++){int j=i+DX[d]+DZ[d]*nx;if(!seen[j])continue;float s=(f[i]-f[j])/(d<4?1.f:1.4142f);if(s>best){best=s;rc[i]=j;}}}
  for(int d=0;d<8;d++){int a=x+DX[d],b=z+DZ[d];if(a<0||b<0||a>=nx||b>=nz)continue;int j=b*nx+a;if(seen[j])continue;seen[j]=1;f[j]=h[j]>f[i]+1e-3f?h[j]:f[i]+1e-3f;rc[j]=i;push(q,&nq,(N){f[j],j});}}
 return no;}
void flow(int nx,int nz,const float*h,float*f,int*rc,float*A){int n=nx*nz;int*ord=malloc(4*n);N*q=malloc(sizeof(N)*(n+9));u8*s=malloc(n);int no=drain(nx,nz,h,f,rc,ord,q,s);for(int i=0;i<n;i++)A[i]=1;for(int k=no-1;k>=0;k--)if(rc[ord[k]]!=ord[k])A[rc[ord[k]]]+=A[ord[k]];free(ord);free(q);free(s);}
// stream-power landscape: uplift up, erodibility K, implicit in time; talus = steepest slope kept
void erode(int nx,int nz,float dx,float*h,const float*up,const float*K,const float*talus,int iters,float dt,float fill){int n=nx*nz;float*f=malloc(4*n),*A=malloc(4*n);int*rc=malloc(4*n),*ord=malloc(4*n);N*q=malloc(sizeof(N)*(n+9));u8*s=malloc(n);
 for(int t=0;t<iters;t++){int no=drain(nx,nz,h,f,rc,ord,q,s);for(int i=0;i<n;i++)A[i]=dx*dx;for(int k=no-1;k>=0;k--)A[rc[ord[k]]]+=A[ord[k]];
  for(int k=0;k<no;k++){int i=ord[k],j=rc[i];float L=((i%nx!=j%nx)&&(i/nx!=j/nx)?1.4142f:1)*dx,hj=h[j]>0?h[j]:0,hi=h[i]+(f[i]-h[i])*fill+up[i]*dt,c=K[i]*sqrtf(A[i])*dt/L;if(hi>hj)hi=(hi+c*hj)/(1+c);if(hi>hj+talus[i]*L)hi=hj+talus[i]*L;h[i]=hi<.3f?.3f:hi;}}
 free(f);free(A);free(rc);free(ord);free(q);free(s);}
// least cost walk; cost = length*(1+(k*slope)^2)+wet. writes path (from b back to a), returns length
int walk(int nx,int nz,const float*h,const float*extra,float k,int a,int b,int*out){int n=nx*nz,nq=0,len=0;float*c=malloc(4*n);int*p=malloc(4*n);N*q=malloc(sizeof(N)*(n*8+9));for(int i=0;i<n;i++)c[i]=1e30f;c[a]=0;p[a]=a;push(q,&nq,(N){0,a});
 while(nq){N e=pop(q,&nq);int i=e.i;if(e.k>c[i])continue;if(i==b)break;int x=i%nx,z=i/nx;for(int d=0;d<8;d++){int u=x+DX[d],v=z+DZ[d];if(u<0||v<0||u>=nx||v>=nz)continue;int j=v*nx+u;float L=d<4?1:1.4142f,s=fabsf(h[j]-h[i])/L*k;float g=c[i]+L*(1+s*s+extra[j]);if(g<c[j]){c[j]=g;p[j]=i;push(q,&nq,(N){g,j});}}}
 for(int i=b;;i=p[i]){out[len++]=i;if(i==a||len>=n)break;}free(c);free(p);free(q);return len;}
static inline float smp(const float*h,int nx,int nz,float x,float z){x=x<0?0:x>nx-1.01f?nx-1.01f:x;z=z<0?0:z>nz-1.01f?nz-1.01f:z;int i=x,j=z;float a=x-i,b=z-j;const float*p=h+(long)j*nx+i;return (p[0]*(1-a)+p[1]*a)*(1-b)+(p[nx]*(1-a)+p[nx+1]*a)*b;}
// voxelise a height field with hard and soft beds: soft beds and the wave line are cut back downhill, lean shears the rock with height
void rock_fill(int nx,int ny,int nz,int sea,u8*v,const float*h,const float*gx,const float*gz,const float*amp,const float*lx,const float*lz,const float*bed,const u8*band,const float*soft,float notch,uint32_t seed){
#pragma omp parallel for schedule(dynamic,4)
 for(int z=0;z<nz;z++)for(int x=0;x<nx;x++){long i=(long)z*nx+x;float a=amp[i];int plain=a<.25f&&fabsf(lx[i])+fabsf(lz[i])<1e-4f;
  for(int y=0;y<ny;y++){float ya=y-sea+.5f;int bi=((int)floorf(y+bed[i])%256+256)%256;int s;if(y==0)s=1;else if(plain)s=h[i]>=ya;else{
    float o=a*(soft[bi]+.75f*vn3(x/5.f,y/15.f,z/5.f,seed)+.35f);float nt=notch*fminf(a/3,1)*fmaxf(0,1-fabsf(ya-1.5f)/3.5f);o+=nt;float yy=ya>0?ya:0;s=smp(h,nx,nz,x+gx[i]*o-lx[i]*yy,z+gz[i]*o-lz[i]*yy)>=ya;}
   if(s)v[i*ny+y]=band[bi];}}}
// drop solids that are not joined to the bottom layer
int settle(int nx,int ny,int nz,u8*v){long n=(long)nx*ny*nz,sp=0,cap=1<<20;u8*s=calloc(n,1);long*q=malloc(8*cap);for(long i=0;i<(long)nx*nz;i++){s[i*ny]=1;if(sp+8>cap){cap*=2;q=realloc(q,8*cap);}q[sp++]=i*ny;}
 while(sp){long i=q[--sp];int y=i%ny;long c=i/ny;int x=c%nx,z=c/nx;long d[6]={y?-1:0,y<ny-1?1:0,x?-ny:0,x<nx-1?ny:0,z?-(long)nx*ny:0,z<nz-1?(long)nx*ny:0};for(int k=0;k<6;k++){long j=i+d[k];if(d[k]&&v[j]&&!s[j]){s[j]=1;if(sp+8>cap){cap*=2;q=realloc(q,8*cap);}q[sp++]=j;}}}
 int k=0;for(long i=0;i<n;i++)if(v[i]&&!s[i]){v[i]=0;k++;}free(s);free(q);return k;}

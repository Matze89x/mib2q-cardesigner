// The S3's rear (2017): trim, diffuser with fins, openings with two tailpipes on each side, sills. Outlines [z, y] of one side, measured on photos.
import { at, cross, even, norm, sub } from './kit.mjs';
import { round } from './logo.mjs';

export const S3R={ h:[[0,2.905],[.3,2.89],[.5,2.875],[.7,2.845],[.85,2.805],[.95,2.755],[1.0,2.725],[1.05,2.675],[1.1,2.61],[1.15,2.53],[1.2,2.43]],
 top:[[0,.592],[.2,.592],[.40,.593],[.44,.598],[.477,.620],[.51,.636],[.56,.640],[.66,.641],[.764,.640],[.88,.637],[.96,.633],[1.0,.626],[1.035,.611],[1.060,.588],[1.077,.560],[1.092,.52],[1.102,.481],[1.114,.43],[1.127,.372]],
 low:[[0,.561],[.2,.561],[.41,.562],[.45,.567],[.483,.584],[.516,.591],[.565,.593],[.66,.593],[.756,.592],[.86,.590],[.935,.583],[.980,.566],[1.010,.540],[1.030,.508],[1.046,.470],[1.060,.425],[1.072,.372]],
 bottom:.366, slope:.42, pipes:[[.810,.450],[.652,.450]], r:[.072,.053], open:[[.535,.30],[.548,.455],[.590,.518],[.632,.538],[.835,.540],[.888,.514],[.906,.455],[.950,.30]], fins:[.147,.432] };
export function s3Rear(C, K, R0=S3R){ const {tone,trim}=C, paint=C.paintAt(2.75,.72,.6), res=even;
 const R={...S3R,...R0}, first=K.list.length, dy=R.dy||0; if(dy){ const up=(l)=>l.map(([z,y])=>[z,y-dy]); R.top=up(R.top); R.low=up(R.low); R.bottom-=dy; R.pipes=up(R.pipes); }
 { const f=(l)=>round(l,.05,3),two=(l)=>[...res(f(l.slice(0,8)),18),...res(f(l.slice(7)),30).slice(1)]; R.top=two(R.top); R.low=two(R.low); }
 const hull=(z,y)=>at(R.h,Math.abs(z))-R.slope*Math.max(0,.60-y)-(R.curl?R.curl[1]*Math.max(0,R.curl[0]-dy-y)**2*Math.max(0,Math.min(1,(Math.abs(z)-.88)/.15)):0);
 const part=(m)=>K.part(m), sheet=(m,G,t,flat)=>K.sheet(m,G,t,flat?{flat}:{});
 const n=R.top.length, line=(f)=>Array.from({length:n},(_,i)=>f(R.top[i],R.low[i],i)), mix=(a,b,k)=>[a[0]+(b[0]-a[0])*k,a[1]+(b[1]-a[1])*k];
 // the trim: a face upwards, the wide one to the back, one downwards
 const lie=(k,d)=>line((a,b)=>{const [z,y]=mix(a,b,k);return [hull(z,y)+d,y,z];});
 sheet(336,[lie(0,-.004),lie(.22,.026)],trim(.70)); sheet(336,[lie(.22,.026),lie(.78,.024)],trim(.58)); sheet(336,[lie(.78,.024),lie(1,-.012)],trim(.27));
 // the painted corner reaches down to the trim
 if(R.fill){ const top=R.top.filter((a)=>a[0]<.97), f=(k)=>top.map((a)=>{ const e=Math.min(1,(.97-a[0])/.15), y=a[1]+Math.max(0,R.fill-dy-a[1])*k*e; return [hull(a[0],Math.max(y,.60))-.006-.012*k,y,a[0]]; }); sheet(336,[0,.5,1].map(f),paint);
   const side=R.top.filter((a)=>a[0]>.93), g=(d)=>side.map((a)=>[hull(...a)-d,a[1],a[0]+d*.12]); sheet(336,[g(.004),g(.12)],paint,(s)=>[.5,.25,.8*s]); } else sheet(336,[line((a)=>[hull(...a)-.006,a[1],a[0]]),line((a)=>{const k=Math.max(0,Math.min(1,(a[0]-.95)/.08));return [hull(a[0]+.03*k,a[1])-.010,a[1]+.006*k,a[0]+.03*k];}),line((a)=>{const k=Math.max(0,Math.min(1,(a[0]-.95)/.08));return [hull(a[0]+.065*k,a[1])-.022,a[1]+.012*k,a[0]+.065*k];})],paint);
 // the dark slot over its middle, honeycomb in it
 { const zs=Array.from({length:12},(_,i)=>.52*i/11); sheet(338,[.640,.575].map(y=>zs.map(z=>[hull(z,y)-.016,y,z])),tone(.03)); K.comb({inside:(z,y)=>z<.50&&y>at(R.top,Math.min(z,.5))-.006&&y<.634,X:(z,y)=>hull(z,y)-.012,r:.011,w:.0022,flat:.7,box:[0,.585,.52,.64],uv:tone(.12),n:[.5,-.86,0]}); }
 // the panel; its middle lies deeper towards the bottom
 const pan0=(z,y)=>hull(z,y)-.012-.10*Math.max(0,.60-y), pan=(z,y)=>pan0(z,y)-.42*Math.max(0,.575-y)*Math.max(0,Math.min(1,(.535-Math.abs(z))/.06));
 const O=round([R.open[0],...R.open,R.open.at(-1)].slice(1,-1),.045,4);
 { const rows=[0,.09,.10,.35,.65,1], got=sheet(336,rows.map(t=>line((a,b)=>{const y=b[1]+(R.bottom-b[1])*t;return [pan(b[0],y)-(t===0?.004:0),y,b[0]];})),(j)=>tone([.05,.20,.15,.13,.115,.10][j]));
   K.cut([got[0]],O); K.cut([got[1]],O.map(([z,y])=>[-z,y])); }
 sheet(338,[line((a,b)=>[pan(b[0],R.bottom),R.bottom,b[0]]),line((a,b)=>[pan(b[0],R.bottom)-.30,R.bottom+.012,b[0]])],tone(.02),()=>[.3,-.95,0]);
 // the openings, open at the bottom: an edge, walls, dark behind
 { const P=O.map(([z,y])=>[z,Math.max(y,R.bottom)]), c=.742, ring=(k,d)=>P.map(([z,y])=>[pan0(z,y)+d,y>R.bottom?.44+(y-.44)*k:y,c+(z-c)*k]); sheet(336,[ring(1.004,.001),ring(.975,-.010)],tone(.24)); sheet(338,[ring(.975,-.010),ring(.95,-.13)],tone(.03)); sheet(338,[ring(.96,-.13),P.map(()=>[pan0(c,.44)-.14,R.bottom-.004,c])],tone(.0),()=>[.3,-.95,0]); }
 for(const [zc,yc] of R.pipes) for(const s of [1,-1]){ const m=36,[rz,ry]=R.r,xf=pan0(zc,yc)-.004,sl=-.10*s; let q;
  const ring=(k,d,N,t)=>{const a0=q.p.length;for(let i=0;i<=m;i++){const a=2*Math.PI*i/m,c=Math.cos(a),y=Math.sin(a);q.p.push([xf+d+sl*rz*c*k,yc+ry*k*y,s*zc+rz*k*c]);q.n.push(N?norm([N[0],N[1]*y,N[1]*c]):[.3,-.95,0]);q.uv.push(tone(t));}return a0;};
  const skin=(R0)=>{for(let r=0;r+1<R0.length;r++)for(let i=0;i<m;i++){const a=R0[r]+i,b=R0[r+1]+i;q.tri.push([a,a+1,b+1],[a,b+1,b]);}};
  q=part(336); skin([ring(.98,-.12,[0,1],.10),ring(1,-.012,[.15,1],.22),ring(.985,-.002,[.7,.7],.60),ring(.93,.002,[1,.1],.64),ring(.86,0,[1,-.2],.58),ring(.83,-.006,[.5,-1],.30)]); q=part(338); skin([ring(.83,-.006,null,.02),ring(.76,-.05,null,0),ring(.01,-.05,null,0)]); }
 // fins: upright, deeper towards the bottom, one flank runs out sideways
 for(const z of R.fins) for(const s of [1,-1]){ const ys=[.556,.52,.47,.42,.368].map((y)=>R.bottom+.002+(y-.368)*(.554-R.bottom)/.188), w=.0055, F=ys.map((y,i)=>pan0(z,y)+[-.004,.004,.006,.006,.002][i]), B=ys.map((y)=>pan(z,y)-.004), q=part(336);
  const add=(P,N,t)=>{const a=q.p.length;P.forEach(p=>{q.p.push(p);q.n.push(norm(N));q.uv.push(tone(t));});for(let i=0;i+1<P.length/2;i++)q.tri.push([a+2*i,a+2*i+1,a+2*i+3],[a+2*i,a+2*i+3,a+2*i+2]);};
  add(ys.flatMap((y,i)=>[[F[i],y,s*z-w],[F[i],y,s*z+w]]),[.75,-.6,0],.40); add(ys.flatMap((y,i)=>[[F[i],y,s*z+w],[B[i],y,s*z+w*1.5]]),[.1,-.3,.9],.16); add(ys.flatMap((y,i)=>[[F[i],y,s*z-w],[B[i],y,s*z-w-.040*i/4]]),[.3,-.5,-.8],.11); }
 // a fine edge on the panel below the trim
 if(R.ledge!==undefined){ const L=[[0,.561],[.2,.561],[.41,.560],[.55,.558],[.8,.552],[.90,.545],[.935,.538]].map(([z,y])=>[z,y+R.ledge]), f=(e,d)=>L.map(([z,y])=>[pan(z,y+e)+d,y+e,z]); sheet(336,[f(.006,0),f(.004,.012)],trim(.38)); sheet(336,[f(.004,.012),f(-.004,.011)],trim(.28)); sheet(338,[f(-.004,.011),f(-.007,-.004)],tone(.04)); }
  if (dy) K.shift(first, dy);
 s3Sills(C,K,R.sill);
 return {hull,pan}; }

export function s3Sills(C,K,sill){ const paint=C.paintAt(2.75,.72,.6), part=(m)=>K.part(m);
 // sills: a shelf outwards, then down
 for(const s of [1,-1]){ const [a0,a1,out=0]=sill||[-1.735,1.13], X=[a0,a0+.035,-1.2,-.6,0,.6,a1-.05,a1], prof=[[.350,1.247],[.330,1.298],[.320,1.305],[.262,1.290],[.250,1.20]], N=[[.93,.36],[.85,.5],[.1,1],[-.1,1],[-1,0]], q=part(336);
  X.forEach((x,i)=>prof.forEach(([y,z],j)=>{const e=i===0||i===X.length-1?.45:1; q.p.push([x,y,s*(1.235+(z-1.235)*(z>1.235?e:1)+out)]);q.n.push(norm([0,N[j][0],s*N[j][1]]));q.uv.push(paint);if(i&&j){const a=5*i+j;q.tri.push([a-6,a-1,a],[a-6,a,a-5]);}})); }
}

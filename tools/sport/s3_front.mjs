// The S3's front (2017): double bars in the grille, larger air intakes with a double blade, an upright fin beside the grille, a painted blade below.
// Outlines [z, y] of one side, measured on photos from both sides.
import { at, even, norm } from './kit.mjs';
import { round } from './logo.mjs';
import { corner } from './pieces.mjs';

/** what of Audi's goes for the front's lower edge: the lip, and the corner to the wheel */
export const S3C=[[[.76,.383],[.86,.383],[.995,.384],[1.1,.392],[1.2125,.396],[1.2125,.2],[.76,.2]],[[1.2125,.43],[1.34,.43],[1.34,.2],[1.2125,.2]]];
export const S3F={ gx:[[.45,-3.525],[.6,-3.53],[.75,-3.54],[.85,-3.525],[.92,-3.49],[1.02,-3.425]], curve:.19,
 hw:[[.44,.49],[.52,.515],[.59,.535],[.66,.56],[.735,.588],[.817,.611],[.88,.632],[.955,.588],[1.03,.50]],
 bars:[.955,.882,.812,.737,.662,.592,.522], rings:[.225,.845], verts:[0,.158,.316,.475], grille:[.445,1.03],
 mouth:[[.738,.392],[.822,.596],[.905,.620],[1.065,.632],[1.150,.625],[1.182,.595],[1.194,.430],[1.183,.408],[.995,.390]],
 blade:[[.775,.449],[.90,.458],[1.02,.467],[1.12,.476],[1.186,.483]], lip:[[.628,.364,.350],[.735,.388,.304],[.86,.388,.303],[.995,.389,.305],[1.10,.397,.312],[1.187,.406,.324],[1.214,.400,.332]],
 slot:[[.687,.609,.735,.612],[.655,.52,.695,.52],[.617,.430,.655,.436]], fin:[[.735,.613,.862,.618],[.690,.50,.814,.50],[.625,.366,.742,.389]] };
export function s3Front(C, K, F=S3F){ const {tone,trim}=C, S0=C.front, paint=C.paintAt(-3.35,.67,.9), {surf,smooth,body}=S0, surf0=(z)=>smooth(z,.47);
 const strip=(...a)=>K.strip(...a), part=(m)=>K.part(m);
 const gx=(z,y)=>at(F.gx,y)+F.curve*z*z, N=(z,u)=>[-1,u,.38*z];
 // the dark back of the grille
 { const ys=[F.grille[0],.6,.75,.88,.955,F.grille[1]]; for(let j=0;j+1<ys.length;j++){const row=(y)=>[-1,-.6,-.25,0,.25,.6,1].map(t=>{const z=t*(at(F.hw,y)+.03);return [gx(z,y)+.05,y,z];});strip(338,row(ys[j]),row(ys[j+1]),[-1,0,0],[-1,0,0],tone(.03));} }
 for(const y of F.bars){ const w=at(F.hw,y)+.012, runs=y>F.rings[1]?[[-w,-F.rings[0]],[F.rings[0],w]]:[[-w,w]];
  for(const [a,b] of runs){ const m=Math.max(4,Math.round((b-a)*14)),zs=Array.from({length:m+1},(_,i)=>a+(b-a)*i/m); const row=(dy,d)=>zs.map(z=>[gx(z,y+dy)+d,y+dy,z]);
   for(const c of [.0092,-.0092]) strip(336,row(c+.0060,.004),row(c-.0060,.004),(i)=>N(zs[i],.55),(i)=>N(zs[i],-.15),trim(.60));
   { const c=(z)=>Math.max(-w+.085,Math.min(w-.085,z)),f=(dy,d)=>zs.map(z=>[gx(c(z),y+dy)+d,y+dy,c(z)]); strip(338,f(.004,.012),f(-.004,.012),[-1,0,0],[-1,0,0],tone(.02)); for(const e of [1,-1]){ const z0=e*(w-.085),z1=e*w; if(z1<a-1e-6||z1>b+1e-6) continue; strip(336,[[gx(z0,y)+.006,y+.0001,z0],[gx(z0,y)+.006,y+.004,z0+e*.02],[gx(z1,y)+.006,y+.004,z1]],[[gx(z0,y)+.006,y-.0001,z0],[gx(z0,y)+.006,y-.004,z0+e*.02],[gx(z1,y)+.006,y-.004,z1]],[-1,0,0],[-1,0,0],trim(.42)); } }
   strip(338,row(-.0138,.004),row(-.0138,.045),[-.2,-1,0],[-.2,-1,0],tone(.05)); } }
 for(const v of F.verts) for(const s of v?[1,-1]:[1]) for(const [lo,hi] of [[F.grille[0],.592],[.812,v<F.rings[0]?F.rings[1]:F.grille[1]]]){ const z=s*v,ys=[lo,(lo+hi)/2,hi]; strip(336,ys.map(y=>[gx(z,y)+.022,y,z-.003]),ys.map(y=>[gx(z,y)+.022,y,z+.003]),[-1,0,0],[-1,0,0],tone(.34)); }
 // grey behind the bars in the middle, where the plate sits
 { const row=(y)=>[-1,-.6,-.25,0,.25,.6,1].map(t=>{const z=t*(at(F.hw,y)+.01);return [gx(z,y)+.017,y,z];}); strip(336,row(.592),row(.812),[-.6,-.8,0],[-.6,-.8,0],tone(.17)); }
 // beside the grille: a dark slot and an upright painted fin
 for(const s of [1,-1]){ const grow=(A)=>{const o=[];for(let i=0;i+1<A.length;i++)for(let k=0;k<4;k++)o.push(A[i].map((v,j)=>v+(A[i+1][j]-v)*k/4));o.push(A.at(-1));return o;}; const S=grow(F.slot),P=grow(F.fin),p=(z,y,d)=>[surf(z,y)-d,y,s*z];
  strip(338,S.map(q=>p(q[0],q[1],.003)),S.map(q=>p(q[2],q[3],.003)),[-1,-.3,0],[-1,-.3,0],tone(.02));
  const mid=(q,k)=>[q[0]+(q[2]-q[0])*k,q[1]+(q[3]-q[1])*k], col=(k,d)=>P.map((q,i)=>p(...mid(q,k),d*Math.min(1,(i+.4)/2.5)));
  const nn=(k,e)=>(i)=>{const b=norm(body(...mid(P[i],k)));return [b[0],b[1],s*(b[2]+e)];}; strip(336,col(-.03,-.004),col(.12,.014),nn(.0,-.8),nn(.12,-.12),paint); strip(336,col(.12,.014),col(.5,.017),nn(.12,-.12),nn(.5,0),paint); strip(336,col(.5,.017),col(.88,.012),nn(.5,0),nn(.8,.15),paint); strip(336,col(.88,.012),col(1.02,-.012),nn(.8,.15),nn(.8,.9),paint); }
 // dark behind the slot and the fin
 K.sheet(338,[.65,.55,.45,.37].map(y=>[.62,.72,.84,.92].map(z=>[smooth(z,y)+.1,y,z])),tone(.02),{flat:()=>[-1,-.3,0]});
 // the intakes
 for(const s of [1,-1]){ const mo=round([[.90,.390],...F.mouth.slice(0,0),...F.mouth,[.90,.390]],.03,4).slice(0,-1); const M=mo.flatMap((a,i)=>{const b=mo[(i+1)%mo.length],n=Math.max(1,Math.round(Math.hypot(a[0]-b[0],a[1]-b[1])/.07));return Array.from({length:n},(_,k)=>[a[0]+(b[0]-a[0])*k/n,a[1]+(b[1]-a[1])*k/n]);}), L=[...M,M[0]];
  const c=[.98,.51], rim=L.map(([z,y])=>[surf(z,y),y,s*z]), inn=L.map(([z,y],i)=>[smooth(z,y)+.085,c[1]+(y-c[1])*.93,s*(c[0]+(z-c[0])*.94)]), lipd=L.map(([z,y],i)=>[rim[i][0]+.012,c[1]+(y-c[1])*.985,s*(c[0]+(z-c[0])*.99)]);
  const dir=(k)=>(i)=>{const [z,y]=L[i];return [-1,k*(y-c[1])*1.2,s*(.25+k*(z-c[0])*1)];};
  strip(336,rim,lipd,(i)=>[-1,-.15,s*(.2+Math.max(0,L[i][0]-.7)*1.1)],(i)=>[-.8,-.5,s*(.2+Math.max(0,L[i][0]-.7)*1.1)],paint); strip(338,lipd,inn,dir(-1),dir(-1),tone(.10));
  { const q=part(338); q.p.push([smooth(...c)+.085,c[1],s*c[0]]);q.n.push([-1,0,0]);q.uv.push(tone(.03)); inn.forEach((p,i)=>{q.p.push(p);q.n.push([-1,0,0]);q.uv.push(tone(.05));if(i)q.tri.push([0,i,i+1]);}); }
  strip(338,L.map(([z,y],i)=>[rim[i][0]+.006,y,s*z]),L.map(([z,y],i)=>[rim[i][0]+.05,c[1]+(y-c[1])*1.14,s*(c[0]+(z-c[0])*1.09)]),[-1,0,0],[-1,0,0],tone(.08));
  // honeycomb: thin webs, a little before the back
  { const q=part(336),R=.0225,w=.0042,Q=.68,poly=L.map(([z,y])=>[c[0]+(z-c[0])*.94,c[1]+(y-c[1])*.93]),inside=(z,y)=>{let k=false;for(let i=0,j=poly.length-1;i<poly.length;j=i++){const [a,b]=poly[i],[d,e]=poly[j];if((b>y)!==(e>y)&&z<(d-a)*(y-b)/(e-b)+a)k=!k;}return k;};
    const X=(z)=>smooth(z,.5)+.06; for(let j=0;j<20;j++)for(let i=0;i<24;i++){const cz=.70+i*R*Math.sqrt(3)+(j%2)*R*Math.sqrt(3)/2,cy=.375+j*R*1.5*Q; for(const e of [0,1,2]){const v=(k)=>{const a=Math.PI/3*k+Math.PI/6;return [cz+R*Math.cos(a),cy+Q*R*Math.sin(a)];},a=v(e),b=v(e+1);if(!inside(...a)||!inside(...b))continue;const l=Math.hypot(b[0]-a[0],b[1]-a[1]),nx=-(b[1]-a[1])/l*w/2,ny=(b[0]-a[0])/l*w/2,o=q.p.length;for(const [u,g] of [[a,1],[a,-1],[b,1],[b,-1]]){const z=u[0]+nx*g,y=u[1]+ny*g;q.p.push([X(z,y),y,s*z]);q.n.push(norm([-.7,-.7,.2*s]));q.uv.push(tone(.13));}q.tri.push([o,o+1,o+3],[o,o+3,o+2]);}} }
  // the upright divider in the outer third
  { const D=[[1.045,.60],[1.075,.60]], ys=[.63,.56,.50,.44,.385], f=(z,d)=>ys.map(y=>[smooth(z,y)+d,y,s*z]); strip(336,f(1.040,.030),f(1.085,.030),[-.7,-.6,.3*s],[-.7,-.6,.5*s],tone(.12)); strip(338,f(1.040,.030),f(1.040,.085),[0,0,-s],[0,0,-s],tone(.05)); }
  // double blade
  const B=F.blade,row=(dy,d)=>B.map(([z,y])=>[surf0(z)+.012+d,y+dy,s*z]); const n=(u)=>(i)=>[-1,u,s*(.35+B[i][0]*.5)];
  for(const k of [.0085,-.0085]) strip(336,row(k+.0055,.002),row(k-.0055,0),n(.6),n(-.1),trim(.60)); {const m=B.map((b,i)=>i).filter(i=>B[i][0]<1.06); const r=(dy)=>m.map(i=>row(dy,.010)[i]); strip(338,r(.0035),r(-.0035),[-1,0,0],[-1,0,0],tone(.02)); const o=B.map((b,i)=>i).filter(i=>B[i][0]>.99),q2=(dy)=>o.map(i=>row(dy,.006)[i]); strip(336,q2(.004),q2(-.004),[-1,0,.5*s],[-1,0,.5*s],trim(.42)); } strip(338,row(-.014,0),row(-.014,.05),[0,-1,0],[0,-1,0],tone(.04));
  // the painted blade under it, standing out
  const O=[.004,.030,.044,.046,.044,.034,.006], P=even(F.lip.map((p,i)=>[...p,O[i]]),22), nz=(u)=>(i)=>[-1,u,s*(.2+Math.max(0,P[i][0]-.7)*1.1)];
  const up=P.map(([z,y])=>[smooth(z,y)+.004,y,s*z]), low=(k)=>P.map(([z,y,b,o])=>{const y0=y-.012-(y-b)*.12;return [(smooth(z,y-.012)-o)*(1-k)+(smooth(z,b)-o*.35)*k,y0+(b-y0)*k,s*z];});
  strip(336,up,low(0),nz(1.3),nz(1.0),paint); strip(336,low(0),low(1),nz(.25),nz(-.5),paint);
  strip(338,low(1),low(1).map(([x,y,z])=>[x+.3,y+.01,z]),[0,-1,0],[0,-1,0],tone(.02));
  // round the corner to the wheel
  if(s>0) corner(C,K,[[surf(1.2135,.43),.43,1.2135],[surf(1.2135,.405),.405,1.2135],...[up,low(0),low(1)].map(r=>r.at(-1))],{t:paint,low:.322,keep:[.36,.2],cols:5}); }
 }

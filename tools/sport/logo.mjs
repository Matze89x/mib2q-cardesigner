// the S and RS lettering as on the real cars: a red leaning field in a fine chrome frame, over its lower right the letters: leaning, heavy, round
const norm=(v)=>{const l=Math.hypot(...v)||1;return v.map(x=>x/l)};
const G={ S:[1.18,[[1.02,1],[.05,1],[-.02,.53],[1.04,.49],[.98,0],[-.02,0]]],
 R:[1.2,[[.06,0],[.06,.5],[.06,1],[1.03,1],[1.03,.45],[.06,.45]],[[.60,.49],[1.0,0]]],
 3:[1.12,[[.04,1],[1.0,1],[1.0,.52],[.30,.52]],[[.55,.52],[1.03,.52],[1.0,0],[-.02,0]]],
 4:[1.2,[[.78,0],[.78,1],[.02,.28],[1.06,.28]]], 5:[1.12,[[1,1],[.16,1],[.12,.57],[.70,.57],[.90,.52],[.98,.38],[.97,.17],[.88,.04],[.70,0],[0,0]]],
 2:[1.12,[[.04,1],[.72,1],[.92,.95],[.98,.82],[.94,.66],[.80,.56],[.24,.46],[.08,.36],[.04,.22],[.04,0],[1,0]]], 7:[1.1,[[.02,1],[.98,1],[.40,0]]],
 Q:[1.25,[[.5,1],[.24,1],[.08,.92],[.03,.76],[.03,.24],[.08,.08],[.24,0],[.8,0],[.96,.08],[1,.24],[1,.76],[.96,.92],[.8,1],[.5,1]],[[.62,.26],[1.02,-.08]]] };
/** a polyline with its corners rounded off: soft up to about r, sharp corners (letters like 4, 7, R's leg) stay when `hard` */
export const round=(l,r,n=5)=>{const o=[l[0]];for(let i=1;i+1<l.length;i++){const [a,b,c]=[l[i-1],l[i],l[i+1]],d=(p,q)=>Math.hypot(p[0]-q[0],p[1]-q[1]),k1=Math.min(.5,r/d(a,b)),k2=Math.min(.5,r/d(b,c)),p=[b[0]+(a[0]-b[0])*k1,b[1]+(a[1]-b[1])*k1],q=[b[0]+(c[0]-b[0])*k2,b[1]+(c[1]-b[1])*k2];for(let k=0;k<=n;k++){const t=k/n;o.push([0,1].map(j=>(1-t)*(1-t)*p[j]+2*t*(1-t)*b[j]+t*t*q[j]));}}o.push(l.at(-1));return o.filter((p,i)=>!i||Math.hypot(p[0]-o[i-1][0],p[1]-o[i-1][1])>1e-5);};
/** on(a, b) -> [point, normal, right, up] at a to the right and b up of the left lower corner; size: height of the red field; add(kind, points [p, n], triangles) with kind chrome | red | edge */
export function logo(word,on,H,add){
 const lean=.32, w=1.06*H, lay=(a,b,o,s=0,u=0)=>{const [p,N,R,U]=on(a+lean*b,b);return [p.map((v,k)=>v+N[k]*o),norm(N.map((v,k)=>v+R[k]*s+U[k]*u))];};
 const quad=(kind,a0,b0,a1,b1,o,n=[0,0])=>add(kind,[[a0,b0],[a1,b0],[a1,b1],[a0,b1]].map(([a,b])=>lay(a,b,o,...n)),[[0,1,2],[0,2,3]]), f=.055*H;
 // the frame: four strips around the red
 quad('chrome',0,0,w,f,.0075,[0,-.5]); quad('chrome',0,H-f,w,H,.0075,[0,.7]); quad('chrome',0,f,f,H-f,.0075,[-.5,.2]); quad('chrome',w-f,f,w,H-f,.0075,[.5,.2]); quad('red',f*.8,f*.8,w-f*.8,H-f*.8,.0055);
 const h=.485*H, hx=.80*H, t=.165*H, y0=.21*H; let x=.66*H;
 [...word].forEach((c,ci)=>{ const [gw,...ls]=G[c]; if(/\d/.test(c)&&word[0]==='R') x+=.22*H; for(const l of ls){ const L=round(l.map(([a,b])=>[x+a*hx,y0+b*h]),/[SR3]/.test(c)?.30*h:.001*h,/[SR3]/.test(c)?7:1),n=L.length,D=L.slice(1).map((p,i)=>norm([p[0]-L[i][0],p[1]-L[i][1]])),ring=Math.hypot(L[0][0]-L[n-1][0],L[0][1]-L[n-1][1])<1e-9;
   // dark side below, then the letter: rounded by its normals
   for(const [kind,wd,o] of [['edge',t*1.22,.0085],['chrome',t,.0125]]){ const V=[],T=[]; L.forEach((p,i)=>{const a=D[i-1]||(ring?D[n-2]:D[0]),b=D[i]||(ring?D[0]:D[n-2]),m=norm([-(a[1]+b[1]),a[0]+b[0]]),r=wd/2*Math.min(1.35,1/Math.max(.4,m[0]*-a[1]+m[1]*a[0])); const cap=kind==='edge'&&!ring?(i===0?-1:i===n-1?1:0)*wd*.12:0, q=[p[0]+(D[Math.min(i,n-2)][0])*cap,p[1]+(D[Math.min(i,n-2)][1])*cap];
     for(const s of [1,0,-1]) V.push(lay(q[0]+m[0]*r*s-lean*0,q[1]+m[1]*r*s,o+(s?0:kind==='chrome'?.002:0),m[0]*s*.75,m[1]*s*.75)); if(i) for(const k of [0,1]) T.push([3*i-3+k,3*i-2+k,3*i+1+k],[3*i-3+k,3*i+1+k,3*i+k]);}); add(kind,V,T);} } x+=gw*1.09*hx+t*.72; });
}

// "quattro" as it stands in the lower part of the RS models' grille frames: a wide, leaning script of rounded strokes. Units: a small letter's height
const O=[[.3,0],[.1,0],[0,.1],[0,.9],[.1,1],[.95,1],[1.05,.9],[1.05,.1],[.95,0],[.3,0]], T=[[[0,1.28],[0,.14],[.14,0],[.52,0]],[[-.22,1],[.52,1]]];
const Q={q:[1.45,[O,[[1.05,1],[1.05,-.5]]]],u:[1.5,[[[0,1],[0,.12],[.12,0],[1.05,0]],[[1.05,1],[1.05,0]]]],a:[1.5,[O,[[1.05,1],[1.05,0]]]],t:[1.0,T],r:[.98,[[[0,0],[0,.88],[.12,1],[.75,1]]]],o:[1.3,[O]]};
/** on(a, b): as for logo(), from the left end of the letters' foot; h: a small letter's height; add(points [p, n], triangles) */
export function quattro(on,h,add,wide=1.65){
 let x=0; const lean=.3, t=.21*h;
 for(const c of 'quattro'){ const [w,ls]=Q[c]; for(const l of ls){ const L=l.map(([a,b])=>[x+a*h*wide,b*h]),n=L.length,V=[],F=[],ring=Math.hypot(L[0][0]-L[n-1][0],L[0][1]-L[n-1][1])<1e-6;
   L.forEach((p,i)=>{ const d=(a,b)=>norm([b[0]-a[0],b[1]-a[1]]),A=i?d(L[i-1],p):ring?d(L[n-2],p):d(p,L[1]),B=i<n-1?d(p,L[i+1]):ring?d(p,L[1]):A,m=norm([-(A[1]+B[1]),A[0]+B[0]]),r=t/2/Math.max(.5,m[0]*-A[1]+m[1]*A[0]);
    for(const s of [1,-1]){ const a=p[0]+m[0]*r*s,b=p[1]+m[1]*r*s,[P,N]=on(a+lean*b,b); V.push([P.map((v,k)=>v+N[k]*.004),N]); } if(i) F.push([2*i-2,2*i-1,2*i+1],[2*i-2,2*i+1,2*i]); }); add(V,F); } x+=w*h*(1+(wide-1)*.93); }
 return x; }
export const quattroWidth=(h,wide=1.65)=>[...'quattro'].reduce((s,c)=>s+Q[c][0]*h*(1+(wide-1)*.93),0);

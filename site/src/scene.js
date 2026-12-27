// The landscape behind every page, and the objects that hang in it. Bundled to assets/scene.js by tools/bundle.py.
// One canvas, two passes: the land (its own camera), then the objects, each placed over its [data-stage] element.
import {WebGLRenderer,Scene,PerspectiveCamera,Group,Mesh,PlaneGeometry,SphereGeometry,ShapeGeometry,ExtrudeGeometry,Shape,Path,ShaderMaterial,MeshBasicMaterial,MeshStandardMaterial,CanvasTexture,Color,SRGBColorSpace,DirectionalLight,HemisphereLight,DoubleSide,BufferGeometry,Line,LineBasicMaterial,Vector3} from 'three'
import {photo,bar,layout,load} from './stamp.js'
import {STAMPS} from './stamps.js'

const clamp=v=>Math.max(0,Math.min(1,v)),ease=v=>v*v*(3-2*v),INK=0x16181A,MINT=0x56CB98
const rr=(P,w,h,q)=>{const x=-w/2,y=-h/2;P.moveTo(x+q,y);P.lineTo(x+w-q,y);P.absarc(x+w-q,y+q,q,-Math.PI/2,0);P.lineTo(x+w,y+h-q);P.absarc(x+w-q,y+h-q,q,0,Math.PI/2);P.lineTo(x+q,y+h);P.absarc(x+q,y+h-q,q,Math.PI/2,Math.PI);P.lineTo(x,y+q);P.absarc(x+q,y+q,q,Math.PI,Math.PI*1.5);return P}
const card=(w,h,q)=>{const g=new ShapeGeometry(rr(new Shape(),w,h,q),8),p=g.attributes.position,u=g.attributes.uv;for(let i=0;i<p.count;i++)u.setXY(i,p.getX(i)/w+.5,p.getY(i)/h+.5);return g}
const EX={bevelEnabled:true,bevelSize:.02,bevelThickness:.02,bevelSegments:3,curveSegments:14}
const ring=(w,h,q,t,d)=>{const s=rr(new Shape(),w,h,q);s.holes.push(rr(new Path(),w-2*t,h-2*t,q-t));return new ExtrudeGeometry(s,{...EX,depth:d})}
// right half of the ring; the left half is the same piece turned round, so the ring can break
const half=(w,h,q,t,d)=>{const s=new Shape(),x=w/2,y=h/2;s.moveTo(0,-y);s.lineTo(x-q,-y);s.absarc(x-q,-y+q,q,-Math.PI/2,0);s.lineTo(x,y-q);s.absarc(x-q,y-q,q,0,Math.PI/2);s.lineTo(0,y);s.lineTo(0,y-t);s.lineTo(x-q,y-t);s.absarc(x-q,y-q,q-t,Math.PI/2,0,true);s.lineTo(x-t,-y+q);s.absarc(x-q,-y+q,q-t,0,-Math.PI/2,true);s.lineTo(0,-y+t);return new ExtrudeGeometry(s,{...EX,bevelSize:.012,depth:d})}
const block=(w,h,d,q)=>{const g=new ExtrudeGeometry(rr(new Shape(),w,h,q),{...EX,depth:d});g.translate(0,0,-d/2);return g}
const cv=(w,h,f)=>{const c=document.createElement('canvas');c.width=w;c.height=h;f(c.getContext('2d'));return c}
const tex=c=>{const t=new CanvasTexture(c);t.colorSpace=SRGBColorSpace;t.anisotropy=8;return t}
const flat=(g,map,o={})=>new Mesh(g,new MeshBasicMaterial({map,side:DoubleSide,...o}))
const RING=new MeshStandardMaterial({color:INK,roughness:.34,metalness:.1}),DAY=new Color(INK),NIGHT=new Color(0xF5F7F8)
const mint=()=>new MeshStandardMaterial({color:MINT,roughness:.32,emissive:MINT,emissiveIntensity:.32})

/* ---------- the land ---------- */
const HEIGHT=`
float hh(vec2 p){float d=smoothstep(3.,26.,abs(p.x));
  float u=sin(p.x*.085+.9*sin(p.y*.045)+p.y*.03),v=sin(p.x*.05-p.y*.075+1.7+sin(p.x*.03));float a=1.-sqrt(u*u+.06),b=1.-sqrt(v*v+.06);
  return d*(5.2*a*a+3.4*b*b)+.55*sin(p.x*.21+p.y*.16)*sin(p.y*.11)+.3*sin(p.x*.4)*sin(p.y*.33);}`
function land(touch){
  const s=new Scene(),cam=new PerspectiveCamera(46,1,.1,220)
  const U={uGo:{value:0},uNight:{value:0},uTop:{value:0},uHor:{value:0},uTall:{value:0}},far=new Vector3()
  const pal=`uniform float uNight;
    vec3 sky(float y){vec3 d=mix(vec3(.60,.88,.755),mix(vec3(.80,.935,.87),vec3(.969,.965,.957),smoothstep(.16,.62,y)),smoothstep(0.,.17,y));
      vec3 n=mix(vec3(.085,.30,.215),mix(vec3(.05,.13,.10),vec3(.031,.035,.039),smoothstep(.14,.6,y)),smoothstep(0.,.16,y));return mix(d,n,uNight);}`
  const out=`gl_FragColor=vec4(c,1.);`
  const ground=new PlaneGeometry(150,1,touch?170:300,touch?150:280);ground.rotateX(-Math.PI/2)
  {const p=ground.attributes.position;for(let i=0;i<p.count;i++)p.setZ(i,8-135*Math.pow(p.getZ(i)*-1+.5,1.9))} // finer near the camera
  const gm=new ShaderMaterial({uniforms:U,side:DoubleSide,
    vertexShader:`uniform float uGo;uniform float uTop;varying float vD;varying vec2 vQ,vC;${HEIGHT}
      void main(){vec3 p=position;vQ=vec2(p.x,p.z-uGo);p.y=hh(vQ);vec4 m=viewMatrix*modelMatrix*vec4(p,1.);vD=-m.z;gl_Position=projectionMatrix*m;vC=gl_Position.xw;}`,
    fragmentShader:`varying float vD;varying vec2 vQ,vC;uniform float uTall;${HEIGHT}${pal}
      void main(){float vH=hh(vQ);vec3 n=normalize(vec3(vH-hh(vQ+vec2(.12,0.)),.12,vH-hh(vQ+vec2(0.,.12))));float l=clamp(dot(n,normalize(vec3(-.55,.62,-.56))),0.,1.);
        vec3 day=mix(vec3(.70,.865,.79),vec3(.985,.985,.975),smoothstep(.15,.92,l));vec3 nig=mix(vec3(.028,.034,.038),vec3(.075,.17,.13),smoothstep(.2,1.,l));vec3 c=mix(day,nig,uNight);
        float k=vH*1.55,w=fwidth(k),ln=(1.-smoothstep(.55,1.5,abs(fract(k-.5)-.5)/w))*smoothstep(.75,.2,w);
        float q=vH*.31,v=fwidth(q),mj=(1.-smoothstep(.9,2.1,abs(fract(q-.5)-.5)/v))*smoothstep(.5,.12,v);
        c=mix(c,mix(vec3(.20,.62,.44),vec3(.337,.796,.596),uNight),max(ln*.34,mj*.62)*mix(1.,.62,uNight)*mix(mix(.34,1.,smoothstep(-.1,.4,vC.x/vC.y)),.42,uTall)); // quiet behind the text column
        c=mix(c,sky(0.),smoothstep(18.,92.,vD));${out}}`})
  const floor=new Mesh(ground,gm),roof=new Mesh(ground,gm);roof.scale.y=-1;roof.position.y=25;floor.frustumCulled=roof.frustumCulled=false
  const dome=new Mesh(new PlaneGeometry(2,2),new ShaderMaterial({uniforms:U,depthTest:false,depthWrite:false,vertexShader:`varying vec2 v;void main(){v=position.xy;gl_Position=vec4(position.xy,1.,1.);}`,
    fragmentShader:`varying vec2 v;uniform float uHor;${pal}void main(){vec3 c=sky(max(0.,abs(v.y-uHor)-.05));${out}}`}));dome.renderOrder=-1;dome.frustumCulled=false
  // the logo dot as the sun, the logo ring as gates
  const solid=(a,b,far)=>new ShaderMaterial({uniforms:{...U,uFar:{value:far}},vertexShader:`varying vec3 n;varying float d;void main(){n=normalize(mat3(modelMatrix)*normal);vec4 m=modelViewMatrix*vec4(position,1.);d=-m.z;gl_Position=projectionMatrix*m;}`,
    fragmentShader:`varying vec3 n;varying float d;uniform float uFar;${pal}void main(){float l=clamp(dot(normalize(n),normalize(vec3(-.5,.7,.5)))*.5+.5,0.,1.);vec3 c=mix(${a},${b},l);c=mix(c,sky(.0),smoothstep(20.,uFar,d));${out}}`})
  const sun=new Mesh(new SphereGeometry(9,48,32),solid('mix(vec3(.30,.72,.54),vec3(.05,.17,.125),uNight)','mix(vec3(.55,.92,.76),vec3(.14,.38,.285),uNight)',260.));sun.position.set(19,11,-88)
  const gates=[[-15,3,-30,1.5,.5],[14,1.5,-52,2.5,-.42],[-8,2,-80,3.6,.12],[27,4,-34,1.7,-.75]].map(([x,y,z,k,ry])=>{const m=new Mesh(gateGeo,solid('mix(vec3(.47,.76,.63),vec3(.015,.03,.025),uNight)','mix(vec3(.98,.995,.985),vec3(.09,.26,.195),uNight)',150.));m.scale.setScalar(k);m.userData={x,y,z,ry};return m})
  const orbs=[[6,14.5,-26,.8],[11,15,-40,1.2],[25,14,-58,1.6],[9,7,-62,1]].map(([x,y,z,k])=>{const m=new Mesh(orbGeo,sun.material);m.scale.setScalar(k);m.userData={x,y,z};return m})
  s.add(dome,floor,roof,sun,...gates,...orbs)
  return{scene:s,cam,set(go,night,px,py,portrait){U.uGo.value=go;U.uNight.value=night;cam.position.set(px*3,5.6-py*1.2,9);cam.lookAt(px*5,8.2-py*2,-40);cam.updateMatrixWorld();U.uHor.value=far.set(px*5,cam.position.y,-9999).project(cam).y
    sun.position.x=portrait?5:19;U.uTall.value=portrait?1:0
    const L=95,wrap=z=>{let v=(z+go)%L;return v>8?v-L:v};gates.forEach(m=>{const d=m.userData;m.position.set(d.x*(portrait?.5:1),d.y,wrap(d.z));m.rotation.set(0,d.ry+go*.012,.06)})
    orbs.forEach((m,i)=>{const d=m.userData;m.position.set(d.x*(portrait?.5:1),d.y+Math.sin(go*.12+i*2)*1.2,wrap(d.z))})}}
}
const gateGeo=ring(6,7.6,2,.55,.7),orbGeo=new SphereGeometry(1,24,18)

/* ---------- objects: make(state) -> {root, w, h, step(k)} ---------- */
const go=(o,k,g,r)=>{const v=o[k];if(Math.abs(g-v)<.0006){o[k]=g;return 0}o[k]=v+(g-v)*r;return 1}
function photoObject(A,spec,img,map){
  const root=new Group(),W=3,H=4,V=W/360,blank=document.createElement('canvas')
  const ph=flat(card(W,H,.13),tex(photo(blank,img,map,spec,.75,{stamp:false,px:900})))
  const full=tex(photo(document.createElement('canvas'),img,map,spec,.75,{px:1080})),bare=ph.material.map
  const l=layout(document.createElement('canvas').getContext('2d'),spec,360),K=5
  const part=(name,x0,w)=>{const m=flat(card(w*V,l.h*V,.066),tex(cv(w*K,l.h*K,x=>{x.scale(K,K);x.translate(-x0,-(480-8-l.h));bar(x,spec,360,480,map,name)})),{transparent:true});m.userData={x:(x0+w/2-180)*V,y:-(480-8-l.h/2-240)*V};return m}
  const mp=part('map',l.x0,l.tile),tx=part('card',l.x0+l.tile+4,l.outer-l.tile-4)
  const g=half(3.38,4.38,.6,.2,.16),m=RING,R=new Mesh(g,m),L=new Mesh(g,m),dot=new Mesh(new SphereGeometry(.13,36,24),mint())
  L.rotation.z=Math.PI;const frame=new Group();frame.add(R,L);root.add(ph,mp,tx,frame,dot)
  const s={open:A.open?+A.open:0,brk:0,drop:0};const still=matchMedia('(prefers-reduced-motion:reduce)').matches
  return{root,w:3.5,h:4.6,step(d){const e=d.edit||'';let b=0;const r=still?1:.12
    b|=go(s,'open',+(d.open||0),r);b|=go(s,'brk',e?1:0,still?1:.16);b|=go(s,'drop',e?1:0,still?1:.09)
    const isFlat='edit'in d;mp.visible=tx.visible=!isFlat;ph.material.map=isFlat?full:bare;ph.material.color.setScalar(e=='bright'?2.2:1)
    const z=e=='crop'?.84:1;full.repeat.set(z,z);full.offset.set((1-z)/2,0)
    const o=s.open,a=ease(clamp(o/.5)),q=ease(clamp((o-.15)/.6)),c=ease(clamp((o-.35)/.65)),k=s.brk,f=s.drop
    ph.position.z=-1.5*a;mp.position.set(mp.userData.x+.1*q,mp.userData.y+2.5*q,.03+.5*q);mp.scale.setScalar(1+.5*q);tx.position.set(tx.userData.x-.3*c,tx.userData.y+1.15*c,.03+1.35*c)
    frame.position.z=-.08+2.05*c;R.position.set(.34*k,-.16*k,.1*k);R.rotation.z=-.13*k;L.position.set(-.3*k,.1*k,.16-.0*k);L.rotation.set(0,0,Math.PI-.09*k);L.position.z=0
    dot.position.set(1.3-.3*f,1.73-4.55*f*f,.1+2.05*c+.7*f);dot.scale.setScalar(1+.9*c+.5*f);root.rotation.set(-.04+.12*c,-.2-.44*q+.1*k,0);root.position.set(-.42*q,0,0);root.scale.setScalar(1-.1*q);return b}}
}
function zeroObject(d0){
  const root=new Group(),tall='tall'in d0,f=new Mesh(tall?ring(3.3,4.3,1.35,.46,.5):ring(4,4,1.33,.4,.5),RING),dot=new Mesh(new SphereGeometry(.52,48,32),mint());f.position.z=-.25;root.add(f,dot)
  const s={p:0,l:d0.lost?1:0};return{root,w:tall?3.4:4.1,h:4.4,step(d){let b=go(s,'p',d.hit?1:0,.14);b|=go(s,'l',d.lost?1:0,.1);const q=s.l;const p=Math.sin(s.p*Math.PI);dot.position.set(1.95*q,-1.75*q+Math.sin(q*Math.PI)*.8,.9*q+p*1.6);root.rotation.set(.1,-.42+s.p*Math.PI*2,.02);if(!b&&s.p==1){s.p=0;delete d.hit}return b}}
}
const mono=(t,o={})=>tex(cv(o.w||512,o.h||96,x=>{x.fillStyle=o.bg||'#fff';x.fillRect(0,0,x.canvas.width,x.canvas.height);x.fillStyle=o.fg||'#0C0E10';x.font=`600 ${o.px||50}px "Google Sans Code",monospace`;x.textBaseline='middle';x.fillText(t,o.x??24,x.canvas.height/2+3)}))
function blocksObject(d){
  const root=new Group(),sizes=d.sizes.split(',').map(Number),max=Math.max(...sizes),abi=d.abi.split(','),H=v=>.5+3.1*v/max
  const s={},b=sizes.map((v,i)=>{const h=H(v),g=new Group(),m=new Mesh(block(.98,h,.98,.16),new MeshStandardMaterial({color:INK,roughness:.36,metalness:.1})),t=flat(new PlaneGeometry(.86,.24),tex(cv(344,96,x=>{x.clearRect(0,0,344,96);x.fillStyle='#fff';x.font='600 56px "Google Sans Code",monospace';x.textAlign='center';x.textBaseline='middle';x.fillText(v.toFixed(1)+' MB',172,50)})),{transparent:true});t.position.set(0,h/2-.28,.53);g.add(m,t);g.userData={y:-1.9+h/2,x:(i-1.5)*1.16,m,t};s[i]=0;root.add(g);return g})
  const slab=new Mesh(block(5,.16,1.7,.07),new MeshStandardMaterial({color:0xF7F6F4,roughness:.8}));slab.position.set(0,-2,.12);root.add(slab)
  const A=new Color(INK),B=new Color(MINT);return{root,w:5.1,h:4.6,step(e){let n=0;b.forEach((g,i)=>{n|=go(s,i,e.pick==abi[i]?1:0,.16);const q=s[i];g.position.set(g.userData.x,g.userData.y,.42*q);g.userData.m.material.color.lerpColors(A,B,q);g.userData.t.material.color.setScalar(1-q*.995)});root.rotation.set(.2,-.42,0);return n}}
}
// The same four photos as rows, pins, a joined-up shape and report pages
function filesObject(imgs){
  const root=new Group(),C=Object.values(STAMPS).map(s=>s.at),pos=[[-1.5,.55],[.35,1.05],[1.5,-.15],[-.35,-1]]
  const plate=new Mesh(block(4.7,3.7,.12,.35),new MeshStandardMaterial({color:0xF7F6F4,roughness:.8}))
  const top=flat(card(4.6,3.6,.32),tex(cv(920,720,x=>{x.fillStyle='#e9f5ef';x.fillRect(0,0,920,720);x.lineWidth=3;const f=(u,v)=>Math.sin(u*.0085+Math.sin(v*.006))*1.3+Math.cos(v*.0105+u*.003)*1.1;
    for(let l=-2.2;l<2.3;l+=.4){x.strokeStyle=Math.abs(l)<.1?'#2f9c70':'#8fd9b7';x.beginPath();for(let v=0;v<720;v+=12)for(let u=0;u<920;u+=12){const p=[[u,v],[u+12,v],[u+12,v+12],[u,v+12]],q=p.map(([a,b])=>f(a,b)-l),c=[];for(let i=0;i<4;i++){const j=(i+1)%4;if(q[i]*q[j]<0){const t=q[i]/(q[i]-q[j]);c.push([p[i][0]+(p[j][0]-p[i][0])*t,p[i][1]+(p[j][1]-p[i][1])*t])}}if(c.length>1){x.moveTo(...c[0]);x.lineTo(...c[1])}}x.stroke()}})));top.position.z=.085
  const base=new Group();base.add(plate,top);root.add(base)
  const pages=[0,1].map(()=>{const m=new Mesh(block(2.05,2.9,.02,.06),new MeshStandardMaterial({color:0xffffff,roughness:.9}));root.add(m);return m})
  const cards=imgs.map(i=>{const m=flat(card(1.2,.9,.06),tex(cv(480,360,x=>{const k=Math.max(480/i.width,360/i.height);x.drawImage(i,(480-i.width*k)/2,(360-i.height*k)/2,i.width*k,i.height*k)})));root.add(m);return m})
  const tags=C.map(t=>{const m=flat(card(2.7,.42,.08),mono(t,{w:810,h:126,px:58,x:36}));root.add(m);return m})
  const pins=C.map(()=>{const m=new Mesh(new SphereGeometry(.15,28,20),mint());root.add(m);return m})
  const stems=C.map(()=>{const m=new Mesh(new SphereGeometry(.5,8,6),RING);root.add(m);return m})
  const pts=pos.map(([x,y])=>new Vector3(x,y,.2));const loop=new Line(new BufferGeometry().setFromPoints([...pts,pts[0]]),new LineBasicMaterial({color:0x1d7a55}));
  const tube=pts.map((p,i)=>{const q=pts[(i+1)%4],m=new Mesh(new PlaneGeometry(p.distanceTo(q),.05),new MeshBasicMaterial({color:0x1d7a55,side:DoubleSide}));m.position.lerpVectors(p,q,.5);m.rotation.z=Math.atan2(q.y-p.y,q.x-p.x);base.add(m);return m})
  const S={csv:0,kml:0,geojson:0,pdf:0};let first=true
  return{root,w:5.4,h:4.4,step(d){let n=0,sum=0;const f=d.format||'csv';for(const k in S){if(first)S[k]=k==f?1:0;n|=go(S,k,k==f?1:0,.13);sum+=S[k]}first=false;const{csv:a,kml:b,geojson:c,pdf:e}=S,mix=(p,q,r,t)=>(p*a+q*b+r*c+t*e)/sum
    const m=clamp(b+c);base.visible=m>.02;base.scale.setScalar(.8+.2*m);base.position.z=-2*(1-m)-.2;tube.forEach(t=>{t.visible=c>.05;t.scale.x=Math.max(.02,c)})
    pages.forEach((p,i)=>{p.visible=e>.02;p.scale.setScalar(.8+.2*e);p.position.set((i?1.12:-1.12),i?-.1:.1,-.25-1.6*(1-e));p.rotation.z=(i?-.05:.04)*e})
    cards.forEach((o,i)=>{const[x,y]=pos[i],r=1.62-i*1.08;o.position.set(mix(-1.75,x,x,i<2?-1.12:1.12),mix(r,y+.1,y+.1,(i%2?-.68:.78)+(i<2?.1:-.1)),mix(0,1.25,.3,-.18));o.scale.setScalar(mix(1,.82,.34,1.32));o.rotation.x=m*.55*b
      tags[i].visible=a>.03;tags[i].position.set(.6+1.4*(1-a),r,-.02);tags[i].scale.setScalar(.7+.3*a)
      pins[i].visible=stems[i].visible=m>.02;pins[i].position.set(x,y-.0,.18+.1*c);pins[i].scale.setScalar(Math.max(.01,m));stems[i].position.set(x,y+.03,.62);stems[i].scale.set(.05,.05,Math.max(.01,b));if(b<.05)stems[i].visible=false})
    root.rotation.set(mix(0,-.92,-.92,-.05),mix(-.3,-.12,-.12,-.26),mix(0,-.2,-.2,0));return n}}
}

/* ---------- run ---------- */
export async function start(canvas,base){
  const touch=matchMedia('(pointer:coarse)').matches,still=matchMedia('(prefers-reduced-motion:reduce)').matches
  const r=new WebGLRenderer({canvas,antialias:true,failIfMajorPerformanceCaveat:!/soft/.test(location.hash)});r.autoClear=false
  let dpr=Math.min(devicePixelRatio,touch?1.5:2);r.setPixelRatio(dpr)
  const L=land(touch),sc=new Scene(),cam=new PerspectiveCamera(26,1,.1,100),Z=20;cam.position.z=Z
  sc.add(new HemisphereLight(0xffffff,0x9fb8ac,2.2));const key=new DirectionalLight(0xffffff,2.6);key.position.set(3,5,6);sc.add(key)
  const els=[...document.querySelectorAll('[data-stage]')],kinds=new Set(els.map(e=>e.dataset.stage)),u=f=>base+'assets/'+f
  await Promise.all(['600 11px Poppins','500 11px Poppins','400 11px Poppins','500 11px StampMono','700 11px StampMono','600 40px "Google Sans Code"'].map(f=>document.fonts.load(f)))
  const pair=kinds.has('photo')?await Promise.all([load(u('scene/repair.webp')),load(u('scene/repair-map.webp'))]):0
  const four=kinds.has('files')?await Promise.all(['repair','metro','campus','pier'].map(n=>load(u('photos/'+n+'-s.webp')))):0
  const stages=els.map(el=>{const k=el.dataset.stage,o=k=='photo'?photoObject(el.dataset,STAMPS.repair,...pair):k=='zero'?zeroObject(el.dataset):k=='blocks'?blocksObject(el.dataset):filesObject(four)
    const hold=new Group(),spin=new Group();spin.add(o.root);hold.add(spin);sc.add(hold);const st={el,o,hold,spin,r:0,g:0,t:0,seen:false}
    let d=null;el.onpointerdown=e=>{if(e.target.closest('button,a'))return;d=[e.clientX,st.g];if(e.pointerType=='mouse'){el.setPointerCapture(e.pointerId);e.preventDefault()}}
    el.onpointermove=e=>{if(d){st.g=Math.max(-1.5,Math.min(1.5,d[1]+(e.clientX-d[0])*.008));ask()}};el.onpointerup=el.onpointercancel=()=>{if(d){d=null;st.g=0;ask()}};return st})
  let W=0,H=0,queued=false,slow=0,last=0,live=true;const S={go:scrollY/innerHeight*4,n:document.documentElement.dataset.tone=='night'?1:0,px:0,py:0,in:still?1:0},G={px:0,py:0}
  const draw=t=>{queued=false;if(!live)return;const dt=t-last;last=t;if(dt<120){slow=dt>26?slow+1:Math.max(0,slow-1);if(slow>24&&dpr>1){dpr=1;slow=0;r.setPixelRatio(1);r.setSize(W,H,false)}}
    let b=0;const k=still?1:.09;b|=go(S,'go',scrollY/innerHeight*4,k);b|=go(S,'n',document.documentElement.dataset.tone=='night'?1:0,still?1:.1);b|=go(S,'px',G.px,.06);b|=go(S,'py',G.py,.06);b|=go(S,'in',1,.045)
    RING.color.lerpColors(DAY,NIGHT,S.n);L.set(still?0:S.go-(1-S.in)*14,S.n,S.px,S.py,W/H<.9);r.clear();r.render(L.scene,L.cam);r.clearDepth()
    const V=2*Z*Math.tan(cam.fov*Math.PI/360),u=V/H;let any=false
    for(const s of stages){const q=s.el.getBoundingClientRect();s.hold.visible=q.bottom>-H*.15&&q.top<H*1.15&&q.width>0;if(!s.hold.visible)continue;any=true
      const k=Math.min(q.width/s.o.w,q.height/s.o.h),room=(q.width-s.o.w*k)/2,cx=q.left+q.width/2+(W<=800?0:q.left>W/2?room:-room)
      s.hold.position.set((cx-W/2)*u,-(q.top+q.height/2-H/2)*u,0);s.hold.scale.setScalar(k*u);const x=Math.round(cx-q.left-q.width/2);if(x!==s.x)s.el.style.setProperty('--turn',(s.x=x)+'px');b|=s.o.step(s.el.dataset);b|=go(s,'r',s.g,.14);s.spin.rotation.set(S.py*.25,s.r+S.px*.3-(1-S.in)*.9,0)}
    if(any)r.render(sc,cam);if(b)ask()}
  const ask=()=>{if(!queued){queued=true;requestAnimationFrame(draw)}}
  const size=()=>{const w=canvas.clientWidth,h=canvas.clientHeight;if(w==W&&h==H)return;W=w;H=h;r.setSize(W,H,false);L.cam.aspect=cam.aspect=W/H;L.cam.fov=W/H<.9?58:46;L.cam.updateProjectionMatrix();cam.updateProjectionMatrix();ask()}
  addEventListener('scroll',ask,{passive:true});addEventListener('resize',size);new MutationObserver(ask).observe(document.documentElement,{subtree:true,attributes:true,attributeFilter:['data-tone','data-open','data-edit','data-format','data-pick','data-hit','data-lost']})
  if(!touch&&!still)addEventListener('pointermove',e=>{G.px=e.clientX/innerWidth-.5;G.py=e.clientY/innerHeight-.5;ask()},{passive:true})
  document.addEventListener('visibilitychange',()=>{live=!document.hidden;if(live)ask()})
  canvas.addEventListener('webglcontextlost',()=>document.documentElement.classList.remove('gl'));canvas.addEventListener('webglcontextrestored',ask)
  // used by tools/shots.py to save the still pictures: one object on a clear ground
  canvas.snap=(i,px)=>{const s=stages[i],c=new PerspectiveCamera(26,s.o.w/s.o.h,.1,100);c.position.z=Z;for(const x of stages)x.hold.visible=x==s;s.hold.position.set(0,0,0);s.hold.scale.setScalar(2*Z*Math.tan(13*Math.PI/180)/s.o.h*.92);s.spin.rotation.set(0,0,0);for(let n=0;n<200;n++)s.o.step(s.el.dataset);r.setPixelRatio(1);r.setSize(px,Math.round(px*s.o.h/s.o.w),false);r.setClearColor(0,0);r.clear();r.render(sc,c);const d=canvas.toDataURL('image/png');W=0;r.setPixelRatio(dpr);size();return d}
  size();draw(0);document.documentElement.classList.add('gl')
}

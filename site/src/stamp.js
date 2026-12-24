// The app's Bar stamp (StampPainter.kt / StampTokens.kt), in the same reference units: short side = 360
const P='Poppins,sans-serif',M='StampMono,monospace'
const F={title:[600,11,14,P,'#fff'],body:[400,8.5,11,P,'rgba(255,255,255,.9)'],data:[500,8.5,11,M,'#fff'],note:[500,8.5,11,P,'#fff'],meta:[500,7.5,10,M,'rgba(255,255,255,.9)']}
const wrap=(x,t,w)=>{const o=[];let l='';for(const s of t.split(' ')){const n=l?l+' '+s:s;if(l&&x.measureText(n).width>w){o.push(l);l=s}else l=n}o.push(l);return o}
const box=(x,a,b,w,h)=>{x.beginPath();x.roundRect(a,b,w,h,8)}
export function layout(x,s,W){
  const outer=Math.min(W-16,560);let h=28,tile=0,L=[]
  for(let i=0;i<5;i++){tile=s.map===false?-4:Math.min(h,outer*.28);const tw=outer-tile-4-16;L=[]
    for(const[k,t]of s.lines){const f=F[k];x.font=`${f[0]} ${f[1]}px ${f[3]}`;wrap(x,t,k=='title'?tw-28:tw).forEach((l,j,a)=>L.push([k,l,j==a.length-1]))}
    h=Math.max(28,L.reduce((n,[k])=>n+F[k][2]+1.5,-1.5)+12+(s.mark===false?0:11.5))}
  return{outer,tile,h,L,x0:(W-outer)/2}
}
// part: 'all' | 'map' | 'card'
export function bar(x,s,W,H,map,part='all'){
  const{outer,tile,h,L,x0}=layout(x,s,W),y0=H-8-h,cx=x0+tile+4,cw=outer-tile-4
  if(part!='card'&&tile>0){x.save();box(x,x0,y0,tile,h);x.clip();const m=Math.min(map.width*tile/h,map.height);x.drawImage(map,(map.width-map.height*tile/h)/2,0,map.height*tile/h,map.height,x0,y0,tile,h)
    const a=x0+tile/2,b=y0+h/2;x.fillStyle='#E53935';x.beginPath();x.arc(a,b-6,4.6,Math.PI*.85,Math.PI*.15);x.lineTo(a,b+1.5);x.fill();x.fillStyle='#fff';x.beginPath();x.arc(a,b-6.4,1.7,0,7);x.fill()
    x.fillStyle='rgba(255,255,255,.75)';x.fillRect(x0+tile-39,y0+h-6.4,39,6.4);x.fillStyle='#333';x.font='400 4.3px '+P;x.fillText('© OpenStreetMap',x0+tile-37.5,y0+h-1.7);x.restore()
    x.strokeStyle='rgba(255,255,255,.14)';x.lineWidth=1;box(x,x0,y0,tile,h);x.stroke()}
  if(part!='map'){x.fillStyle='rgba(18,20,23,.7)';if(part=='card')x.fillStyle='rgba(18,20,23,.86)';box(x,cx,y0,cw,h);x.fill();x.strokeStyle='rgba(255,255,255,.14)';x.lineWidth=1;x.stroke()
    let y=y0+6;x.textBaseline='alphabetic'
    for(const[k,l,last]of L){const f=F[k];x.font=`${f[0]} ${f[1]}px ${f[3]}`;x.fillStyle=f[4];x.fillText(l,cx+8,y+f[2]*.5+f[1]*.35)
      if(k=='title'&&last){const e=cx+8+x.measureText(l).width+5;x.fillStyle='#E9EBEC';x.beginPath();x.roundRect(e,y+2,19,10,2.5);x.fill();x.font='700 7px '+M;x.fillStyle='#0A0C0E';x.fillText(s.iso,e+3,y+9.4)}
      y+=f[2]+1.5}
    if(s.mark===false)return;x.font='500 6.5px '+M;x.letterSpacing='.6px';x.fillStyle='rgba(255,255,255,.6)';const w=x.measureText('GEOTAG').width;x.fillText('GEOTAG',cx+cw-8-w,y0+h-8);x.letterSpacing='0px'}
}
export const load=u=>new Promise((y,n)=>{const i=new Image;i.onload=()=>y(i);i.onerror=n;i.src=u})
// crop [x,y,w,h] in 0..1 of the source
export function photo(c,img,map,s,ratio,{crop=[0,0,1,1],stamp=true,px=1100}={}){
  const W=ratio>=1?360*ratio:360,H=ratio>=1?360:360/ratio;c.width=px;c.height=Math.round(px*H/W);const x=c.getContext('2d'),k=c.width/W
  let sx=crop[0]*img.width,sy=crop[1]*img.height,sw=crop[2]*img.width,sh=crop[3]*img.height
  if(sw/sh>W/H){const n=sh*W/H;sx+=(sw-n)/2;sw=n}else{const n=sw*H/W;sy+=(sh-n)/2;sh=n}
  x.drawImage(img,sx,sy,sw,sh,0,0,c.width,c.height);if(stamp){x.scale(k,k);bar(x,s,W,H,map)}return c
}

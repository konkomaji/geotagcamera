// The "set your stamp" demonstration: switches with the names they have in Settings, Stamp fields.
import {photo,load} from './stamp.js'
import {STAMPS} from './stamps.js'
export async function builder(form,canvas,base){
  await Promise.all(['600 11px Poppins','500 11px Poppins','400 11px Poppins','500 11px StampMono','700 11px StampMono'].map(f=>document.fonts.load(f)))
  const[img,map]=await Promise.all([load(base+'assets/scene/metro.webp'),load(base+'assets/scene/metro-map.webp')]),[title,addr,co,date]=STAMPS.metro.lines
  const show=()=>{const v=new FormData(form),n=String(v.get('note')||'').trim().slice(0,60),l=[title];if(v.get('address'))l.push(addr);if(v.get('coordinates'))l.push(co);if(v.get('date'))l.push(date);if(n)l.push(['note',n])
    photo(canvas,img,map,{iso:'IND',lines:l,map:!!v.get('map'),mark:!!v.get('mark')},4/3,{px:1200})}
  form.addEventListener('input',show);form.addEventListener('submit',e=>e.preventDefault());show();canvas.classList.add('ready')
}

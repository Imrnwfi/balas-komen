const $=id=>document.getElementById(id), native=window.BalasApp, KEY='balas-komen', YKEY='balas-komen-youtube';
const isAndroid=/Android/i.test(navigator.userAgent);
const PLAIN=['#FF9466','#F2C6A8','#8C4A33','#59301F'];
const uid=()=>'i'+Date.now().toString(36)+Math.random().toString(36).slice(2,6);
const el=(t,p={},...k)=>{const e=Object.assign(document.createElement(t),p);e.append(...k);return e};

/* Data. Versi 1 (app media sosial + kategori) ditukar: setiap kategori jadi petak. */
function clean(o){
  const str=v=>{if(typeof v!=='string')throw Error('data');return v};
  if(o&&!o.tiles&&Array.isArray(o.cats)&&Array.isArray(o.replies))
    o={tiles:o.cats.map((c,i)=>({id:c.id,name:c.name,color:PLAIN[i%4]})),replies:o.replies.map(r=>({...r,tile:r.cat}))};
  if(!o||!Array.isArray(o.tiles)||!Array.isArray(o.replies))throw Error('data');
  const tiles=o.tiles.map((t,i)=>({id:str(t.id),name:str(t.name),color:/^#[0-9a-f]{6}$/i.test(t.color)?t.color:PLAIN[i%4],
    icon:/^data:image\/(webp|png|jpeg);base64,[\w+/=]+$/.test(t.icon||'')?t.icon:''}));
  const replies=o.replies.map(r=>({id:r.id?String(r.id):uid(),text:str(r.text),tile:String(r.tile||'')}));
  const lost=replies.filter(r=>!tiles.some(t=>t.id===r.tile));
  if(lost.length){if(!tiles.some(t=>t.id==='lain'))tiles.push({id:'lain',name:'Lain-lain',color:PLAIN[3],icon:''});lost.forEach(r=>r.tile='lain')}
  return {v:2,tiles,replies};
}
function load(){
  try{const s=native?native.load():localStorage.getItem(KEY);if(s)return clean(JSON.parse(s))}catch(e){}
  return clean(DEFAULT_DATA);
}
let db=load(), undoState=null, timer;
function save(msg,before){
  const s=JSON.stringify(db);let ok=true;
  try{native?ok=native.save(s):localStorage.setItem(KEY,s)}catch(e){ok=false}
  draw();toast(ok?msg:'Tidak dapat disimpan di peranti ini. Buat Sandaran sekarang.',ok&&before);
}
function toast(m,before){
  $('toastText').textContent=m;undoState=before||null;$('toastUndo').hidden=!before;$('toast').hidden=false;
  clearTimeout(timer);timer=setTimeout(()=>$('toast').hidden=true,before?7000:3500);
}
$('toastUndo').onclick=()=>{db=JSON.parse(undoState);save('Dikembalikan')};

/* Warna */
const lum=c=>{const [r,g,b]=[1,3,5].map(i=>{const v=parseInt(c.slice(i,i+2),16)/255;return v<=.03928?v/12.92:((v+.055)/1.055)**2.4});return .2126*r+.7152*g+.0722*b};
const onColor=c=>lum(c)>.24?'#241009':'#FFFFFF';
const paint=(e,c)=>{e.style.background=c;e.style.color=onColor(c);return e};
/* Kecilkan logo dan cari warna utamanya. Putih dan hitam hanya menang jika tiada warna lain. */
async function readLogo(blob){
  const url=URL.createObjectURL(blob);
  try{
    const img=new Image();img.src=url;await img.decode();
    const n=88,c=el('canvas',{width:n,height:n}),x=c.getContext('2d',{willReadFrequently:true});
    const k=Math.max(n/img.naturalWidth,n/img.naturalHeight),w=img.naturalWidth*k,h=img.naturalHeight*k;
    x.drawImage(img,(n-w)/2,(n-h)/2,w,h);
    const d=x.getImageData(0,0,n,n).data,bins=new Map();
    for(let i=0;i<d.length;i+=4){
      if(d[i+3]<160)continue;
      const r=d[i],g=d[i+1],b=d[i+2],hi=Math.max(r,g,b),lo=Math.min(r,g,b),sat=hi?(hi-lo)/hi:0;
      const weight=sat<.18||hi<45?.04:.4+sat, key=(r>>5)<<6|(g>>5)<<3|b>>5, a=bins.get(key)||[0,0,0,0];
      a[0]+=weight;a[1]+=r*weight;a[2]+=g*weight;a[3]+=b*weight;bins.set(key,a);
    }
    const top=[...bins.values()].sort((a,b)=>b[0]-a[0])[0];
    const color=top?'#'+top.slice(1).map(v=>Math.round(v/top[0]).toString(16).padStart(2,'0')).join(''):PLAIN[0];
    let icon=c.toDataURL('image/webp',.86);if(!icon.startsWith('data:image/webp'))icon=c.toDataURL('image/png');
    return {icon,color};
  }finally{URL.revokeObjectURL(url)}
}
const logoOf=t=>t.icon?el('img',{className:'logo',src:t.icon,alt:''}):el('span',{className:'mono',textContent:[...t.name.trim()][0]||'?',ariaHidden:'true'});

/* Paparan: semua petak, atau satu petak (#p-id) */
const openId=()=>location.hash.startsWith('#p-')?decodeURIComponent(location.hash.slice(3)):'';
function draw(){
  const t=db.tiles.find(x=>x.id===openId()),v=$('view');
  $('homeBar').hidden=!!t;$('try').hidden=!native||!!t;
  if(!t){
    v.replaceChildren(el('div',{className:'pads'},...db.tiles.map(t=>paint(el('button',{className:'pad',onclick:()=>location.hash='p-'+encodeURIComponent(t.id)},
      logoOf(t),el('span',{textContent:t.name}),el('span',{className:'n',textContent:db.replies.filter(r=>r.tile===t.id).length})),t.color)),plusPad()));
    return;
  }
  const rs=db.replies.filter(r=>r.tile===t.id);
  v.replaceChildren(
    el('header',{},el('button',{className:'link',textContent:'Semua petak',onclick:()=>location.hash=''}),el('button',{className:'link',textContent:'Tambah jawapan',onclick:()=>openReply(null)})),
    paint(el('div',{className:'top'},logoOf(t),el('h2',{textContent:t.name}),el('button',{textContent:'Ubah',onclick:()=>openTile(t)})),t.color),
    rs.length?el('ul',{className:'answers'},...rs.map(r=>el('li',{},el('button',{className:'ans',textContent:r.text,onclick:()=>openReply(r)})))):
      el('p',{className:'empty',textContent:'Belum ada jawapan untuk '+t.name+'. Tekan Tambah jawapan.'}));
}
function plusPad(){
  const b=el('button',{className:'pad new',id:'bAdd',onclick:openApps});
  b.innerHTML='<svg viewBox="0 0 34 34" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true"><path d="M17 4v26M4 17h26"/></svg><span>Tambah app</span>';
  return b;
}

/* Tambah app: di telefon, app yang dipasang. Di web, carian App Store. */
let installed=null,wait,seq=0;
function openApps(){
  $('aFind').value='';$('aOut').replaceChildren();$('dApp').showModal();
  if(native){
    $('aMsg').textContent='Membaca app dalam telefon ini...';
    setTimeout(()=>{try{installed=JSON.parse(native.apps())}catch(e){installed=[]}
      $('aMsg').textContent=installed.length?'App dalam telefon ini.':'Senarai app tidak dapat dibaca. Buat petak sendiri.';showInstalled()},60);
  }else $('aMsg').textContent='Taip nama app dalam tutorial anda. Logo dan warna diambil automatik.';
}
const seen='IntersectionObserver' in window?new IntersectionObserver(es=>es.forEach(e=>{if(e.isIntersecting){seen.unobserve(e.target);e.target.src=native.icon(e.target.dataset.pkg)}}),{rootMargin:'200px'}):null;
function rowFor(name,img,getBlob){
  const has=()=>db.tiles.some(t=>t.name.toLowerCase()===name.toLowerCase());
  const mark=el('small',{textContent:has()?'Ditambah':'Tambah'});
  return el('li',{},el('button',{type:'button',onclick:async()=>{
    if(has()||mark.textContent==='...')return;mark.textContent='...';
    try{const l=await readLogo(await getBlob());const at=db.tiles.findIndex(t=>!t.icon);db.tiles.splice(at<0?db.tiles.length:at,0,{id:uid(),name:name.slice(0,40),...l});mark.textContent='Ditambah';save(name+' ditambah')}
    catch(e){mark.textContent='Tambah';$('aMsg').textContent='Logo tidak dapat dibaca. Cuba lagi, atau buat petak sendiri.'}
  }},img,el('span',{textContent:name}),mark));
}
function showInstalled(){
  const q=$('aFind').value.trim().toLowerCase();
  $('aOut').replaceChildren(...installed.filter(a=>a.name.toLowerCase().includes(q)).map(a=>{
    const img=el('img',{className:'logo',alt:''});img.dataset.pkg=a.pkg;seen?seen.observe(img):img.src=native.icon(a.pkg);
    return rowFor(a.name,img,async()=>toBlob(native.icon(a.pkg)));
  }));
}
function toBlob(u){const [h,b]=u.split(','),s=atob(b),a=new Uint8Array(s.length);for(let i=0;i<s.length;i++)a[i]=s.charCodeAt(i);return new Blob([a],{type:h.slice(5,h.indexOf(';'))})}
/* Nama di App Store selalunya "Nama: slogan". */
const shortName=s=>s.split(/\s*(?:[:|–—]|\s-\s)\s*/)[0].trim()||s;
async function searchStore(){
  const q=$('aFind').value.trim(),me=++seq;
  if(q.length<2){$('aOut').replaceChildren();return}
  $('aMsg').textContent='Mencari...';
  try{
    const r=await fetch('https://itunes.apple.com/search?'+new URLSearchParams({term:q,country:'my',entity:'software',limit:12}));
    const j=await r.json();if(me!==seq)return;
    const list=j.results.filter(a=>/^https:\/\/[\w.-]+\.mzstatic\.com\//.test(a.artworkUrl100||''));
    $('aMsg').textContent=list.length?'Tekan app untuk tambah.':'App tidak dijumpai. Semak ejaan, atau buat petak sendiri.';
    $('aOut').replaceChildren(...list.map(a=>rowFor(shortName(a.trackName),el('img',{className:'logo',alt:'',src:a.artworkUrl100}),async()=>(await fetch(a.artworkUrl100,{cache:'reload'})).blob())));
  }catch(e){if(me===seq)$('aMsg').textContent='Carian tidak dapat dibuat. Semak internet, atau buat petak sendiri.'}
}
$('aFind').oninput=()=>{if(native){if(installed)showInstalled();return}clearTimeout(wait);wait=setTimeout(searchStore,400)};
$('fApp').onsubmit=e=>{e.preventDefault();if(!native){clearTimeout(wait);searchStore()}};
$('aOwn').onclick=()=>{const n=$('aFind').value.trim();$('dApp').close();openTile(null,n)};

/* Ubah petak */
let tile=null,icon='';
function showTile(){$('tShow').replaceChildren(logoOf({icon,name:$('tName').value}),el('span',{textContent:$('tName').value||'Nama'}));paint($('tShow'),$('tColor').value)}
function openTile(t,name=''){
  tile=t;icon=t?t.icon:'';$('tTile').textContent=t?'Ubah petak':'Petak baharu';
  $('tName').value=t?t.name:name;$('tColor').value=t?t.color:PLAIN[db.tiles.length%4];$('tLogo').value='';$('tMore').hidden=!t;showTile();$('dTile').showModal();
}
$('tName').oninput=$('tColor').oninput=showTile;
$('tLogo').onchange=async e=>{const f=e.target.files[0];if(!f)return;
  try{const l=await readLogo(f);icon=l.icon;$('tColor').value=l.color;showTile()}catch(x){toast('Gambar ini tidak dapat dibaca. Guna PNG atau JPG.')}};
$('fTile').onsubmit=e=>{e.preventDefault();const name=$('tName').value.trim();if(!name)return $('tName').focus();
  const v={name,icon,color:$('tColor').value};tile?Object.assign(tile,v):db.tiles.push({id:uid(),...v});$('dTile').close();save('Petak disimpan')};
$('tFirst').onclick=()=>{db.tiles=[tile,...db.tiles.filter(t=>t!==tile)];$('dTile').close();save('Petak diletak paling depan')};
$('tDel').onclick=()=>{const b=JSON.stringify(db),n=db.replies.filter(r=>r.tile===tile.id).length;
  db.replies=db.replies.filter(r=>r.tile!==tile.id);db.tiles=db.tiles.filter(t=>t!==tile);$('dTile').close();location.hash='';save(n?`Petak dan ${n} jawapan dipadam`:'Petak dipadam',b)};

/* Jawapan */
let editing=null,fromYt=false;
function openReply(r,quote){
  if(!db.tiles.length){toast('Tambah petak dulu.');return}
  $('rQuote').hidden=!quote;$('rQuote').textContent=quote||'';
  editing=r;$('tReply').textContent=r?'Ubah jawapan':'Tambah jawapan';$('rText').value=r?r.text:'';
  $('rTile').replaceChildren(...db.tiles.map(t=>new Option(t.name,t.id)));
  $('rTile').value=r?r.tile:db.tiles.some(t=>t.id===openId())?openId():db.tiles[0].id;
  $('rMore').hidden=!r;$('dReply').showModal();
}
$('fReply').onsubmit=e=>{e.preventDefault();const text=$('rText').value.trim();if(!text)return $('rText').focus();
  const v={text,tile:$('rTile').value};editing?Object.assign(editing,v):db.replies.unshift({id:uid(),...v});$('dReply').close();save('Jawapan disimpan')};
$('rTop').onclick=()=>{db.replies=[editing,...db.replies.filter(r=>r!==editing)];$('dReply').close();save('Jawapan diletak paling atas')};
$('rDel').onclick=()=>{const b=JSON.stringify(db);db.replies=db.replies.filter(r=>r!==editing);$('dReply').close();save('Jawapan dipadam',b)};
$('dReply').addEventListener('close',()=>{if(fromYt){fromYt=false;$('dYt').showModal()}});

/* YouTube: hanya di web, kerana app keyboard sengaja tiada internet. */
let groups=[],shown=20;
$('yOrigin').textContent=location.origin+'/*';
$('bYt').onclick=()=>{
  try{const o=JSON.parse(localStorage.getItem(YKEY))||{};$('yWhere').value=$('yWhere').value||o.where||'';$('yKey').value=$('yKey').value||o.key||''}catch(e){}
  if(!$('yKey').value)$('yHelp').open=true;
  $('dYt').showModal()};
$('fYt').onsubmit=async e=>{e.preventDefault();
  const where=$('yWhere').value.trim(),key=$('yKey').value.trim(),say=t=>{$('yMsg').hidden=false;$('yMsg').textContent=t};
  $('yGo').disabled=true;groups=[];shown=20;drawGroups();say('Membaca komen...');
  try{
    const cs=await YT.read(where,key,10,n=>say(`Membaca komen... ${n} setakat ini`));
    try{localStorage.setItem(YKEY,JSON.stringify({where,key}))}catch(x){}
    $('yHelp').open=false;groups=YT.group(cs);
    say(!cs.length?'Tiada komen dijumpai.':groups.length?`${cs.length} komen terbaru dibaca. ${groups.length} jenis komen ditanya atau disebut oleh lebih seorang.`:`${cs.length} komen dibaca, tetapi tiada yang serupa.`);
  }catch(x){say(x.message)}
  $('yGo').disabled=false;drawGroups()};
function drawGroups(){
  $('yOnly').hidden=!groups.length;
  const gs=groups.filter(g=>!$('yQ').checked||g.question);
  $('yOut').replaceChildren(...gs.slice(0,shown).map(g=>el('li',{className:'group'},
    el('div',{className:'count'},String(g.people),el('small',{textContent:'orang'})),
    el('div',{},el('p',{textContent:g.items[0].text}),el('div',{className:'acts'},
      el('button',{type:'button',className:'link',textContent:'Tulis jawapan',onclick:()=>{fromYt=true;$('dYt').close();openReply(null,g.items[0].text)}}),
      el('details',{},el('summary',{textContent:'Lihat komen'}),el('ul',{},...g.items.slice(0,15).map(c=>el('li',{},c.text+' ',
        ...(c.video?[el('a',{href:`https://www.youtube.com/watch?v=${encodeURIComponent(c.video)}&lc=${encodeURIComponent(c.id)}`,target:'_blank',rel:'noopener',textContent:'Buka'})]:[])))))))
    )),...(gs.length>shown?[el('li',{},el('button',{type:'button',className:'btn',textContent:'Tunjuk lagi',onclick:()=>{shown+=20;drawGroups()}}))]:[]));
}
$('yQ').onchange=drawGroups;

/* Sandaran dan hantar */
$('bBackup').onclick=()=>{$('dText').value=JSON.stringify(db);$('dErr').hidden=true;$('dData').showModal()};
$('dCopy').onclick=async()=>{const t=$('dText');let ok;
  try{await navigator.clipboard.writeText(t.value);ok=true}catch(e){t.focus();t.select();ok=document.execCommand('copy')}
  $('dCopy').textContent=ok?'Data disalin':'Tekan lama pada teks untuk salin';setTimeout(()=>$('dCopy').textContent='Salin data',2500)};
$('fData').onsubmit=e=>{e.preventDefault();const before=JSON.stringify(db);
  try{db=clean(JSON.parse($('dText').value))}catch(x){$('dErr').hidden=false;return}
  $('dData').close();save(db.replies.length+' jawapan dimuatkan',before)};
document.querySelectorAll('[data-close]').forEach(b=>b.onclick=()=>b.closest('dialog').close());
function sendUrl(){
  const bytes=new TextEncoder().encode(JSON.stringify(db));let s='';bytes.forEach(b=>s+=String.fromCharCode(b));
  const d=btoa(s).replace(/\+/g,'-').replace(/\//g,'_').replace(/=+$/,'');
  return `intent://import?d=${d}#Intent;scheme=balaskomen;package=my.balaskomen;S.browser_fallback_url=${encodeURIComponent(location.href.split('#')[0]+'#pasang')};end`;
}
$('bSend').textContent=isAndroid?'Hantar ke keyboard':'Salin data untuk telefon';
$('bSend').onclick=()=>{
  if(!isAndroid)return $('bBackup').click();
  const u=sendUrl();if(u.length>300000)return toast('Data terlalu besar untuk dihantar. Guna Sandaran.');
  location.href=u;
};
function route(){$('install').hidden=location.hash!=='#pasang';draw();scrollTo(0,0)}
addEventListener('hashchange',route);
window.refreshStatus=()=>{
  if(!native)return;const s=native.status();$('setup').hidden=s===2;
  $('setupText').textContent=s?'Keyboard sudah dihidupkan. Sekarang pilih Balas Komen sebagai keyboard.':'Hidupkan Balas Komen dalam senarai keyboard telefon, kemudian kembali ke sini.';
  $('setupBtn').textContent=s?'Pilih keyboard':'Buka tetapan keyboard';
  $('setupBtn').onclick=()=>s?native.pickKeyboard():native.enableKeyboard();
};
route();
if(native){$('send').hidden=true;$('bYt').hidden=true;refreshStatus()}
else if(isAndroid){let first=true;try{first=localStorage.getItem('balas-komen-app')!=='1.2'}catch(e){}
  if(first)$('install').hidden=false;
  document.querySelector('#install a').addEventListener('click',()=>{try{localStorage.setItem('balas-komen-app','1.2')}catch(e){}})}

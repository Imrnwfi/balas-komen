const $=id=>document.getElementById(id), native=window.BalasApp, KEY='balas-komen', YKEY='balas-komen-youtube';
const isAndroid=/Android/i.test(navigator.userAgent);
const PLAIN=['#FF9466','#F2C6A8','#8C4A33','#59301F'];
const uid=()=>'i'+Date.now().toString(36)+Math.random().toString(36).slice(2,6);
const el=(t,p={},...k)=>{const e=Object.assign(document.createElement(t),p);e.append(...k);return e};

/* Asal logo, supaya ia boleh dikemas kini sendiri: store + art (App Store) atau pkg (app dalam telefon).
   own = warna dipilih sendiri. lock = logo dipilih sendiri, jangan sentuh. */
function origin(t){
  const o={};
  if(Number.isSafeInteger(t.store)&&t.store>0)o.store=t.store;
  if(/^[a-z0-9]{1,12}$/.test(t.art||''))o.art=t.art;
  if(/^[A-Za-z][\w.]{2,150}$/.test(t.pkg||''))o.pkg=t.pkg;
  if(t.own===true)o.own=true;
  if(t.lock===true)o.lock=true;
  return o;
}
const same=s=>s.toLowerCase().normalize('NFKD').replace(/[^a-z0-9]/g,'');
/* Tanda ringkas bagi alamat logo. Apple menukar alamat setiap kali logo bertukar. */
const artOf=u=>{let h=5381;for(const c of new URL(u).pathname)h=(h*33^c.charCodeAt(0))>>>0;return h.toString(36)};
const fromStore=a=>({store:a.trackId,art:artOf(a.artworkUrl100)});

/* Data. Versi 1 (app media sosial + kategori) ditukar: setiap kategori jadi petak. */
function clean(o){
  const str=v=>{if(typeof v!=='string')throw Error('data');return v};
  if(o&&!o.tiles&&Array.isArray(o.cats)&&Array.isArray(o.replies))
    o={tiles:o.cats.map((c,i)=>({id:c.id,name:c.name,color:PLAIN[i%4]})),replies:o.replies.map(r=>({...r,tile:r.cat}))};
  if(!o||!Array.isArray(o.tiles)||!Array.isArray(o.replies))throw Error('data');
  const tiles=o.tiles.map((t,i)=>({id:str(t.id),name:str(t.name),color:/^#[0-9a-f]{6}$/i.test(t.color)?t.color:PLAIN[i%4],
    icon:/^data:image\/(webp|png|jpeg);base64,[\w+/=]+$/.test(t.icon||'')?t.icon:'',...origin(t)}));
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

/* Perkataan panjang seperti CelcomDigi dikecilkan sedikit supaya tidak terpotong. */
const nameOf=t=>{const n=Math.max(...t.name.split(/\s+/).map(w=>w.length)),e=el('span',{textContent:t.name});if(n>8)e.style.fontSize=Math.max(.72,8.3/n)+'em';return e};

/* Paparan: semua petak, atau satu petak (#p-id) */
const openId=()=>location.hash.startsWith('#p-')?decodeURIComponent(location.hash.slice(3)):'';
function draw(){
  const t=db.tiles.find(x=>x.id===openId()),v=$('view');
  $('homeBar').hidden=!!t;$('try').hidden=!native||!!t;
  if(!t){
    v.replaceChildren(el('div',{className:'pads'},...db.tiles.map(t=>paint(el('button',{className:'pad',onclick:()=>location.hash='p-'+encodeURIComponent(t.id)},
      logoOf(t),nameOf(t),el('span',{className:'n',textContent:db.replies.filter(r=>r.tile===t.id).length})),t.color)),plusPad()));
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
  }else $('aMsg').textContent='Taip nama app, atau tampal link dari Google Play, App Store atau laman app itu.';
}
const seen='IntersectionObserver' in window?new IntersectionObserver(es=>es.forEach(e=>{if(e.isIntersecting){seen.unobserve(e.target);e.target.src=native.icon(e.target.dataset.pkg)}}),{rootMargin:'200px'}):null;
function rowFor(name,img,getBlob,src={}){
  const has=()=>db.tiles.some(t=>t.name.toLowerCase()===name.toLowerCase());
  const mark=el('small',{textContent:has()?'Ditambah':'Tambah'});
  return el('li',{},el('button',{type:'button',onclick:async()=>{
    if(has()||mark.textContent==='...')return;mark.textContent='...';
    try{const l=await readLogo(await getBlob());const at=db.tiles.findIndex(t=>!t.icon);db.tiles.splice(at<0?db.tiles.length:at,0,{id:uid(),name:name.slice(0,40),...l,...src});mark.textContent='Ditambah';save(name+' ditambah')}
    catch(e){mark.textContent='Tambah';$('aMsg').textContent='Logo tidak dapat dibaca. Cuba lagi, atau buat petak sendiri.'}
  }},img,el('span',{textContent:name}),mark));
}
function showInstalled(){
  const q=$('aFind').value.trim().toLowerCase();
  $('aOut').replaceChildren(...installed.filter(a=>a.name.toLowerCase().includes(q)).map(a=>{
    const img=el('img',{className:'logo',alt:''});img.dataset.pkg=a.pkg;seen?seen.observe(img):img.src=native.icon(a.pkg);
    return rowFor(a.name,img,async()=>toBlob(native.icon(a.pkg)),{pkg:a.pkg});
  }));
}
function toBlob(u){const [h,b]=u.split(','),s=atob(b),a=new Uint8Array(s.length);for(let i=0;i<s.length;i++)a[i]=s.charCodeAt(i);return new Blob([a],{type:h.slice(5,h.indexOf(';'))})}
/* Nama di App Store selalunya "Nama: slogan". */
const shortName=s=>s.split(/\s*(?:[:|–—]|\s-\s)\s*/)[0].trim()||s;
async function searchStore(word){
  const q=word||$('aFind').value.trim(),me=++seq;
  if(q.length<2){$('aOut').replaceChildren();return}
  $('aMsg').textContent='Mencari...';
  try{
    const r=await fetch('https://itunes.apple.com/search?'+new URLSearchParams({term:q,country:'my',entity:'software',limit:12}));
    const j=await r.json();if(me!==seq)return;
    const list=j.results.filter(a=>/^https:\/\/[\w.-]+\.mzstatic\.com\//.test(a.artworkUrl100||''));
    $('aMsg').textContent=list.length?'Tekan app untuk tambah.':'App tidak dijumpai. Semak ejaan, atau buat petak sendiri.';
    $('aOut').replaceChildren(...list.map(a=>rowFor(shortName(a.trackName),el('img',{className:'logo',alt:'',src:a.artworkUrl100}),async()=>(await fetch(a.artworkUrl100,{cache:'reload'})).blob(),fromStore(a))));
  }catch(e){if(me===seq)$('aMsg').textContent='Carian tidak dapat dibuat. Semak internet, atau buat petak sendiri.'}
}
const find=()=>{const u=linkIn($('aFind').value.trim());if(u)addByLink(u);else if(!native)searchStore();else if(installed){$('aMsg').textContent='App dalam telefon ini.';showInstalled()}};
$('aFind').oninput=()=>{seq++;clearTimeout(wait);wait=setTimeout(find,native?0:400)};
$('fApp').onsubmit=e=>{e.preventDefault();clearTimeout(wait);find()};
$('aOwn').onclick=()=>{const v=$('aFind').value.trim(),n=linkIn(v)?'':v;$('dApp').close();openTile(null,n)};

/* Link app. App Store dibaca terus dari Apple. Google Play dan laman lain melalui Microlink,
   kerana laman itu tidak membenarkan browser membacanya terus. */
const linkIn=s=>{const m=s.match(/https?:\/\/\S+/i)||(/^(?:play\.google|apps\.apple|www\.)\S+\.\S+/i.test(s)?['https://'+s]:null);
  if(!m)return null;try{return new URL(m[0].replace(/[)\].,]+$/,''))}catch(e){return null}};
const playId=u=>/(^|\.)play\.google\.com$/.test(u.hostname)?u.searchParams.get('id')||'':'';
const tidy=s=>shortName((s||'').replace(/\s*[-–|]\s*(apps on google play|aplikasi di google play|google play|app store)\s*$/i,'').trim());
const getBlob=async u=>{const r=await fetch(u,{cache:'reload'});const b=await r.blob();if(!r.ok||!b.type.startsWith('image/'))throw Error('gambar');return b};
/* Nama yang boleh dicari jika logo tidak dapat diambil dari link. */
function guessFrom(u){
  const skip=/^(com|my|org|net|io|co|gov|edu|app|apps|android|mobile|www|play|editor|client|prod|release|id|sg)$/;
  const parts=(playId(u)||u.hostname).toLowerCase().split(/[._]/);
  return parts.filter(w=>!skip.test(w)).slice(0,2).join(' ')||parts.join(' ');
}
async function fromLink(u){
  const apple=/(^|\.)(apps|itunes)\.apple\.com$/.test(u.hostname)&&u.pathname.match(/id(\d+)/);
  if(apple){
    const land=(u.pathname.match(/^\/([a-z]{2})\//)||[])[1]||'my';
    const j=await(await fetch(`https://itunes.apple.com/lookup?id=${apple[1]}&country=${land}`)).json(),a=j.results&&j.results[0];
    if(!a||!a.artworkUrl100)throw Error('tiada');
    return {name:shortName(a.trackName),blob:await getBlob(a.artworkUrl100),src:fromStore(a)};
  }
  const api='https://api.microlink.io/?'+new URLSearchParams({url:u.href});
  const j=await(await fetch(api)).json(),d=j.data;
  if(j.status!=='success'||!d)throw Error('tiada');
  // Di Google Play, "logo" ialah logo Google Play sendiri; ikon app ada dalam "image".
  const play=!!playId(u),field=!play&&d.logo?'logo':'image',src=d[field]&&d[field].url;
  const name=play?tidy(d.title):tidy(d.publisher||d.title);
  if(!src||!/^https:/.test(src))throw Object.assign(Error('tiada'),{guess:name});
  try{return {name,blob:await getBlob(src)}}
  catch(e){
    try{return {name,blob:await getBlob(api+'&embed='+field+'.url')}}
    catch(x){throw Object.assign(Error('gambar'),{guess:name})}
  }
}
function fromPhone(u){const a=(installed||[]).find(a=>a.pkg===playId(u));return a?{name:a.name,blob:toBlob(native.icon(a.pkg)),src:{pkg:a.pkg}}:null}
const ONLY_WEB='App dari link ini tiada dalam telefon. Tampal link ini di web, kerana app keyboard tiada internet.';
async function addByLink(u){
  const me=++seq,say=t=>$('aMsg').textContent=t;$('aOut').replaceChildren();
  if(native){const a=fromPhone(u);if(!a)return say(ONLY_WEB);say('Tekan app untuk tambah.');return showLinked(a)}
  say('Mengambil logo dari link...');
  try{const a=await fromLink(u);if(me!==seq)return;say('Tekan app untuk tambah.');showLinked(a)}
  catch(e){if(me!==seq)return;await searchStore(e.guess||guessFrom(u));
    if($('aOut').children.length)say('Logo tidak dapat diambil dari link itu. Ini app yang serupa di App Store.');
    else say('Logo tidak dapat diambil dari link itu. Simpan gambar logo, kemudian tekan Buat petak sendiri.')}
}
async function showLinked(a){
  const l=await readLogo(a.blob);$('aOut').replaceChildren(rowFor(a.name||'App',el('img',{className:'logo',alt:'',src:l.icon}),async()=>a.blob,a.src));
}

/* Ubah petak */
let tile=null,icon='',src={},autoColor='';
function showTile(){$('tShow').replaceChildren(logoOf({icon,name:$('tName').value}),el('span',{textContent:$('tName').value||'Nama'}));paint($('tShow'),$('tColor').value)}
function openTile(t,name=''){
  tile=t;icon=t?t.icon:'';src=t?origin(t):{};autoColor='';$('tTile').textContent=t?'Ubah petak':'Petak baharu';
  $('tName').value=t?t.name:name;$('tColor').value=t?t.color:PLAIN[db.tiles.length%4];$('tLogo').value='';$('tLink').value='';$('tMsg').textContent='Warna petak ikut warna logo.';$('tMore').hidden=!t;showTile();$('dTile').showModal();
}
$('tName').oninput=$('tColor').oninput=showTile;
$('tLogo').onchange=async e=>{const f=e.target.files[0];if(!f)return;
  try{const l=await readLogo(f);icon=l.icon;src={lock:true};autoColor=$('tColor').value=l.color;showTile()}catch(x){toast('Gambar ini tidak dapat dibaca. Guna PNG atau JPG.')}};
$('tGet').onclick=async()=>{
  const u=linkIn($('tLink').value.trim()),say=t=>$('tMsg').textContent=t,mine=tile;
  if(!u)return say('Tampal link penuh, bermula dengan https://');
  $('tGet').disabled=true;say('Mengambil logo dari link...');
  try{
    if(native&&!installed)installed=JSON.parse(native.apps());
    const a=native?fromPhone(u):await fromLink(u);
    if(!a)say(ONLY_WEB);
    else{const l=await readLogo(a.blob);if(tile===mine&&$('dTile').open){icon=l.icon;src=a.src||{lock:true};autoColor=$('tColor').value=l.color;if(!$('tName').value.trim())$('tName').value=(a.name||'').slice(0,40);showTile();say('Logo dan warna diambil. Tekan Simpan petak.')}}
  }catch(e){say('Logo tidak dapat diambil dari link itu. Cuba cari nama app di Tambah app, atau pilih gambar logo di bawah.')}
  $('tGet').disabled=false};
$('tLink').onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();$('tGet').click()}};
$('fTile').onsubmit=e=>{e.preventDefault();const name=$('tName').value.trim();if(!name)return $('tName').focus();
  const v={name,icon,color:$('tColor').value};
  if(v.color!==(autoColor||(tile&&tile.color)))src.own=true;else if(autoColor)delete src.own;
  if(tile)for(const k of ['store','art','pkg','own','lock'])delete tile[k];
  Object.assign(v,src);tile?Object.assign(tile,v):db.tiles.push({id:uid(),...v});$('dTile').close();save('Petak disimpan')};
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
  if(!native)return;const s=native.status();$('setup').hidden=s===2;if(s===1)$('globe').open=true;
  $('setupText').textContent=s?'Keyboard sudah dihidupkan. Kekal guna Gboard dan tekan glob bila nak balas komen, atau buka Balas Komen sekarang.':'Hidupkan Balas Komen dalam senarai keyboard telefon, kemudian kembali ke sini.';
  $('setupBtn').textContent=s?'Buka Balas Komen':'Buka tetapan keyboard';
  $('setupBtn').onclick=()=>s?native.pickKeyboard():native.enableKeyboard();
};
route();
if(native){$('send').hidden=true;$('bYt').hidden=true;refreshStatus()}
else if(isAndroid){let first=true;try{first=localStorage.getItem('balas-komen-app')!=='1.6'}catch(e){}
  if(first)$('install').hidden=false;
  document.querySelector('#install a').addEventListener('click',()=>{try{localStorage.setItem('balas-komen-app','1.6')}catch(e){}})}

/* Masukkan app dari channel sekali sahaja. Petak yang sudah ada tidak digandakan. */
async function addChannel(){
  const FLAG='balas-komen-channel',list=window.CHANNEL||[];
  try{if(native||!list.length||localStorage.getItem(FLAG))return}catch(e){return}
  try{
    const ids=list.map(c=>c.store).filter(Boolean).join(',');
    const j=await(await fetch('https://itunes.apple.com/lookup?country=my&id='+ids)).json();
    const by=new Map(j.results.map(r=>[r.trackId,r])),got=new Map();
    if(!by.size)return;
    toast('Memasukkan app dari channel anda...');
    await Promise.all(list.map(async c=>{const r=by.get(c.store);if(r)try{got.set(c,await readLogo(await getBlob(r.artworkUrl100)))}catch(e){}}));
    const before=JSON.stringify(db),fresh=[],replies=[];
    for(const c of list){
      const names=[c.name,by.has(c.store)?shortName(by.get(c.store).trackName):c.name].map(same);
      let t=db.tiles.find(t=>names.includes(same(t.name)));
      if(!t){t={id:uid(),name:c.name,icon:'',color:c.color||PLAIN[0],...got.get(c),...(got.has(c)?fromStore(by.get(c.store)):{})};fresh.push(t)}
      for(const [what,id] of c.v)replies.push({id:uid(),tile:t.id,text:`Cara ${what} ada dalam video ni ya: https://youtu.be/${id}`});
    }
    const at=db.tiles.findIndex(t=>!t.icon);
    db.tiles.splice(at<0?db.tiles.length:at,0,...fresh);db.replies.push(...replies);
    try{localStorage.setItem(FLAG,'1')}catch(e){}
    save(`${fresh.length} petak dari channel anda dimasukkan`,before);
  }catch(e){}
}
/* Kemas kini logo di web: sekali setiap 12 jam, bandingkan dengan App Store. */
const CHECK='balas-komen-logo';
async function updateLogos(){
  if(native)return;
  try{if(Date.now()-(+localStorage.getItem(CHECK)||0)<12*36e5)return}catch(e){return}
  const look=async(path,q)=>(await(await fetch(`https://itunes.apple.com/${path}?`+new URLSearchParams({country:'my',...q}))).json()).results;
  try{
    // Petak lama belum tahu nombor appnya. Rekod logo semasa tanpa menukarnya.
    let linked=0;
    for(const t of db.tiles.filter(t=>t.icon&&!t.store&&!t.pkg&&!t.lock)){
      const known=(window.CHANNEL||[]).find(c=>c.store&&same(c.name)===same(t.name));
      if(known){t.store=known.store;linked++;continue}
      if(linked>40)break;
      const hit=(await look('search',{term:t.name,entity:'software',limit:5})).find(a=>same(shortName(a.trackName))===same(t.name));
      if(hit){t.store=hit.trackId;linked++}
    }
    const mine=db.tiles.filter(t=>t.store&&!t.lock);
    const by=new Map(mine.length?(await look('lookup',{id:[...new Set(mine.map(t=>t.store))].join(',')})).map(a=>[a.trackId,a]):[]);
    if(mine.length&&!by.size)return;
    const changed=[];
    await Promise.all(mine.map(async t=>{
      const a=by.get(t.store);if(!a||!a.artworkUrl100)return;
      const art=artOf(a.artworkUrl100);
      if(!t.art){t.art=art;linked++;return}
      if(t.art===art)return;
      try{const l=await readLogo(await getBlob(a.artworkUrl100));changed.push({id:t.id,art,...l})}catch(e){}
    }));
    // db mungkin diubah semasa logo dimuat turun, jadi cari semula setiap petak.
    const names=[];
    for(const c of changed){const t=db.tiles.find(t=>t.id===c.id);if(!t||t.lock)continue;t.icon=c.icon;t.art=c.art;if(!t.own)t.color=c.color;names.push(t.name)}
    try{localStorage.setItem(CHECK,Date.now())}catch(e){}
    if(names.length)save(`Logo ${names.length>2?names.length+' app':names.join(' dan ')} dikemas kini. Tekan Hantar ke keyboard.`);
    else if(linked)try{localStorage.setItem(KEY,JSON.stringify(db))}catch(e){}
  }catch(e){}
}
/* Dalam app: padankan petak dengan app yang dipasang, kemudian guna logo dari telefon. */
async function updateFromPhone(){
  let dirty=false;
  try{
    const wait=db.tiles.filter(t=>!t.pkg&&!t.lock&&t.icon);
    if(wait.length){
      const apps=new Map(JSON.parse(native.apps()).map(a=>[same(a.name),a.pkg]));
      for(const t of wait){const p=apps.get(same(t.name));if(p){t.pkg=p;dirty=true}}
    }
    for(const t of [...db.tiles]){
      if(!t.pkg||t.lock)continue;
      const u=native.icon(t.pkg);if(!u)continue;
      const l=await readLogo(toBlob(u));
      if(l.icon!==t.icon){t.icon=l.icon;if(!t.own)t.color=l.color;dirty=true}
    }
  }catch(e){}
  if(dirty){native.save(JSON.stringify(db));if(!document.querySelector('dialog[open]'))draw()}
}
if(native)setTimeout(updateFromPhone,700);
else{addChannel().then(updateLogos);document.addEventListener('visibilitychange',()=>{if(!document.hidden)updateLogos()})}

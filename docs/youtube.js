// Baca komen awam YouTube dan kumpulkan komen yang serupa. Semua dikira dalam browser.
const YT = (() => {
  const API = 'https://www.googleapis.com/youtube/v3/';
  const SHORT = {mcm:'macam',cm:'macam',cam:'macam',camne:'macam mana',camna:'macam mana',cmne:'macam mana',cmna:'macam mana',mcmne:'macam mana',mcmna:'macam mana',macamana:'macam mana',cane:'macam mana',camana:'macam mana',mane:'mana',how:'macam mana',nk:'nak',x:'tak',xde:'takde',xda:'takde',tkde:'takde',xleh:'tak boleh',xbole:'tak boleh',xboleh:'tak boleh',xdpt:'tak dapat',xdapat:'tak dapat',tk:'tak',tidak:'tak',blh:'boleh',bole:'boleh',leh:'boleh',dpt:'dapat',utk:'untuk',brp:'berapa',brape:'berapa',bape:'berapa',bpe:'berapa',ape:'apa',pe:'apa',bile:'bila',guna:'guna',gune:'guna',pakai:'guna',pki:'guna',tq:'terima kasih',thanks:'terima kasih',thank:'terima kasih',thankyou:'terima kasih',tqvm:'terima kasih',trima:'terima',ksh:'kasih',aplikasi:'app',apps:'app',apk:'app',pautan:'link',linknya:'link',vid:'video',vdeo:'video',hp:'telefon',phone:'telefon',fon:'telefon',henfon:'telefon',handphone:'telefon',lptop:'laptop',pc:'laptop',komputer:'laptop',duit:'duit',wang:'duit',bg:'bagi',bgi:'bagi',kasi:'bagi',jd:'jadi',buat:'buat',bt:'buat',wat:'buat',tutor:'tutorial',tuto:'tutorial',free:'percuma'};
  const STOP = new Set('yang dan di ke dari dekat kat pada ini itu ni tu saya sy aku i me my you u awak kau bang abang bro sis kak akak tuan puan cikgu min admin la lah je jer ja ye ya eh kan pun dah sudah lagi ada nak untuk dengan dgn nya sangat sgt the a an is are to of in on for it this that and do does can so tapi tp kalau klu kalo jika sebab sbb akan juga jgk dalam dlm atas video assalamualaikum salam hai hi hello tolong please pls boleh ke lepas dia kita kami orang org bila tengok tgk nah ok okay satu'.split(' '));
  const QUESTION = /\?|\b(macam mana|berapa|kenapa|apa|mana|bila|siapa)\b|\b(ke|tak|x)$/;

  const spell = s => s.toLowerCase().normalize('NFKD').replace(/[\u0300-\u036f]/g,'')
    .replace(/https?:\S+|@[\w.\-]+|\d+:\d+/g,' ').replace(/[^a-z0-9?\s]/g,' ').replace(/([a-z])\1{2,}/g,'$1')
    .replace(/[a-z0-9]+/g,w=>Object.hasOwn(SHORT,w)?SHORT[w]:w).replace(/\s+/g,' ').trim();
  const words = s => [...new Set(spell(s).replace(/macam mana/g,'macammana').replace(/terima kasih/g,'terimakasih').replace(/\?/g,' ').split(' ')
    .map(w=>w.length>5?w.replace(/(nya|lah)$/,''):w).filter(w=>w.length>1&&!STOP.has(w)))];

  /** comments: [{text, author, ...}] -> kumpulan disusun ikut bilangan orang berbeza. */
  function group(comments) {
    const docs = comments.map(c=>({c,w:words(c.text)})).filter(d=>d.w.length);
    const df = new Map();
    docs.forEach(d=>d.w.forEach(w=>df.set(w,(df.get(w)||0)+1)));
    // Kata soal kurang penting daripada topiknya.
    const weight = w => (w==='macammana'||w==='apa'||w==='mana'||w==='berapa'||w==='tak'?.55:1)*(1+.25*Math.log(docs.length/df.get(w)));
    docs.forEach(d=>{const n=Math.hypot(...d.w.map(weight));d.v=new Map(d.w.map(w=>[w,weight(w)/n]))});
    const sim=(v,g)=>{let s=0;v.forEach((x,w)=>s+=x*(g.sum.get(w)||0));return s/g.len};
    const add=(g,d)=>{g.items.push(d);d.v.forEach((x,w)=>g.sum.set(w,(g.sum.get(w)||0)+x));g.len=Math.hypot(...g.sum.values())};
    let groups=[];
    const order=[...docs].sort((a,b)=>a.w.length-b.w.length);
    for(let round=0;round<3;round++){
      const seeds=groups;
      groups=seeds.map(g=>({items:[],sum:new Map(),len:1,seed:g}));
      for(const d of order){
        let best=null,top=.5;
        for(const g of groups){const s=sim(d.v,g.seed||g);if(s>top){top=s;best=g}}
        if(!best){best={items:[],sum:new Map(),len:1};groups.push(best)}
        add(best,d);
      }
      groups=groups.filter(g=>g.items.length);groups.forEach(g=>delete g.seed);
    }
    return groups.map(g=>{
      const items=g.items.sort((a,b)=>sim(b.v,g)-sim(a.v,g)).map(d=>d.c);
      return {items,people:new Set(items.map(c=>c.author)).size,question:items.filter(c=>QUESTION.test(spell(c.text))).length*2>=items.length};
    }).filter(g=>g.people>1).sort((a,b)=>b.people-a.people);
  }

  function target(s) {
    s=s.trim();
    let m=s.match(/(?:youtu\.be\/|[?&]v=|\/shorts\/|\/live\/)([\w-]{11})/);if(m)return {video:m[1]};
    m=s.match(/(?:^|\/channel\/)(UC[\w-]{22})/);if(m)return {channel:m[1]};
    m=s.match(/@([^\/?\s]+)/);if(m)return {handle:'@'+decodeURIComponent(m[1])};
    return /^[^\/\s]+$/.test(s)?{handle:'@'+s}:null;
  }

  const WHY={
    commentsDisabled:'Komen ditutup untuk video ini.',videoNotFound:'Video tidak dijumpai. Semak link.',channelNotFound:'Channel tidak dijumpai. Semak nama channel.',
    quotaExceeded:'Had percuma hari ini sudah habis. Cuba lagi esok.',rateLimitExceeded:'Terlalu banyak permintaan. Tunggu seminit dan cuba lagi.',
    API_KEY_INVALID:'API key tidak sah. Salin semula dari Google Cloud.',badRequest:'API key atau link tidak sah. Semak kedua-duanya.',
    SERVICE_DISABLED:'YouTube Data API v3 belum dihidupkan. Tekan Enable di Google Cloud, tunggu beberapa minit, kemudian cuba lagi.',
    API_KEY_HTTP_REFERRER_BLOCKED:'API key ini tidak membenarkan laman ini. Semak bahagian Websites pada key itu.',
    API_KEY_SERVICE_BLOCKED:'API key ini tidak dibenarkan untuk YouTube Data API v3. Semak API restrictions.'};
  async function call(path,params,key) {
    let r,j;
    try{r=await fetch(API+path+'?'+new URLSearchParams({...params,key}));j=await r.json()}
    catch(e){throw Error('Tidak dapat hubungi YouTube. Semak internet dan cuba lagi.')}
    if(r.ok)return j;
    const e=j.error||{},codes=[...(e.details||[]).map(d=>d.reason),...(e.errors||[]).map(x=>x.reason)];
    throw Error(WHY[codes.find(c=>WHY[c])]||'YouTube menolak permintaan: '+(e.message||r.status));
  }

  async function read(input,key,pages,progress) {
    const t=target(input);if(!t)throw Error('Masukkan nama channel seperti @nama, atau link video.');
    let own=t.channel;const where={};
    if(t.video)where.videoId=t.video;
    else{
      if(t.handle){const j=await call('channels',{part:'id',forHandle:t.handle},key);own=j.items&&j.items[0]&&j.items[0].id;if(!own)throw Error(WHY.channelNotFound)}
      where.allThreadsRelatedToChannelId=own;
    }
    const out=[];let token='';
    for(let p=0;p<pages;p++){
      const j=await call('commentThreads',{part:'snippet',maxResults:100,order:'time',textFormat:'plainText',...where,...(token&&{pageToken:token})},key);
      for(const i of j.items||[]){
        const s=i.snippet.topLevelComment.snippet,author=(s.authorChannelId||{}).value||s.authorDisplayName;
        if(author===(own||i.snippet.channelId))continue;
        out.push({id:i.snippet.topLevelComment.id,text:s.textDisplay,author,video:i.snippet.videoId});
      }
      progress(out.length);token=j.nextPageToken;if(!token)break;
    }
    return out;
  }
  return {group,read,target,words};
})();

const B="https://waimzel-rooms.waimzelgame.workers.dev", W="wss://waimzel-rooms.waimzelgame.workers.dev";
const res=[]; const ok=(n,c)=>res.push((c?"PASS ":"FAIL ")+n);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
function conn(code){return new Promise((res,rej)=>{const ws=new WebSocket(W+"/stage/"+code);ws.q=[];ws.n=0;ws.onmessage=e=>ws.q.push(e.data);ws.onopen=()=>res(ws);ws.onerror=rej;ws.snd=l=>ws.send((++ws.n)+"|"+l);ws.closed=false;ws.onclose=e=>{ws.closed=e.reason||"closed"}})}
const take=async(ws,pre)=>{for(let i=0;i<40;i++){const k=ws.q.findIndex(x=>x.startsWith(pre));if(k>=0)return ws.q.splice(k,1)[0];await sleep(100)}return null};
let r=await fetch(B+"/stage/create",{method:"POST"}); const j=await r.json(); ok("create stage",r.ok&&j.code.length===8);
const ps=[]; for(let i=0;i<10;i++){const w=await conn(j.code); w.snd("H|join|P"+i+"|boy_a|"+(5+i)); ps.push(w);}
const oks=await Promise.all(ps.map(w=>take(w,"OK|"))); ok("10 players get seats 0..9",oks.every(x=>x)&&new Set(oks.map(x=>x.split("|")[1])).size===10);
const e=await conn(j.code); e.snd("H|join|Late|boy_a|5"); await sleep(1500); ok("11th refused",e.closed!==false);
ok("p0 sees 9 joins",(await take(ps[0],"9|J|P9|boy_a|14"))!==null);
ok("p9 gets roster of earlier players",(await take(ps[9],"0|J|P0|boy_a|5"))!==null);
ps[3].snd("P|120|340|1|7"); ok("presence reaches others stamped",(await take(ps[7],"3|P|120|340|1|7"))!==null);
ok("presence not echoed to sender",(await sleep(300),!ps[3].q.some(x=>x.startsWith("3|P"))));
ps[2].snd("F|QUJDRA=="); ok("voice reaches others",(await take(ps[5],"2|F|QUJDRA=="))!==null);
ps[1].snd("E|4"); ok("dance id reaches others",(await take(ps[0],"1|E|4"))!==null);
ps[4].snd("X|hack"); await sleep(1200); ok("unknown kind closes socket",ps[4].closed!==false);
ok("others told seat 4 left",(await take(ps[0],"4|Z"))!==null);
ps[6].snd("C|hi|there;x"); ok("chat cleaned",(await take(ps[0],"6|C|hithere"))!==null);
// rate: 100 msgs quickly
const f=ps[8]; for(let i=0;i<100;i++) f.snd("P|1|1|0|0"); await sleep(1500); ok("flood closed",f.closed!==false);
// matchmaking
const m1=await (await fetch(B+"/stage/match?level=5",{method:"POST"})).json(); ok("match creates room "+m1.created,m1.created&&m1.code.length===8);
const a=await conn(m1.code); a.snd("H|join|A|boy_a|5"); await take(a,"OK|"); await sleep(800);
const m2=await (await fetch(B+"/stage/match?level=7",{method:"POST"})).json(); ok("similar level placed in same room",m2.code===m1.code&&!m2.created);
const m3=await (await fetch(B+"/stage/match?level=40",{method:"POST"})).json(); ok("far level gets different room",m3.code!==m1.code&&m3.created);
const fx=await (await fetch(B+"/stage/create?max=3",{method:"POST"})).json(); ok("fixed room reports max 3",fx.max===3);
const fs=[]; for(let i=0;i<3;i++){const w=await conn(fx.code); w.snd("H|join|F"+i+"|boy_a|5"); fs.push(w); await take(w,"OK|");}
const f4=await conn(fx.code); f4.snd("H|join|Over|boy_a|5"); await sleep(1500); ok("4th player refused in a room fixed at 3",f4.closed!==false);
fs[1].close(); await sleep(500); const f5=await conn(fx.code); f5.snd("H|join|Back|boy_a|5"); ok("a freed seat can be taken, still never above 3",(await take(f5,"OK|"))!==null);
const op=await (await fetch(B+"/stage/create",{method:"POST"})).json(); ok("open room reports max 10",op.max===10);
console.log(res.join("\n")); process.exit(0);

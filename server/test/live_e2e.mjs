const B="https://waimzel-rooms.waimzelgame.workers.dev", W="wss://waimzel-rooms.waimzelgame.workers.dev";
const res=[]; const ok=(n,c)=>{res.push((c?"PASS ":"FAIL ")+n)};
const t0=Date.now();
const r=await fetch(B+"/create",{method:"POST"}); const j=await r.json(); ok("create room "+r.status+" code len "+j.code.length, r.ok&&j.code.length===8);
function conn(code){return new Promise((res,rej)=>{const ws=new WebSocket(W+"/ws/"+code);ws.q=[];ws.n=0;ws.onmessage=e=>ws.q.push(e.data);ws.onopen=()=>res(ws);ws.onerror=rej;ws.snd=l=>ws.send((++ws.n)+"|"+l);ws.closed=false;ws.onclose=e=>{ws.closed=e.reason||"closed"}})}
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const take=async(ws,pre)=>{for(let i=0;i<40;i++){const k=ws.q.findIndex(x=>x.startsWith(pre));if(k>=0)return ws.q.splice(k,1)[0];await sleep(100)}return null};
const host=await conn(j.code); host.snd("H|host|"+j.hostKey); ok("host hello", (await take(host,"OK|0"))!==null);
const g=await conn(j.code); g.snd("H|guest|Tester"); const gok=await take(g,"OK|1|"); ok("guest joins seat 1",gok!==null); const tok=gok&&gok.split("|")[2];
ok("host sees guest join",(await take(host,"1|J|Tester"))!==null);
g.snd("A|move 3"); ok("guest action reaches host with seat stamp",(await take(host,"1|A|move 3"))!==null);
g.snd("C|hello"); ok("guest chat reaches host",(await take(host,"1|C|hello"))!==null);
host.snd("@all|G|ink|7"); ok("host broadcast reaches guest",(await take(g,"G|ink|7"))!==null);
host.snd("@1|B|0|x"); ok("host targeted action reaches guest",(await take(g,"B|0|x"))!==null);
g.snd("R|1"); ok("guest ready line reaches host",(await take(host,"1|R|1"))!==null);
host.snd("@all|Y|10"); ok("host ready broadcast",(await take(g,"Y|10"))!==null);
host.snd("@all|N|5,3"); ok("host levels broadcast",(await take(g,"N|5,3"))!==null);
g.snd("E|2"); ok("guest dance line reaches host",(await take(host,"1|E|2"))!==null);
const g2=await conn(j.code); g2.snd("H|guest|Two"); ok("second guest seat 2",(await take(g2,"OK|2|"))!==null);
g.close(); ok("host told guest left",(await take(host,"1|Z"))!==null);
const g3=await conn(j.code); g3.snd("H|rejoin|1|"+tok); ok("guest rejoin with token",(await take(g3,"OK|1"))!==null);
const bad=await conn(j.code); bad.snd("H|rejoin|1|deadbeef"); await sleep(1500); ok("bad token denied", bad.closed!==false);
const bk=await conn(j.code); bk.snd("H|host|wrong"); await sleep(1500); ok("wrong host key denied", bk.closed!==false);
const un=await new Promise(r=>{const w=new WebSocket(W+"/ws/ZZZZZZZZ");w.onopen=()=>r("open");w.onerror=()=>r("error");w.onclose=()=>r("closed")});ok("unknown room not accepted ("+un+")", un!=="open");
const lat=[];for(let i=0;i<5;i++){const s=Date.now();g3.snd("A|p"+i);await take(host,"1|A|p"+i);lat.push(Date.now()-s)}
console.log(res.join("\n")); console.log("relay latency ms (client->DO->host, from this server):",lat.join(","));
console.log("total ms",Date.now()-t0);
for(const w of [host,g2,g3,bad,bk]) try{w.close()}catch(e){}
process.exit(0);

'use strict';
// A shape is a small bitmap. Rotated variants are separate pieces.
const Game = (() => {
  const N=8;
  const forms=['1','11','111','1111','11111','11/11','111/111','111/111/111',
    '10/11','10/10/11','11/10/10','100/100/111','111/010','011/110','110/011'];
  const shapes=[];
  for(const form of forms){
    const seen=new Set();
    let m=form.split('/');
    for(let i=0;i<4;i++){
      const key=m.join('/');
      if(seen.has(key)) break;
      seen.add(key);
      const points=[];
      m.forEach((row,y)=>[...row].forEach((c,x)=>{if(c==='1') points.push([x,y])}));
      shapes.push({key,points,w:m[0].length,h:m.length});
      m=Array.from(m[0],(_,x)=>m.map(r=>r[x]).reverse().join(''));
    }
  }
  const piece=(key,color)=>({...shapes.find(s=>s.key===key),color});
  const pick=a=>a[Math.floor(Math.random()*a.length)];
  const lines=Array.from({length:16},(_,i)=>Array.from({length:N},(_,j)=>i<N?i*N+j:j*N+i-N));
  const fits=(b,p,x,y)=>x>=0&&y>=0&&x+p.w<=N&&y+p.h<=N&&p.points.every(([a,d])=>!b[(y+d)*N+x+a]);
  function spot(b,p){
    for(let y=0;y<=N-p.h;y++) for(let x=0;x<=N-p.w;x++) if(fits(b,p,x,y)) return {x,y};
    return null;
  }
  function preview(b,p,x,y){
    if(!fits(b,p,x,y))return null;
    const board=b.slice(), added=p.points.map(([a,d])=>(y+d)*N+x+a);
    added.forEach(i=>board[i]=p.color);
    const full=lines.filter(line=>line.every(i=>board[i]));
    const cleared=[...new Set(full.flat())];
    cleared.forEach(i=>board[i]=0);
    return {board,added,cleared,count:full.length};
  }
  function deal(b,powers=[],hazards=0){
    let pool=shapes.filter(p=>spot(b,p));
    if(hazards&16){
      const big=pool.filter(p=>p.points.length>=4);
      if(big.length)pool=big;
    }
    const colors=[1,2,3,4,5,6];
    const hand=[];
    for(let i=0;i<3;i++){
      let p=pick(pool);
      if(i && hand.some(v=>v.key===p.key)) p=pick(pool);
      hand.push({...p,color:colors.splice(Math.floor(Math.random()*colors.length),1)[0]});
    }
    if(powers.includes(3))hand[0]=piece("1",hand[0].color);
    if(hazards&2)hand[2]=null;
    return hand;
  }
  function start(empty=false,mode=0){
    const board=(empty?'0'.repeat(64):[
      '00000000','02200011','02200010','00000000',
      '33000444','30000040','30055002','00550022'
    ].join('')).split('').map(Number);
    return {board,mode,score:0,stage:0,turns:mode===1?30:0,progress:0,actual:0,powers:[],
      offers:mode===2?offers([]):[],route:mode===2?Math.floor(Math.random()*4):0,spent:0,flashes:0,shield:0,charge:0,rescues:0,bonus:false,legacy:false,rerolled:false,peak:0,combo:0,moves:0,lines:0,empty,hand:empty?deal(board):
      [piece('10/10/11',1),piece('111',3),piece('111/010',5)]};
  }
  // Conditions are saved with the route. Two boss rewards are picked before sectors 4 and 7.
  const goals=[2,3,5,7,9,12,15,19,26], limits=[12,14,17,16,16,17,17,18,19];
  const rank=(s,id)=>s.powers.filter(v=>v===id).length;
  const goal=s=>s.legacy?s.stage+2:goals[s.stage];
  const limit=s=>limits[s.stage]+2*rank(s,2);
  const links=[[5,4],[3,5],[3,6],[6,2],[1,2],[1,4]];
  const active=(s,id)=>links[id].every(v=>rank(s,v)>0);
  function conditions(s){
    if(s.legacy||s.mode!==2||!s.stage)return 0;
    if(s.stage===8)return s.progress>=13&&!s.offers.length?7:24;
    const pool=[1,4,16,2],a=pool[(s.route+s.stage)%4],b=pool[(s.route+s.stage+1)%4];
    if(s.stage===2||s.stage===5)return 8|a;
    return s.stage<5?a:a|b;
  }
  function offers(powers,previous=[]){
    const pool=[1,2,3,4,5,6].filter(n=>powers.filter(id=>id===n).length<3);
    const choices=[];
    // Keep at least one route to stacking open when possible.
    const known=pool.filter(x=>powers.includes(x));
    if(known.length)choices.push(known.splice(Math.floor(Math.random()*known.length),1)[0]);
    for(const id of choices)pool.splice(pool.indexOf(id),1);
    while(pool.length&&choices.length<3){
      const fresh=pool.filter(x=>!previous.includes(x));
      const id=pick(fresh.length?fresh:pool);
      choices.push(id);pool.splice(pool.indexOf(id),1);
    }
    return choices.sort();
  }
  const canRoll=s=>s.offers.length>0&&!s.rerolled&&[1,2,3,4,5,6].some(id=>!s.offers.includes(id)&&rank(s,id)<3);
  function reroll(s){
    if(!canRoll(s))return s;
    return {...s,rerolled:true,offers:offers(s.powers,s.offers)};
  }
  function choose(s,id){
    if(!s.offers.includes(id))return s;
    const powers=[...s.powers,id];
    if(s.bonus)return {...s,powers,offers:offers(powers),bonus:false};
    const rot=Math.floor(Math.random()*4);
    let board=start().board;
    for(let n=0;n<rot;n++)board=board.map((_,i)=>board[8*(7-i%8)+(i>>3)]);
    for(let n=0;n<Math.min(10,2*s.stage);n++){
      const i=Math.floor(Math.random()*64);
      if(!board[i]){
        board[i]=1+Math.floor(Math.random()*6);
        if(lines.some(l=>l.every(v=>board[v])))board[i]=0;
      }
    }
    const next={...s,board,powers,offers:[],combo:0,progress:0,actual:0,rescues:0,spent:0,
      charge:0,flashes:0,legacy:false};
    next.turns=limit(next);
    next.shield=conditions(next)&8?2:0;
    next.hand=deal(board,powers,conditions(next));
    if(!s.stage)next.hand[1]=piece(rot%2?'1/1/1':'111',next.hand[1].color);
    return next;
  }
  const stuck=s=>!s.hand.some(p=>p&&spot(s.board,p));
  const won=s=>s.mode===2&&!s.offers.length&&s.stage===(s.legacy?4:8)&&s.progress>=goal(s);
  const over=s=>!s.offers.length&&(won(s)||(s.mode!==0&&!s.turns)||stuck(s));
  function debris(s,r){
    // Avoid landing on the cells that are still animating or completing a line.
    const start=Math.floor(Math.random()*64);
    for(let n=0;n<64;n++){
      const i=(start+n)%64;
      if(s.board[i]||r.cleared.includes(i))continue;
      s.board[i]=7;
      if(lines.some(l=>l.every(v=>s.board[v])))s.board[i]=0;
      else {r.stone=i;return}
    }
  }
  function blast(s,r){
    const cells=new Set();
    for(const i of r.cleared)for(const d of [8,-8,1,-1]){
      const k=i+d;
      if(s.board[k]&&Math.abs(i%8-k%8)<=1&&!r.added.includes(k))cells.add(k);
    }
    const removed=[...cells].sort((a,b)=>(s.board[b]===7)-(s.board[a]===7)).slice(0,3);
    for(const i of removed){s.board[i]=0;r.cleared.push(i)}
    r.blast=removed.length;
  }
  function advance(s,r){
    const {count}=r;
    s.peak=Math.max(s.peak,s.combo);
    if(!s.mode)return;
    s.turns--;
    if(s.mode===1){
      const n=s.moves/10;
      if(Number.isInteger(n)&&n<=3&&s.lines>=[3,7,12][n-1]){
        r.checkpoint=50*n;r.gain+=r.checkpoint;s.score+=r.checkpoint;
      }
      return;
    }
    const level=id=>rank(s,id),hazards=conditions(s),single=r.added.length===1;
    s.spent++;
    if((hazards&4)&&s.spent%4===0&&!count){s.turns=Math.max(0,s.turns-1);r.tax=true}
    let energy=count;
    const flash=count&&(s.flashes<level(5)||level(5)===3&&s.flashes%3===0);
    if(flash)energy++;
    if(count)s.flashes++;
    if(single&&((count&&level(3)>=2)||level(3)===3))energy++;
    if(single&&count&&active(s,1))energy++;
    if(count>=2||flash&&active(s,0)||level(4)===3&&s.combo>1)energy+=level(4);
    s.actual+=count;
    if(level(6)){
      const freq=5-level(6);
      s.charge+=energy+(single&&active(s,2)?1:0);
      r.refund=Math.floor(s.charge/freq);
      s.charge%=freq;
      s.turns+=r.refund;
      // Reactor output goes directly to progress, never back to Rhythm.
      if(active(s,3))energy+=r.refund;
    }
    if(energy>=4&&count)blast(s,r);
    if(energy>count){const extra=5*(energy-count);s.score+=extra;r.gain+=extra}
    const was=s.progress;
    r.blocked=Math.min(s.shield,energy);s.shield-=r.blocked;
    s.progress+=energy-r.blocked;
    if(s.progress<goal(s)&&s.turns>0){
      if((hazards&1)&&s.spent%4===0)debris(s,r);
      if(s.rescues<level(1)&&stuck(s)){
        s.rescues++;r.rescue=true;s.hand=deal(s.board,s.powers,conditions(s));
        if(active(s,4))s.turns+=2;
        if(active(s,5))s.progress+=2;
      }
    }
    r.phase=s.stage===8&&was<13&&s.progress>=13;
    r.energy=s.progress-was;
    if(s.progress>=goal(s)&&!won(s)){
      s.stage++;s.bonus=s.stage===3||s.stage===6;s.rerolled=false;s.legacy=false;
      s.offers=offers(s.powers);
    }
  }
  function move(s,k,x,y){
    if(s.offers.length||over(s))return;
    const p=s.hand[k];
    if(!p||!Number.isInteger(x)||!Number.isInteger(y))return;
    const result=preview(s.board,p,x,y);
    if(!result)return;
    const {board,count,added}=result;
    result.saved=!s.mode&&!count&&s.charge>0;
    const combo=count?s.combo+1:result.saved?s.combo:0, perfect=board.every(c=>!c);
    const gain=added.length+10*count*count*combo+(perfect?100:0);
    const hand=s.hand.slice();
    hand[k]=null;
    const next={...s,board,score:s.score+gain,combo,moves:s.moves+1,lines:s.lines+count,
      hand:hand.some(Boolean)?hand:deal(board,s.powers,conditions(s))};
    if(!s.mode)next.charge=count&&combo>=2?1:0;
    result.gain=gain;advance(next,result);
    return {next,...result,perfect};
  }
  function restore(s){
    if(!s||!Array.isArray(s.board)||s.board.length!==64||!s.board.every(v=>Number.isInteger(v)&&v>=0&&v<=7)
        ||!Array.isArray(s.hand)||s.hand.length!==3||!s.hand.some(Boolean)
        ||![s.score,s.combo,s.moves,s.lines].every(v=>Number.isSafeInteger(v)&&v>=0))return null;
    const hand=s.hand.map(p=>p?piece(p.key,p.color):null);
    if(hand.some(p=>p&&(!p.w||!Number.isInteger(p.color)||p.color<1||p.color>6)))return null;
    if(s.mode===undefined)return {...start(),...s,hand};
    if(![0,1,2].includes(s.mode)||![s.stage,s.turns,s.progress,s.actual].every(x=>Number.isSafeInteger(x)&&x>=0)
      ||s.stage>8||!Array.isArray(s.offers)||!Array.isArray(s.powers))return null;
    const ids=s.powers.concat(s.offers);
    if(ids.some(id=>!Number.isInteger(id)||id<1||id>6)||new Set(s.offers).size!==s.offers.length||ids.some(i=>rank(s,i)>3||rank(s,i)===3&&s.offers.includes(i)))return null;
    if(s.mode!==2&&ids.length)return null;
    if(s.route===undefined){
      return {...start(),...s,hand,legacy:s.mode===2&&!s.offers.length,peak:s.combo,
        rescues:s.rescued?1:0,flashes:s.actual?1:0};
    }
    if(![s.spent,s.shield,s.route,s.rescues,s.flashes,s.charge,s.peak].every(n=>Number.isSafeInteger(n)&&n>=0)
      ||s.shield>2||s.route>3||s.rescues>rank(s,1)||s.offers.length>3)return null;
    return {...s,hand};
  }
  return {shapes,lines,spot,fits,preview,deal,start,over,move,restore,choose,won,reroll,canRoll,limit,goal,conditions,rank,links,active};
})();
if(typeof module!=='undefined') module.exports=Game;

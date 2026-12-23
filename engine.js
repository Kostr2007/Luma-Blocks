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
  function deal(b,powers=[]){
    const pool=shapes.filter(p=>spot(b,p));
    const colors=[1,2,3,4,5,6];
    const hand=[];
    for(let i=0;i<3;i++){
      let p=pick(pool);
      if(i && hand.some(v=>v.key===p.key)) p=pick(pool);
      hand.push({...p,color:colors.splice(Math.floor(Math.random()*colors.length),1)[0]});
    }
    if(powers.includes(3))hand[0]=piece("1",hand[0].color);
    return hand;
  }
  function start(empty=false,mode=0){
    const board=(empty?'0'.repeat(64):[
      '00000000','02200011','02200010','00000000',
      '33000444','30000040','30055002','00550022'
    ].join('')).split('').map(Number);
    return {board,mode,score:0,stage:0,turns:mode===1?30:0,progress:0,actual:0,powers:[],
      offers:mode===2?offers([]):[],rescued:false,combo:0,moves:0,lines:0,empty,hand:empty?deal(board):
      [piece('10/10/11',1),piece('111',3),piece('111/010',5)]};
  }
  function offers(powers){
    const pool=[1,2,3,4,5,6].filter(n=>!powers.includes(n)), choices=[];
    while(pool.length&&choices.length<3)choices.push(pool.splice(Math.floor(Math.random()*pool.length),1)[0]);
    return choices.sort();
  }
  function choose(s,id){
    if(!s.offers.includes(id))return s;
    const powers=[...s.powers,id],rot=Math.floor(Math.random()*4);
    let board=start().board;
    for(let n=0;n<rot;n++)board=board.map((_,i)=>board[8*(7-i%8)+(i>>3)]);
    for(let n=0;n<2*s.stage;n++){
      const i=Math.floor(Math.random()*64);
      if(!board[i]){
        board[i]=1+Math.floor(Math.random()*6);
        if(lines.some(l=>l.every(v=>board[v])))board[i]=0;
      }
    }
    const hand=deal(board,powers);
    if(!s.stage)hand[1]=piece(rot%2?'1/1/1':'111',hand[1].color);
    return {...s,board,hand,powers,offers:[],turns:12+3*s.stage+(powers.includes(2)?4:0),
      combo:0,progress:0,actual:0,rescued:false};
  }
  const stuck=s=>!s.hand.some(p=>p&&spot(s.board,p));
  const won=s=>s.mode===2&&s.stage===4&&s.progress>=6;
  const over=s=>!s.offers.length&&(won(s)||(s.mode!==0&&!s.turns)||stuck(s));
  function advance(s,count){
    if(!s.mode)return;
    s.turns--;
    if(s.mode===1)return;
    const has=id=>s.powers.includes(id);
    s.progress+=count+(count&&!s.actual&&has(5)?1:0)+(count>=2&&has(4)?2:0);
    if(has(6))s.turns+=Math.floor((s.actual+count)/2)-Math.floor(s.actual/2);
    s.actual+=count;
    if(s.progress>=s.stage+2){
      if(!won(s)){s.stage++;s.offers=offers(s.powers)}
    }else if(s.turns&&has(1)&&!s.rescued&&stuck(s)){
      s.rescued=true;s.hand=deal(s.board,s.powers);
    }
  }

  function move(s,k,x,y){
    if(s.offers.length||over(s))return;
    const p=s.hand[k];
    if(!p||!Number.isInteger(x)||!Number.isInteger(y))return;
    const result=preview(s.board,p,x,y);
    if(!result)return;
    const {board,count,added}=result;
    const combo=count?s.combo+1:0, perfect=board.every(c=>!c);
    const gain=added.length+10*count*count*combo+(perfect?100:0);
    const hand=s.hand.slice();
    hand[k]=null;
    const next={...s,board,score:s.score+gain,combo,moves:s.moves+1,lines:s.lines+count,
      hand:hand.some(Boolean)?hand:deal(board,s.powers)};
    advance(next,count);
    return {next,...result,gain,perfect};
  }
  function restore(s){
    if(!s||!Array.isArray(s.board)||s.board.length!==64||!s.board.every(v=>Number.isInteger(v)&&v>=0&&v<=6)
        ||!Array.isArray(s.hand)||s.hand.length!==3||!s.hand.some(Boolean)
        ||![s.score,s.combo,s.moves,s.lines].every(v=>Number.isSafeInteger(v)&&v>=0))return null;
    const hand=s.hand.map(p=>p?piece(p.key,p.color):null);
    if(hand.some(p=>p&&(!p.w||!Number.isInteger(p.color)||p.color<1||p.color>6)))return null;
    if(s.mode===undefined)return {...start(),...s,hand};
    if(![0,1,2].includes(s.mode)||![s.stage,s.turns,s.progress,s.actual].every(x=>Number.isSafeInteger(x)&&x>=0)
      ||s.stage>4||!Array.isArray(s.offers)||!Array.isArray(s.powers))return null;
    const ids=s.powers.concat(s.offers);
    if(ids.some(id=>!Number.isInteger(id)||id<1||id>6)||new Set(ids).size!==ids.length)return null;
    if(s.mode===2?s.powers.length!==s.stage+(s.offers.length?0:1):ids.length>0)return null;
    return {...s,hand};
  }
  return {shapes,lines,spot,fits,preview,deal,start,over,move,restore,choose,won};
})();
if(typeof module!=='undefined') module.exports=Game;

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
  function deal(b){
    const pool=shapes.filter(p=>spot(b,p));
    const colors=[1,2,3,4,5,6];
    const hand=[];
    for(let i=0;i<3;i++){
      let p=pick(pool);
      if(i && hand.some(v=>v.key===p.key)) p=pick(pool);
      hand.push({...p,color:colors.splice(Math.floor(Math.random()*colors.length),1)[0]});
    }
    return hand;
  }
  function start(empty=false){
    const board=(empty?'0'.repeat(64):[
      '00000000','02200011','02200010','00000000',
      '33000444','30000040','30055002','00550022'
    ].join('')).split('').map(Number);
    return {board,score:0,combo:0,moves:0,lines:0,empty,hand:empty?deal(board):
      [piece('10/10/11',1),piece('111',3),piece('111/010',5)]};
  }
  const over=s=>!s.hand.some(p=>p&&spot(s.board,p));
  function move(s,k,x,y){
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
      hand:hand.some(Boolean)?hand:deal(board)};
    return {next,...result,gain,perfect};
  }
  function restore(s){
    if(!s||!Array.isArray(s.board)||s.board.length!==64||!s.board.every(v=>Number.isInteger(v)&&v>=0&&v<=6)
        ||!Array.isArray(s.hand)||s.hand.length!==3||!s.hand.some(Boolean)
        ||![s.score,s.combo,s.moves,s.lines].every(v=>Number.isSafeInteger(v)&&v>=0))return null;
    const hand=s.hand.map(p=>p?piece(p.key,p.color):null);
    if(hand.some(p=>p&&(!p.w||!Number.isInteger(p.color)||p.color<1||p.color>6)))return null;
    return {...s,hand};
  }
  return {shapes,lines,spot,fits,preview,deal,start,over,move,restore};
})();
if(typeof module!=='undefined') module.exports=Game;

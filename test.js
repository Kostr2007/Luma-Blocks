'use strict';
const assert=require('node:assert/strict'),test=require('node:test');
const G=require('./engine');
test('Opening, score, invalid moves and autosave',()=>{
 const s=G.start();
 assert.equal(G.move(s,0,1,1),undefined);
 assert.equal(G.move(s,1,6,0),undefined);
 assert.equal(G.move(s,1,-1,0),undefined);
 assert.equal(G.move(s,1,0,.5),undefined);
 const r=G.move(s,1,2,4);
 assert.equal(r.gain,13);
 assert.equal(r.next.combo,1);
 assert.equal(r.next.lines,1);
 assert.equal(r.cleared.length,8);
 assert.equal(s.score,0);
 assert.equal(G.move(r.next,1,0,0),undefined);
 assert.deepEqual(G.restore(JSON.parse(JSON.stringify(r.next))),r.next);
 assert.equal(G.restore({board:[]}),null);
 assert.equal(G.restore({...s,hand:[{},null,null]}),null);
});
test('A cross clears once per cell and scores two lines, a combo and the clear bonus',()=>{
 const s=G.start();
 s.board=Array.from({length:64},(_,i)=>(i>0&&(i<8||i%8===0))?1:0);
 s.hand=[{...G.shapes[0],color:2},null,null];s.combo=1;
 const r=G.move(s,0,0,0);
 assert.equal(r.count,2);assert.equal(r.cleared.length,15);
 assert.equal(r.gain,181);assert.equal(r.next.combo,2);assert.equal(r.perfect,true);
 assert.ok(r.next.hand.every(Boolean));
 assert.equal(G.move(r.next,0,0,0).next.combo,0);
});
test('No space for the remaining pieces ends a game',()=>{
 const s=G.start();
 s.board=Array.from({length:64},(_,i)=>(i+Math.floor(i/8))%2);
 assert.ok(G.over(s));
 s.hand[0]={...G.shapes[0],color:1};assert.ok(!G.over(s));
});
test('Random play preserves the board and score invariants',()=>{
 for(let game=0;game<120;game++){
  let s=G.start(game%2===0);
  for(let turn=0;turn<160&&!G.over(s);turn++){
   const choices=s.hand.flatMap((p,k)=>p?s.board.map((_,i)=>[k,i%8,i>>3]).filter(([,x,y])=>G.fits(s.board,p,x,y)):[]);
   assert.ok(choices.length);
   const r=G.move(s,...choices[Math.floor(Math.random()*choices.length)]);
   assert.ok(r.next.score>s.score);
   s=r.next;assert.equal(s.moves,turn+1);
   assert.equal(s.board.length,64);
   assert.ok(!G.lines.some(line=>line.every(i=>s.board[i])));
   if(s.hand.every(Boolean))assert.ok(s.hand.every(p=>G.spot(s.board,p)));
  }
 }
});

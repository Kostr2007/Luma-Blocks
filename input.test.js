'use strict';
// Run the offline bundle with a small DOM test double. No rendering required.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs'),vm=require('node:vm');
const html=fs.readFileSync('dist/Luma-Blocks.html','utf8');
const scripts=[...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(s=>s[1]);
function boot(store={},w=344,h=840){
 class Element{
  constructor(){
    this.dataset={};this.style={setProperty(){}};
    this.classList={add(){},toggle(){}};this.events={};this.children=[];
  }
  append(c){this.children.push(c)}
  get firstChild(){return this.children[0]}
  replaceChildren(...c){this.children=c}
  focus(){doc.activeElement=this}
  setPointerCapture(){}
  setAttribute(){}
  addEventListener(type,fn){this.events[type]=fn}
  getBoundingClientRect(){return {width:w,height:w,top:(h-w)*.5,left:20,bottom:(h+w)*.5}}
  showModal(){this.open=true}
  close(){this.open=false}
  querySelector(){return this.children[0]}
 }
 const ids={};for(const [,id] of html.matchAll(/ id="(\w+)"/g))ids[id]=new Element();
 const slots=[new Element(),new Element(),new Element()];
 const doc={querySelector:s=>ids[s.slice(1)],querySelectorAll:()=>slots,createElement:()=>new Element()};
 const events={};
 const ctx=vm.createContext({document:doc,window:{innerHeight:h},innerHeight:h,
   addEventListener:(k,fn)=>events[k]=fn,localStorage:{getItem:k=>store[k],setItem:(k,v)=>store[k]=v},
   setTimeout(){},clearTimeout(){}});
 scripts.forEach(js=>vm.runInContext(js,ctx));
 const read=expr=>vm.runInContext(expr,ctx);
 const pointer=(x,y,type='touch')=>({pointerId:1,isPrimary:true,button:0,detail:1,pointerType:type,
    preventDefault(){},clientX:20+x*w/8,clientY:(h-w)/2+y*w/8});
 return {slots,ids,events,read,pointer};
}
test('Standalone edition includes both scripts, wallpaper and font',()=>{
 assert.equal(scripts.length,2);
 assert.ok(html.includes('data:image/webp;base64,')&&html.includes('data:font/woff;base64,'));
 assert.ok(!html.includes('src="app.js"')&&!html.includes('href="style.css"'));
});
test('Touch, undo, reload and keyboard',()=>{
 const store={};
 const {slots,ids,events,read,pointer}=boot(store);
 const e=pointer(4,9);
 slots[1].events.pointerdown(e);events.pointerup(e);
 assert.equal(read('selected'),1);
 ids.board.events.click(pointer(2.5,4.5));
 assert.equal(read('state.score'),13);
 assert.equal(boot(store).read('state.score'),13);
 ids.undo.onclick();assert.equal(read('state.score'),0);
 assert.equal(read('best'),13);
 for(const key of ['2','ArrowDown','ArrowDown','ArrowDown','ArrowDown','ArrowRight','ArrowRight','Enter'])
    events.keydown({key,preventDefault(){}});
 assert.equal(read('state.lines'),1);
 assert.equal(read('state.score'),13);
 ids.pause.onclick();assert.ok(ids.menu.open);
 ids.menu.oncancel({preventDefault(){}});assert.ok(!ids.menu.open);
});
for(const type of ['touch','mouse']){
 test(type+' drag, invalid move, cancel and retry',()=>{
  const {slots,events,read,pointer}=boot();
  const start=pointer(4,9,type);
  slots[1].events.pointerdown(start);events.pointermove(pointer(1,1,type));events.pointercancel();
  assert.equal(read('selected'),-1);
  slots[1].events.pointerdown(start);
  const bad=pointer(2,type==='touch'?2.63:1.5,type);
  events.pointermove(bad);events.pointerup(bad);
  assert.equal(read('state.moves'),0);
  slots[1].events.pointerdown(start);
  const end=pointer(3.5,type==='touch'?5.63:4.5,type);
  events.pointermove(end);events.pointerup(end);
  assert.equal(read('state.score'),13);
 });
}
test('Independent modes, saved draft, themes and legacy save',()=>{
 const store={};
 const {read}=boot(store);
 read('choose(1);place(2,4);switchMode(2)');
 const choices=read('state.offers.join()');
 assert.equal(boot(store).read('state.offers.join()'),choices);
 read('state=Game.choose(state,state.offers[0]);skin=2;effects=false;resume();switchMode(1)');
 assert.equal(read('state.turns'),30);
 read('switchMode(0)');
 assert.equal(read('state.score'),13);
 assert.equal(boot(store).read('skin'),2);
 assert.equal(boot(store).read('effects'),false);
 read('switchMode(2)');
 assert.equal(read('state.powers.length'),1);
 assert.equal(read('previous'),null);
});
test('Dim only the piece being dragged and restore opacity on release',()=>{
 const {slots,events,pointer,read}=boot();
 slots.forEach(el=>{el.classList.toggle=(key,condition)=>{
    if(key==='drag'){assert.equal(typeof condition,'boolean');el.dimmed=condition}
 }});
 read('render()');
 assert.ok(slots.every(el=>!el.dimmed));
 slots[1].events.pointerdown(pointer(4,9));
 events.pointermove(pointer(4,7));
 assert.deepEqual(slots.map(el=>el.dimmed),[false,true,false]);
 events.pointercancel();
 assert.ok(slots.every(el=>!el.dimmed));
});

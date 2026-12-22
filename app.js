'use strict';
const $=s=>document.querySelector(s), board=$('#board'), slots=[...document.querySelectorAll('.slot')];
const floating=$('#float'), hint=$('#hint'), menu=$('#menu');
const cells=Array.from({length:64},()=>{
  const el=document.createElement('div');
  el.className='cell';
  board.append(el);
  return el;
});
const digits=[
  'M27 1.5C9 1.5 2 17 2 50S9 98.5 27 98.5 52 83 52 50 45 1.5 27 1.5Z',
  'M8 21 29 3V98',
  'M3 25Q5 1.5 27 1.5C53 1.5 58 29 41 48L2 97H53',
  'M3 22Q7 1.5 27 1.5C58 1.5 58 45 26 46H17C65 42 61 98.5 27 98.5Q5 98.5 2 76',
  'M42 98V2L1.5 70H55',
  'M48 3H10L5 49C14 35 51 31 51 68 51 107 7 106 2 78',
  'M49 19C45 -6 2 -12 2 52V67C2 110 52 108 52 67 52 26 2 32 2 67',
  'M1 3H53C30 35 20 66 16 98',
  'M27 46C-3 46 -2 1.5 27 1.5S57 46 27 46C-7 46 -7 98.5 27 98.5S61 46 27 46Z',
  'M5 81C9 106 52 112 52 48V33C52 -10 2 -8 2 33 2 74 52 68 52 33'
];
let saved={};
try{saved=JSON.parse(localStorage.getItem('luma-v1'))||{}}catch{}
let state=Game.restore(saved.state)||Game.start(),previous=Game.restore(saved.previous);
let best=Math.max(Number.isSafeInteger(saved.best)?saved.best:0,state.score);
let sound=saved.sound!==false, audio,selected=-1,drag=null,aim=null,page='',timer,keyboard=false;
function save(){
  try{localStorage.setItem('luma-v1',JSON.stringify({state,previous,best,sound}))}catch{}
}
function play(notes,duration=.24){
  if(!sound)return;
  try{
    audio??=new (window.AudioContext||window.webkitAudioContext)();
    if(audio.state==='suspended')audio.resume();
    notes.forEach((f,i)=>{
      const t=audio.currentTime+i*.068;
      const o=audio.createOscillator(),v=audio.createGain();
      o.frequency.value=f;
      v.gain.setValueAtTime(.0001,t);
      v.gain.exponentialRampToValueAtTime(.085,t+.009);
      v.gain.exponentialRampToValueAtTime(.0001,t+duration);
      o.connect(v).connect(audio.destination);o.start(t);o.stop(t+duration+.01);
    });
  }catch{}
}
function shape(p){
  const el=document.createElement('div');
  el.className='shape';el.dataset.c=p.color;
  el.style.setProperty('--w',p.w);el.style.setProperty('--h',p.h);
  if(p.w===5||p.h===5)el.style.setProperty('--mini','calc(var(--size)*.041)');
  for(const [x,y] of p.points){
    const tile=document.createElement('i');
    tile.style.cssText='--x:'+x+';--y:'+y;el.append(tile);
  }
  return el;
}
function drawScore(){
  $('#score').innerHTML=String(state.score).split('').map(d=>
    '<svg viewBox="-1 -1 '+(d==='1'?40:58)+' 102" aria-hidden="true"><path d="'+digits[d]+'"/></svg>').join('');
  $('#score').setAttribute('aria-label','Счёт '+state.score);
  $('#best').textContent=best;
}
function label(id,str,alt){
  $(id).title=str;$(id).setAttribute('aria-label',str);$(id).classList.toggle('alt',alt);
}
function instructions(){
  clearTimeout(timer);
  hint.textContent=selected>=0?(keyboard?'Стрелки для выбора места · Enter для хода':'Коснитесь поля, чтобы поставить фигуру'):
    state.moves===0?'Перетащите фигуру на поле':state.combo>1?'Комбо ×'+state.combo:'';
}
function tell(msg){
  clearTimeout(timer);hint.textContent=msg;timer=setTimeout(instructions,1750);
}
function paint(){
  cells.forEach((el,i)=>{
    el.className='cell';
    const color=state.board[i];
    el.dataset.c=color;
    if(color&&!el.firstChild)el.append(document.createElement('i'));
    if(!color)el.replaceChildren();
  });
  board.classList.toggle('aim',selected>=0);
  slots.forEach((el,k)=>{
    el.classList.toggle('chosen',k===selected);
    el.classList.toggle('drag',drag?.active&&drag.k===k);
    el.setAttribute('aria-pressed',String(k===selected));
  });
}
function render(){
  paint();drawScore();
  slots.forEach((el,k)=>{
    const p=state.hand[k];
    el.replaceChildren();
    el.disabled=!p;
    el.setAttribute('aria-label',p?'Фигура '+(k+1)+', размер '+p.w+' на '+p.h+', клеток '+p.points.length:'Место свободно');
    if(p)el.append(shape(p));
  });
  $('#undo').disabled=!previous;
  label('#sound',sound?'Выключить звук':'Включить звук',!sound);
  instructions();
}
function reset(){
  drag=null;aim=null;selected=-1;keyboard=false;
  floating.replaceChildren();paint();instructions();
}
function flash(el){
  board.append(el);
  el.addEventListener('animationend',()=>el.remove(),{once:true});
  setTimeout(()=>el.remove(),1250);
}
function place(x,y){
  const r=Game.move(state,selected,x,y);
  if(!r)return false;
  const color=state.hand[selected].color;
  previous=state;state=r.next;best=Math.max(best,state.score);
  reset();render();save();
  for(const i of r.added)if(state.board[i])cells[i].classList.add('pop');
  for(const i of r.cleared){
    const v=document.createElement('i');v.className='vanish';
    v.dataset.c=previous.board[i]||color;
    v.style.cssText='--x:'+i%8+';--y:'+Math.floor(i/8)+';animation-delay:'+(i%8+Math.floor(i/8))*9+'ms';flash(v);
  }
  if(r.count){
    const reward=document.createElement('div');reward.className='reward';
    reward.textContent=(r.perfect?'Чистое поле  ':state.combo>1?'Комбо ×'+state.combo+'  ':'')+'+'+r.gain;
    flash(reward);
    play([523,659,784,1046,1318].slice(0,Math.min(5,2+r.count+state.combo-1)),.5);
  }else play([262+color*32,392+color*49],.19);
  if(Game.over(state)){openPage('over');play([392,330,262],.6)}
  return true;
}
function choose(k,keys=false){
  if(!state.hand[k])return;
  const cancel=selected===k&&!keys;
  reset();
  if(cancel)return;
  selected=k;keyboard=keys;paint();instructions();play([523],.14);
  const p=state.hand[k];
  if(keys)board.focus({preventScroll:true});
  const first=Game.spot(state.board,p);
  if(!first)tell('Для этой фигуры пока нет места');
  else if(keys)show(first.x,first.y);
}
function show(x,y){
  if(aim&&aim.x===x&&aim.y===y)return;
  paint();aim={x,y};
  const p=state.hand[selected],r=Game.preview(state.board,p,x,y);
  if(!r){
    p.points.forEach(([a,b])=>cells[(y+b)*8+x+a].classList.add('bad'));
    return;
  }
  for(const i of r.added){
    cells[i].classList.add('ghost');cells[i].dataset.c=p.color;
    cells[i].append(document.createElement('i'));
  }
  for(const i of r.cleared)cells[i].classList.add('highlight');
}
function target(e,moving){
  const rect=board.getBoundingClientRect(),unit=rect.width/8,p=state.hand[selected];
  const touch=moving&&e.pointerType==='touch';
  const cx=e.clientX-rect.left,cy=e.clientY-rect.top-(touch?(p.h/2+.63)*unit:0);
  const x=cx-p.w*unit/2,y=cy-p.h*unit/2;
  const near=cx>=0&&cx<rect.width&&cy>=0&&cy<rect.height;
  if(moving){
    floating.style.transform='translate3d('+(rect.left+x)+'px,'+(rect.top+y)+'px,0)';
  }
  if(!near){aim=null;paint();floating.style.opacity='1';return}
  // For a tap, the touched square anchors the top-left of the shape.
  const col=Math.min(8-p.w,Math.max(0,moving?Math.round(x/unit):Math.floor(cx/unit)));
  const row=Math.min(8-p.h,Math.max(0,moving?Math.round(y/unit):Math.floor(cy/unit)));
  show(col,row);
  if(moving)floating.style.opacity=Game.fits(state.board,p,col,row)?'.24':'.72';
}
slots.forEach((el,k)=>{
  el.addEventListener('pointerdown',e=>{
    if(drag||!state.hand[k]||e.button!==0||!e.isPrimary)return;
    e.preventDefault();
    drag={id:e.pointerId,x:e.clientX,y:e.clientY,k,active:false};
    el.setPointerCapture(e.pointerId);
  });
  el.addEventListener('click',e=>{if(e.detail===0&&!drag)choose(k,true)});
});
addEventListener('pointermove',e=>{
  if(!drag||e.pointerId!==drag.id)return;
  if(!drag.active){
    if(Math.hypot(e.clientX-drag.x,e.clientY-drag.y)<6)return;
    drag.active=true;selected=drag.k;aim=null;keyboard=false;paint();hint.textContent='';
    floating.replaceChildren(shape(state.hand[selected]));play([440],.12);
  }
  target(e,true);
});
addEventListener('pointerup',e=>{
  if(!drag||e.pointerId!==drag.id)return;
  if(!drag.active){choose(drag.k);return}
  target(e,true);
  if(!aim||!place(aim.x,aim.y))reset();
});
addEventListener('pointercancel',()=>reset());
addEventListener('blur',()=>{if(drag)reset()});
addEventListener('resize',()=>{if(drag)reset()});
board.addEventListener('pointermove',e=>{
  if(selected!==-1&&!drag&&e.pointerType==='mouse')target(e,false);
});
board.addEventListener('pointerleave',()=>{if(!drag&&!keyboard){aim=null;paint()}});
board.addEventListener('click',e=>{
  if(selected<0||drag||!e.detail)return;
  target(e,false);
  if(aim&&!place(aim.x,aim.y)){tell('Здесь фигура не поместится');play([175],.15)}
});
function closePage(){
  page='';menu.close();reset();
}
function undo(){
  if(!previous)return;
  state=previous;previous=null;closePage();render();save();play([494,392]);
}
function start(empty){
  state=Game.start(empty);previous=null;closePage();render();save();play([392,523,659]);
}
function openPage(which,from=''){
  reset();page=which;
  const sheet=$('#sheet');
  const panel=(name,body,items)=>{
    sheet.innerHTML='<h2 id="heading">'+name+'</h2>'+body;
    for(const [text,fn] of items){
      const b=document.createElement('button');b.textContent=text;b.onclick=fn;sheet.append(b);
    }
    if(!menu.open)menu.showModal();
    sheet.querySelector('button').focus({preventScroll:true});
  };
  const again=['Новая игра',()=>openPage('restart',which)];
  const back=()=>from?openPage(from):closePage();
  const stats='<p>Счёт '+state.score+' · Линий '+state.lines+' · Ходов '+state.moves+'</p>';
  if(which==='pause')panel('Пауза',stats,[['Продолжить',closePage],again,['Как играть',()=>openPage('help','pause')]]);
  if(which==='restart')panel('Новая игра',state.moves&&!Game.over(state)?'<p>Текущая партия завершится.<br>Рекорд сохранится.</p>':'<p>Выберите начальное поле</p>',
    [['С готовой раскладкой',()=>start(false)],['С пустого поля',()=>start(true)],['Назад',back]]);
  if(which==='help')panel('Как играть',
    '<div class="guide"><p>Перетащите фигуру на поле или выберите её и коснитесь клетки для левого верхнего угла. Фигуры нельзя поворачивать.</p><p>Заполните строку или столбец, чтобы убрать их. Несколько линий за ход и очистки подряд дают больше очков. За пустое поле ещё 100 очков.</p><p>Поставьте все три фигуры, чтобы получить новые. Если ни одна из оставшихся фигур не помещается, партия заканчивается.</p><p>На клавиатуре используйте 1–3, стрелки и Enter. Esc снимает выбор или ставит игру на паузу. Ctrl + Z отменяет последний ход.</p></div>',[['Понятно',back]]);
  if(which==='over')panel('Ходов нет',stats+'<p>Рекорд '+best+'</p>',[['Сыграть ещё',()=>start(state.empty)],...(previous?[['Отменить ход',undo]]:[]),again]);
  menu.oncancel=e=>{e.preventDefault();if(which!=='over')back()};
}
$('#pause').onclick=()=>openPage('pause');
$('#help').onclick=()=>openPage('help');
$('#restart').onclick=()=>openPage('restart');
$('#undo').onclick=undo;
$('#sound').onclick=()=>{
  sound=!sound;save();play([523,784]);
  label('#sound',sound?'Выключить звук':'Включить звук',!sound);
};
$('#full').hidden=!document.fullscreenEnabled;
$('#full').onclick=async()=>{
  try{
    if(document.fullscreenElement)await document.exitFullscreen();
    else await document.documentElement.requestFullscreen();
  }catch{tell('Полноэкранный режим недоступен')}
};
document.onfullscreenchange=()=>label('#full',document.fullscreenElement?'Выйти из полноэкранного режима':'На весь экран',!!document.fullscreenElement);
addEventListener('keydown',e=>{
  if(menu.open)return;
  if(e.key==='Escape'){
    e.preventDefault();
    if(selected>=0||drag)reset();else openPage('pause');
    return;
  }
  if(drag)return;
  if((e.ctrlKey||e.metaKey)&&e.code==='KeyZ'){e.preventDefault();undo();return}
  if(e.altKey||e.ctrlKey||e.metaKey)return;
  if(['1','2','3'].includes(e.key))return choose(+e.key-1,true);
  if(selected<0)return;
  const p=state.hand[selected];
  if(e.key.startsWith('Arrow')){
    e.preventDefault();keyboard=true;
    const {x,y}=aim||{x:0,y:0};
    show(Math.min(8-p.w,Math.max(0,x+(e.key==='ArrowRight')-(e.key==='ArrowLeft'))),
         Math.min(8-p.h,Math.max(0,y+(e.key==='ArrowDown')-(e.key==='ArrowUp'))));
  }else if(aim&&(e.key==='Enter'||e.code==='Space')&&document.activeElement===board){
    e.preventDefault();if(!place(aim.x,aim.y))tell('Здесь фигура не поместится');
  }
});
render();
if(Game.over(state))openPage('over');

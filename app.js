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
let games=saved.games||{},skin=saved.skin||0,effects=saved.effects!==false;
function save(){
  games[state.mode]={state,previous,best};
  try{localStorage.setItem('luma-v1',JSON.stringify({state,previous,best,sound,games,skin,effects}))}catch{}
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
  $('#record').hidden=!!state.mode;
  $('#progress').hidden=!state.mode;
  $('#progress').textContent=status();
  $('#app').dataset.skin=skin;
}
function label(id,str,alt){
  $(id).title=str;$(id).setAttribute('aria-label',str);$(id).classList.toggle('alt',alt);
}
function instructions(){
  clearTimeout(timer);
  hint.textContent=selected>=0?(keyboard?'Стрелки для выбора места · Enter для хода':'Коснитесь поля, чтобы поставить фигуру'):
    state.mode===2?sectorRules(true)||stageNames[state.stage]+'  ·  Усилений '+state.powers.length:state.moves===0?'Перетащите фигуру на поле':state.combo>1?'Комбо ×'+state.combo+(state.charge?'  ·  Защита серии':''):'';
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
    el.classList.toggle('drag',!!drag?.active&&drag.k===k);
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
  $('#undo').hidden=state.mode===2;
  $('#pack').hidden=state.mode!==2;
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
function burst(r,color,old){
  const paths=['',
    '<ellipse rx="39" ry="17" transform="rotate(-30)"/><circle cx="31" cy="-19" r="4" fill="white"/>',
    '<circle r="31" stroke-dasharray="27 12"/>',
    '<path d="M5 -14L19 0 5 14M21 -14L35 0 21 14M-35 -11H-19M-40 0H-23M-35 11H-19"/>',
    '<path d="M10 -44L-2 -25H7L-6 -5 M-10 44L2 25H-7L6 5"/>',
    '<path d="M0 -46L3 -31L10 -28L3 -25L0 -12L-3 -25L-10 -28L-3 -31Z M0 46L4 31L14 28L4 25L0 12L-4 25L-14 28L-4 31Z" fill="currentColor"/>',
    '<path d="M-16 -23V-32 M-8 -23V-39 M0 -23V-29 M8 -23V-45 M16 -23V-33 M-12 23V32 M0 23V42 M12 23V36"/>'];
  function emit(i,c,art,t){
    const v=document.createElement('div');v.className='pulse fx'+c;v.dataset.c=c;
    v.style.cssText='left:'+(i%8+.5)*12.5+'%;top:'+((i>>3)+.5)*12.5+'%;animation-delay:'+t+'ms';
    v.innerHTML='<svg viewBox="-50 -50 100 100">'+art+'</svg>';flash(v);
  }
  for(const i of r.added)emit(i,color,paths[color],0);
  for(const i of r.cleared)emit(i,old.board[i]||color,'<path d="M-31 -25l3 3 M8 -41v8 M24 26l4 4 M-18 25l-3 7"/><circle r="18" opacity=".7"/>',(i%8+(i>>3))*22);
}
function place(x,y){
  const r=Game.move(state,selected,x,y);
  if(!r)return false;
  const color=state.hand[selected].color;
  const old=state;previous=state.mode===2?null:state;state=r.next;best=Math.max(best,state.score);
  reset();render();save();
  if(effects){
  burst(r,color,old);
  if(r.blast){const ring=document.createElement('div');ring.className='shock';flash(ring)}
  for(const i of r.added)if(state.board[i])cells[i].classList.add('pop');
  for(const i of r.cleared){
    const v=document.createElement('i');v.className='vanish';
    v.dataset.c=old.board[i]||color;
    v.style.cssText='--x:'+i%8+';--y:'+Math.floor(i/8)+';animation-delay:'+(i%8+Math.floor(i/8))*9+'ms';flash(v);
  }
  }
  if(r.count){
    const reward=document.createElement('div');reward.className='reward';
    reward.textContent=(r.perfect?'Чистое поле  ':state.combo>1?'Комбо ×'+state.combo+'  ':'')+'+'+r.gain;
    if(effects)flash(reward);
    play([523,659,784,1046,1318].slice(0,Math.min(5,2+r.count+state.combo-1)),.5);
  }else play([262+color*32,392+color*49],.19);
  if(r.phase)tell('Ядро · Вторая фаза');
  else if(r.rescue)tell('Орбита · Новый набор');
  else if(r.tax)tell('Жар · Потрачено 2 хода');
  else if(r.saved)tell('Серия сохранена');
  else if(r.checkpoint)tell('Рубеж · +'+r.checkpoint+' очков');
  else if(r.energy||r.blocked)tell((r.blast?'Взрыв · ':'')+'+'+r.energy+' энергии'+(r.refund?' · Ходы +'+r.refund:'')+(r.blocked?' · Щит −'+r.blocked:''));
  if(state.offers.length||Game.over(state)){
    board.inert=true;
    const end=state;
    const finish=()=>{if(end!==state||page)return;openPage(state.offers.length?'draft':'over');play(state.offers.length||Game.won(state)?[523,659,784]:[392,330,262],.6)};
    if(effects)setTimeout(finish,state.mode===2?1050:700);else finish();
  }
  return true;
}
function choose(k,keys=false){
  if(board.inert||!state.hand[k])return;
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
    if(board.inert||drag||!state.hand[k]||e.button!==0||!e.isPrimary)return;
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
  board.inert=false;
  for(const node of board.querySelectorAll?.('.pulse,.reward,.vanish')||[])node.remove();
}
function undo(){
  if(!previous)return;
  state=previous;previous=null;closePage();render();save();play([494,392]);
}
const modes=['Классика','Спринт','Экспедиция'];
const powers=['','Орбита','Турбина','Ускорение','Разряд','Вспышка','Ритм'];
const stageNames=['Берег','Маяк','Разлом','Зенит','Полюс','Бастион','Корона','Орбита','Ядро'];
const skins=['2014 · Стекло','2015 · Бумага','2016 · Аврора'];
const linkNames=['Сверхновая','Искра','Синкопа','Реактор','Манёвр','Гроза'];
const linkInfo=['Вспышка запускает Разряд','Линия блоком 1×1 даёт +1 энергии','Блок 1×1 заряжает Ритм ещё на 1','Возврат хода даёт +1 к цели','Спасение даёт ещё 2 хода','Спасение даёт +2 прямо к цели'];
const hazardNames=['Обломки','Тиски','Жар','Щит','Тяжесть'];
const hazardInfo=['Каждый 4-й ход падает серый блок','Новые наборы по две фигуры','На каждом 4-м ходу без линии −1 ход','Поглощает первые 2 энергии','Крупные фигуры, пока есть место'];
const roman=['','I','II','III'];
const level=id=>Game.rank(state,id);
function describe(id,n){
  switch(id){
    case 1:return 'Спасений от тупика за сектор · '+n;
    case 2:return '+'+(2*n)+(n===3?' ходов':' хода')+' в каждом секторе';
    case 3:return ['','Блок 1×1 в каждом наборе','Линия блоком 1×1 даёт +1 энергии','Любой ход блоком 1×1 даёт +1 энергии'][n];
    case 4:return n===3?'Две линии или комбо дают +3 энергии':'За 2+ линии сразу +'+n+' энергии';
    case 5:return ['','+1 энергии за первую очистку','+1 энергии за первые 2 очистки','+1 за первые 3 очистки и далее раз в 3'][n];
    case 6:return 'За каждые '+(5-n)+' ед. энергии +1 ход';
  }
}
function sectorRules(short=false){
  const mask=Game.conditions(state);
  const items=[];
  hazardNames.forEach((name,i)=>{
    if(!(mask&(1<<i)))return;
    if(short){
      if(i===0||i===2)name+=' '+(4-state.spent%4);
      if(i===3)name+=' '+state.shield;
      items.push(name);
    }else{
      const info=i===3&&!state.offers.length?'Осталось поглотить '+state.shield:hazardInfo[i];
      items.push(name+' · '+info);
    }
  });
  if(short)return items.join(' · ');
  if(state.stage===8&&mask===24)items.push('С 13 энергии · Обломки, Тиски и Жар');
  return items.length?'<p class="danger">'+items.join('<br>')+'</p>':'';
}
function route(){
  return '<div class="route">'+stageNames.map((name,i)=>'<span class="'+(i===state.stage?'now':i<state.stage?'past':'')+'">'+(i%3===2?'◆':'●')+'</span>').join('')+'</div>';
}
function upgrade(id){
  const rank=level(id);
  const pairs=linkNames.filter((_,i)=>!rank&&Game.links[i].includes(id)&&Game.links[i].some(level));
  const tag=pairs.length?'Связка · '+pairs.join(' + '):rank===2?'Максимальный уровень':rank?'Усилить эффект':'Новое усиление';
  return [powers[id]+'  '+(rank?roman[rank]+' → ':'')+roman[rank+1],
    ()=>{state=Game.choose(state,id);resume();play([392,523,784])},
    describe(id,rank+1)+'<em>'+tag+'</em>',id];
}
function status(){
  if(!state.mode)return 'Рекорд  '+best;
  if(state.mode===1){
    const mark=Math.min(2,Math.floor(state.moves/10));
    return state.lines+'/'+[3,7,12][mark]+' линий к ходу '+(mark+1)*10+' · Ходов '+state.turns;
  }
  return 'Сектор '+(state.stage+1)+'/'+(state.legacy?5:9)+' · Цель '+state.progress+'/'+Game.goal(state)+' · Ходов '+state.turns;
}
function resume(){
  closePage();render();save();
  if(state.offers.length)openPage('draft');
  else if(Game.over(state))openPage('over');
}
function switchMode(mode){
  save();
  const slot=games[mode];
  state=Game.restore(slot?.state)||Game.start(false,mode);
  previous=mode===2?null:Game.restore(slot?.previous);
  best=Math.max(slot?.best||0,state.score);
  resume();play([330,494,659]);
}
function start(empty){
  state=Game.start(empty,state.mode);previous=null;resume();play([392,523,659]);
}
function openPage(which,from=''){
  if(!page&&which!=='over'&&which!=='draft'&&(state.offers.length||Game.over(state)))which=state.offers.length?'draft':'over';
  reset();page=which;
  const sheet=$('#sheet');sheet.dataset.page=which;menu.scrollTop=0;
  const panel=(name,body,items)=>{
    sheet.innerHTML='<h2 id="heading">'+name+'</h2>'+body;
    for(const [text,fn,description,icon,active] of items){
      const b=document.createElement('button');
      if(description){
        b.className='option'+(active?' active':'');
        b.innerHTML=(icon?'<i data-c="'+icon+'"></i>':'')+'<span>'+text+'<small>'+description+'</small></span>';
      }else b.textContent=text;
      b.onclick=fn;b.disabled=!fn;sheet.append(b);
    }
    if(!menu.open)menu.showModal();
    sheet.querySelector('button:enabled').focus({preventScroll:true});
  };
  const again=['Новая игра',()=>openPage('restart',which)];
  const multi=['Режимы игры',()=>openPage('modes',which)];
  const back=()=>from?openPage(from):closePage();
  const stats='<p>Счёт '+state.score+' · Линий '+state.lines+' · Ходов '+state.moves+(state.mode===2?'<br>Сектор '+(state.stage+1):'<br>Лучшая серия ×'+state.peak)+'</p>';
  if(which==='pause')panel('Пауза',stats,[['Продолжить',closePage],multi,['Оформление',()=>openPage('styles','pause')],again,['Как играть',()=>openPage('help','pause')]]);
  if(which==='modes')panel('Режимы игры','<p>У каждого режима своя партия</p>',[
    ...modes.map((name,i)=>[name,()=>switchMode(i),['Без лимита, защита серии','30 ходов, бонусы каждые 10','9 секторов, усиления и боссы'][i],[1,3,5][i],state.mode===i]),['Назад',back]]);
  if(which==='styles')panel('Оформление','',[
    ...skins.map((name,i)=>[name,()=>{skin=i;resume();play([494,659])},['Матовое стекло и вечерние огни','Цветные слои и панель действий','Световые волны и звёздное небо'][i],0,skin===i]),
    ['Эффекты фигур · '+(effects?'Вкл':'Выкл'),()=>{effects=!effects;save();openPage('styles',from)}],['Готово',back]]);
  if(which==='pack'){
    const held=[...new Set(state.powers)].sort();
    panel(stageNames[state.stage]+' · '+(state.stage+1)+'/'+(state.legacy?5:9),route()+sectorRules()+
      '<p class="small">От 4 энергии за очистку взрыв убирает до 3 соседних блоков</p>',
      [...held.map(id=>[powers[id]+' '+roman[level(id)],null,describe(id,level(id))+
        (id===1?' · Осталось '+(level(id)-state.rescues):id===6?' · Заряд '+state.charge+'/'+(5-level(6)):''),id]),
       ['Связки',()=>openPage('links','pack')],['Продолжить',back]]);
  }
  if(which==='links'){
    panel('Связки','<div class="links">'+Game.links.map(([a,b],i)=>
      '<section class="'+(Game.active(state,i)?'live':'')+'"><b>'+linkNames[i]+(Game.active(state,i)?'  ✓':'')+'</b>'+
      '<em>'+powers[a]+' + '+powers[b]+'</em>'+linkInfo[i]+'</section>').join('')+'</div>',[['Усиления',back]]);
  }
  if(which==='draft')panel((state.stage%3===2?'Босс '+(state.stage+1)/3:'Сектор '+(state.stage+1))+' · '+stageNames[state.stage],
    route()+'<p class="small">Цель '+Game.goal(state)+' · Ходов '+Game.limit(state)+'<br>'+
    (state.bonus?'Награда за босса · Выберите первое из двух':'Повторный выбор повышает уровень')+'</p>'+sectorRules(),
    [...state.offers.map(upgrade),...(!Game.canRoll(state)?[]:[['Обновить · 1 раз',()=>{state=Game.reroll(state);save();openPage('draft');play([523,659])}]]),multi]);
  if(which==='restart')panel('Новая игра',state.moves&&!Game.over(state)?'<p>Текущая партия завершится.<br>Рекорд сохранится.</p>':'<p>'+modes[state.mode]+'</p>',
    [...(state.mode?[['Начать заново',()=>start(false)]]:[['С готовой раскладкой',()=>start(false)],['С пустого поля',()=>start(true)]]),['Назад',back]]);
  if(which==='help')panel('Как играть',
    '<div class="guide"><p>Перетащите фигуру на поле или выберите её и коснитесь клетки для левого верхнего угла.</p><p>Заполните строку или столбец. Очистки подряд и сразу несколько линий дают бонус. Пустое поле приносит 100 очков.</p><p>Поставьте все фигуры набора, чтобы получить новые. Если ни одна из оставшихся фигур не помещается, партия заканчивается.</p>'+
    (state.mode===2?'<p>Пройдите 9 секторов. Каждая линия даёт единицу энергии. Звезда открывает связки усилений. Серые обломки уходят вместе с линией. Отмены хода нет.</p>':
     state.mode===1?'<p>К 10, 20 и 30 ходу соберите суммарно 3, 7 и 12 линий. Рубежи приносят 50, 100 и 150 очков.</p>':
     '<p>Комбо ×2 защищает серию на один ход без очистки.</p>')+
    '<p>На клавиатуре используйте 1–3, стрелки и Enter. Esc снимает выбор или ставит игру на паузу.</p></div>',[['Понятно',back]]);
  if(which==='over')panel(Game.won(state)?'Маршрут пройден':state.mode===1&&!state.turns?'Финиш':state.mode===2?'Забег окончен':'Ходов нет',stats+'<p>Рекорд '+best+'</p>',[['Сыграть ещё',()=>start(state.empty)],...(previous?[['Отменить ход',undo]]:[]),multi]);
  menu.oncancel=e=>{e.preventDefault();if(which==='draft')openPage('modes','draft');else if(which!=='over')back()};
}
$('#pack').onclick=()=>openPage('pack');
$('#modes').onclick=()=>openPage('modes');
$('#styles').onclick=()=>openPage('styles');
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
  if(menu.open||board.inert)return;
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
if(state.offers.length)openPage('draft');else if(Game.over(state))openPage('over');

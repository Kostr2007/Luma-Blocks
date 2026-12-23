const {chromium}=require('playwright');
(async()=>{
 const b=await chromium.launch({executablePath:'/usr/bin/google-chrome',args:['--no-sandbox']});
 try{
 const p=await b.newPage({viewport:{width:393,height:852}});
 p.on('pageerror',err=>{console.error(err);process.exitCode=1});
 await p.goto('file://'+process.cwd()+'/dist/Luma-Blocks.html');
 const click=async selector=>p.locator(selector).click({timeout:3000});
 const shot=async n=>{
   if(n!=='fx')await p.waitForTimeout(300);
   await p.screenshot({path:'out/test-'+n+'.png'});
 };
 await click('#styles');await click('#sheet button:nth-of-type(2)');await shot('prism');
 await click('#modes');await click('#sheet button:nth-of-type(3)');await shot('draft');
 await click('#sheet button:nth-of-type(1)');
 await click('#styles');await click('#sheet button:nth-of-type(3)');await shot('aurora');
 await click('#pack');await shot('pack');await click('#sheet button:text-is("Связки")');await shot('links');
 await click('#sheet button:enabled');await click('#sheet button:last-child');
 await p.reload();await shot('reload');
 if(await p.locator('#tray .drag').count())throw new Error('Tray stayed dim after reload');
 await click('#modes');await click('#sheet button:nth-of-type(1)');
 await p.keyboard.press('2');for(let i=0;i<4;i++)await p.keyboard.press('ArrowDown');
 await p.keyboard.press('ArrowRight');await p.keyboard.press('ArrowRight');await p.keyboard.press('Enter');
 await p.waitForTimeout(140);await shot('fx');
 for(const [width,height] of [[320,568],[844,390],[1280,720],[412,892]]){
   await p.setViewportSize({width,height});await p.waitForTimeout(220);await shot(width);
 }
 // Deterministic late-game fixture used only in screenshots, never shipped with the game.
 await p.setViewportSize({width:393,height:852});
 await p.evaluate(()=>{
   state={...Game.start(false,2),stage:8,powers:[1,2,3,3,4,4,6,6,6,1],offers:[2,4,5],turns:15};
   openPage('draft');
 });
 await shot('boss');await click('#sheet button:nth-of-type(3)');
 await p.evaluate(()=>{
   state.progress=12;state.shield=0;state.board.fill(1,0,7);state.board[7]=0;
   state.hand[0]={...Game.shapes[0],color:3};
   selected=0;place(7,0);
   if(Game.conditions(state)!==7)throw Error('Missing phase two');
 });
 await shot('phase');
 await click('#pack');await shot('stack');await click('#sheet button:text-is("Связки")');await shot('chain');
 }finally{await b.close()}
})();

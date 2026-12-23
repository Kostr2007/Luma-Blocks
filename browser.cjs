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
 await click('#pack');await shot('pack');await click('#sheet button:enabled');
 await p.reload();await shot('reload');
 console.log(await p.locator('#tray,#tray button,#tray .shape,#tray i').evaluateAll(nodes=>nodes.map(el=>[el.className,getComputedStyle(el).opacity,getComputedStyle(el).filter])));
 await click('#modes');await click('#sheet button:nth-of-type(1)');
 await p.keyboard.press('2');for(let i=0;i<4;i++)await p.keyboard.press('ArrowDown');
 await p.keyboard.press('ArrowRight');await p.keyboard.press('ArrowRight');await p.keyboard.press('Enter');
 await p.waitForTimeout(140);await shot('fx');
 for(const [width,height] of [[320,568],[844,390],[1280,720],[412,892]]){
   await p.setViewportSize({width,height});await p.waitForTimeout(220);await shot(width);
 }
 }finally{await b.close()}
})();

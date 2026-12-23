// Rebuild the two additional wallpapers with Node + sharp. No downloaded textures.
const sharp=require('sharp');
const render=(name,art)=>sharp(Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="1200">'+art+'</svg>')).webp({quality:91}).toFile('assets/'+name+'.webp');
const grad=(id,a,b)=>'<linearGradient id="'+id+'" x1="0" x2="0.85" y1="0" y2="1"><stop stop-color="'+a+'"/><stop offset="1" stop-color="'+b+'"/></linearGradient>';
let paper='<defs>'+grad('sea','#00a6a8','#006578')+grad('cobalt','#3974bf','#28347a')+grad('sun','#ff9f45','#ef4461')+grad('blue','#55e4d4','#00aacc')+'</defs><rect width="100%" height="100%" fill="url(#sea)"/>';
for(const [d,color] of [['M0 30L1260 1200H0Z','cobalt'],['M0 0H1510L0 1010Z','blue'],['M0 0H1120L0 720Z','sea'],['M1600 150L400 1200H1600Z','sun'],['M1600 565L690 1200H1600Z','cobalt']]){
 for(let y=22;y>=2;y-=2)paper+='<path d="'+d+'" transform="translate('+(-y/3)+' '+y+')" fill="#071729" opacity=".04"/>';
 paper+='<path d="'+d+'" fill="url(#'+color+')" stroke="#ffffff" stroke-opacity=".23"/>';
}
render('prism',paper);
let stars='<defs>'+grad('night','#06102f','#24103e')+'<radialGradient id="halo"><stop stop-color="#5132b4"/><stop offset="1" stop-color="#271557" stop-opacity="0"/></radialGradient></defs><rect width="100%" height="100%" fill="url(#night)"/><ellipse cx="530" cy="620" rx="830" ry="820" fill="url(#halo)"/>';
let seed=789;const rnd=()=>((seed=seed*16807%2147483647)/2147483647);
for(let i=0;i<1000;i++)stars+='<circle cx="'+rnd()*1600+'" cy="'+rnd()*1200+'" r="'+(.25+rnd()**5*1.6)+'" fill="white" opacity="'+rnd()*.85+'"/>';
for(const [h,y,k,color] of [[750,150,1,'#23f8ff'],[1100,580,-1,'#9960ff'],[1280,790,.7,'#ff57c5']]){
 for(let i=0;i<135;i++){
   const j=i*k;
   stars+='<path d="M-10 '+(h+j)+' C 465 '+(h-590-j*3)+',850 '+(y+690+j*2)+',1610 '+(y-j*3)+'" stroke="'+color+'" stroke-width="'+(i%19?2:1)+'" fill="none" opacity="'+(i%19?.043:.36)+'"/>';
 }
}
render('aurora',stars);

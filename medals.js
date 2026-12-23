// Run with Node and sharp to regenerate the six metal-and-resin game sprites.
const sharp=require('sharp');
const tones=[
 ['#98fff5','#00cfc1','#00576a','#031f37'],
 ['#8ddaff','#278bff','#1633a4','#101747'],
 ['#ffec92','#ff9f21','#bd4505','#502305'],
 ['#ffb7bb','#ff4365','#b00853','#490b39'],
 ['#e9baff','#ab62ff','#5620c1','#250758'],
 ['#ebffa2','#ace633','#438d18','#12352b']
];
const fan=(d,n)=>Array.from({length:n},(_,i)=>'<path transform="rotate('+i*360/n+' 64 64)" d="'+d+'"/>').join('');
const glyphs=[
 '<g transform="rotate(-31 64 64)"><ellipse cx="64" cy="64" rx="47" ry="17" fill="none" stroke-width="7"/><circle cx="64" cy="64" r="19"/><circle cx="106" cy="56" r="5"/></g>',
 fan('M59 57Q42 47 53 24Q34 32 32 47L56 65Z',5)+'<circle cx="64" cy="64" r="9"/>',
 '<path d="M22 37H41L62 64 41 91H22L42 64ZM59 37H78L99 64 78 91H59L79 64Z"/>',
 '<path d="M77 19L29 69H58L45 108 99 53H69Z"/>',
 '<path d="M70 18Q71 57 106 64Q70 68 58 110Q57 72 22 64Q58 60 70 18Z"/><path d="M94 21L97 31 107 34 97 37 94 47 91 37 81 34 91 31Z"/>',
 '<path d="M29 52H44V92H29ZM56 28H71V92H56ZM83 42H98V92H83Z"/>'
];
function sprite(i){
 const [a,b,c,d]=tones[i];
 const gradient=(id,colors)=>'<linearGradient id="'+id+'" x2="0" y2="1">'+colors.map(([p,t])=>'<stop offset="'+p+'" stop-color="'+t+'"/>').join('')+'</linearGradient>';
 const outline='M19 2H115Q126 2 126 13V109L109 126H13Q2 126 2 115V19Z';
 const face='M21 10H113Q118 10 118 16V106L106 118H16Q10 118 10 112V21Z';
 const metal=gradient('metal',[[0,'#fff'],[.25,'#d9f6ff'],[.47,'#ffffff'],[.52,'#8dadcd'],[.75,'#eefbff'],[1,'#ffffff']]);
 return `<svg width="192" height="192" viewBox="0 0 128 128" xmlns="http://www.w3.org/2000/svg"><defs>
 ${metal}${gradient('rim',[[0,'#fff'],[.12,a],[.47,b],[.53,d],[.9,c],[1,a]])}
 ${gradient('shell',[[0,a],[.28,b],[.64,c],[.89,b],[1,a]])}
 <clipPath id="cut"><path d="${face}"/></clipPath>
 </defs>
 <path d="${outline}" stroke="${d}" stroke-width="3" fill="url(#rim)"/>
 <path d="M4 20L18 6H120L106 19Z" fill="white" opacity=".54"/>
 <path d="M5 122L24 106H108L124 110 110 124Z" fill="${d}" opacity=".57"/>
 <path d="${face}" stroke="${d}" stroke-width="3" fill="url(#shell)"/>
 <g clip-path="url(#cut)">
 <path d="M0 26L134 -8V31L0 99Z" fill="white" opacity=".16"/>
 <path d="M0 105L128 21V40L0 117Z" fill="${d}" opacity=".23"/>
 <path d="M0 107Q104 132 131 68V130H0Z" fill="white" opacity=".24"/>
 <g stroke="${d}" opacity=".16">${Array.from({length:26},(_,j)=>'<path d="M0 '+5*j+'h128"/>').join('')}</g>
 <g fill="${d}" stroke="${d}" stroke-width="5" stroke-linejoin="round" transform="translate(0 3)" opacity=".8">${glyphs[i]}</g>
 <g fill="url(#metal)" stroke="#fff" stroke-width="1.1" stroke-linejoin="round">${glyphs[i]}</g>
 <path d="M0 8H122V17Q38 16 0 48Z" fill="white" opacity=".37"/>
 </g>
 <path d="${face}" stroke="${a}" fill="none" stroke-width="1.6"/>
 <path d="M26 6H74M6 24V52" stroke="white" stroke-width="2.4"/>
 <path d="M82 122l4 -6m4 6 4 -6m4 6 4 -6" stroke="${a}" stroke-width="3"/>
 </svg>`;
}
(async()=>{
 const items=await Promise.all(tones.map((_,i)=>sharp(Buffer.from(sprite(i))).png().toBuffer()));
 await sharp({create:{width:1152,height:192,channels:4,background:'#00000000'}}).composite(items.map((input,i)=>({input,left:i*192,top:0}))).webp({quality:95,alphaQuality:100}).toFile('assets/medals.webp');
 await sharp('assets/medals.webp').resize(288,48).png().toFile('assets/mini.png');
})();

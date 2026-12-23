// Bundle the offline edition using only Node's standard library.
const fs=require('node:fs');
const read=f=>fs.readFileSync(f,'utf8');
const data=f=>fs.readFileSync(f).toString('base64');
const css=read('style.css').replace('assets/light.woff','data:font/woff;base64,'+data('assets/light.woff'))
  .replace('assets/mini.png','data:image/png;base64,'+data('assets/mini.png'))
  .replace('assets/prism.webp','data:image/webp;base64,'+data('assets/prism.webp'))
  .replace('assets/aurora.webp','data:image/webp;base64,'+data('assets/aurora.webp'))
  .replaceAll('assets/medals.webp','data:image/webp;base64,'+data('assets/medals.webp'))
  .replace('assets/dusk.webp','data:image/webp;base64,'+data('assets/dusk.webp'));
const html=read('index.html').replace('<link rel="stylesheet" href="style.css">',()=>'<style>'+css+'</style>')
 .replace(/<script src="(engine|app).js"><\/script>/g,(_,name)=>'<script>'+read(name+'.js')+'</script>')
 .replace('</html>',()=>'<!-- Open Sans Light, subset. Digitized data copyright (c) 2010-2011, Google Corporation.\n'+read('assets/LICENSE.txt')+'-->\n</html>');
fs.mkdirSync('dist',{recursive:true});
fs.writeFileSync('dist/Luma-Blocks.html',html);

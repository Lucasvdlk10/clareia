import {createServer,build} from 'vite';
import React from 'react';
import {renderToString} from 'react-dom/server';
import {readFileSync as read,writeFileSync as write} from 'node:fs';
const server=await createServer({server:{middlewareMode:true,hmr:false},appType:'custom',optimizeDeps:{noDiscovery:true}});
try{
 const {App}=await server.ssrLoadModule('/src/main.jsx');
 const html=renderToString(React.createElement(App));
 const output=read('publicar/index.html','utf8').replace(/<div id="root">.*?<\/div>/s,()=>'<div id="root">'+html+'</div>');
 if(!output.includes('<figure')||!output.includes('<details'))throw Error('HTML incompleto');
 write('publicar/index.html',output);
 // Versão separada para visualizar também via file:// sem servidor.
 process.env.NODE_ENV='production';
 const result=await build({logLevel:'error',define:{'process.env.NODE_ENV':JSON.stringify('production')},build:{write:false,lib:{entry:'src/main.jsx',name:'Clareia',formats:['iife']},rolldownOptions:{output:{codeSplitting:false}}}});
 const files=(Array.isArray(result)?result[0]:result).output;
 const js=files.find(x=>x.type==='chunk').code;
 const style=files.find(x=>x.fileName.endsWith('.css')).source;
 const preview=output.replace(/<script type="module"[^>]+><\/script>/,'').replace(/<link rel="stylesheet"[^>]+>/,()=>'<style>'+style+'</style>').replace('</body>',()=>'<script>'+js.replaceAll('</script','<\\/script')+'</script></body>');
 write('Abrir site.html',preview.replaceAll('./painel.png','./publicar/painel.png').replaceAll('./folha.png','./publicar/folha.png').replaceAll('./Clareia.apk','./publicar/Clareia.apk'));
}finally{await server.close()}
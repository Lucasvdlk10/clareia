import {chromium} from 'playwright-core';
import {preview} from 'vite';
import assert from 'node:assert/strict';
import {readFileSync,existsSync,mkdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
assert.ok(existsSync('publicar/index.html'),'Falta o site compilado');
const dir='../_project_delivery/audit';mkdirSync(dir,{recursive:true});
const app=await preview({build:{outDir:'publicar'},preview:{host:'127.0.0.1',port:4283,strictPort:true}});
const base='http://127.0.0.1:4283/';
const browser=await chromium.launch({channel:'chrome'});
const sha=p=>createHash('sha256').update(readFileSync(p)).digest('hex');
try {
 for(const [width,height] of [[1440,900],[360,800],[390,844],[768,1024],[1024,768],[320,640]]){
 const page=await browser.newPage({viewport:{width,height},reducedMotion:width===1440?'no-preference':'reduce',acceptDownloads:true});
 const errors=[];page.on('pageerror',e=>errors.push(e.message));page.on('console',m=>{if(m.type()==='error')errors.push(m.text())});page.on('response',r=>{if(r.status()>=400)errors.push(r.url())});
 const resp=await page.goto(base,{waitUntil:'networkidle'});assert.equal(resp.status(),200);assert.match(await page.title(),/Clareia/);
 await page.evaluate(()=>document.fonts.ready);
 if(width===1440){for(const w of [1250,885,375,1100,1440]){await page.setViewportSize({width:w,height});await page.waitForTimeout(140)}await page.waitForTimeout(650)}
 assert.equal(await page.locator('img').evaluateAll(els=>els.every(e=>e.complete&&e.naturalWidth>0)),true);
 await page.screenshot({path:`${dir}/site-${width}.png`,fullPage:width===390});
 assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
 assert.ok(await page.evaluate(()=>[...document.querySelectorAll('a[href^="#"]')].every(a=>document.querySelector(a.hash))));
 const buttons=page.locator('a[download]');assert.ok(await buttons.count()>=2);assert.ok((await buttons.first().boundingBox()).y<height);
 await page.locator('#exemplo button').nth(1).click();assert.match(await page.locator('[aria-live]').innerText(),/Freela/i);
 await page.locator('#exemplo button').nth(2).click();assert.match(await page.locator('[aria-live]').innerText(),/luz/i);
 for(const item of await page.locator('summary').all()){await item.click();assert.ok(await item.evaluate(e=>e.parentElement.open))}
 if(width===1440 || width===390){for (const button of await buttons.all()){
 const [dl]=await Promise.all([page.waitForEvent('download',{timeout:5500}),button.click()]);assert.equal(sha(await dl.path()),sha('../Clareia.apk'));await dl.delete();}}
 console.log(width,await page.title(),await page.locator('canvas').count(),errors);assert.deepEqual(errors,[]);await page.close();
 }
 const offline=await browser.newPage();const offlineErrors=[];
 offline.on('pageerror',err=>offlineErrors.push(err.message));offline.on('console',msg=>{if(msg.type()==='error')offlineErrors.push(msg.text())});
 await offline.goto(new URL('./Abrir site.html',import.meta.url).href,{waitUntil:'networkidle'});
 await offline.locator('#exemplo button').nth(1).click({timeout:3000});
 assert.match(await offline.locator('[aria-live]').innerText(),/Freela/i);
 assert.ok(await offline.locator('img').evaluateAll(els=>els.every(e=>e.complete&&e.naturalWidth>0)));
 console.log('Preview local:',await offline.title(),offlineErrors);assert.deepEqual(offlineErrors,[]);
 await offline.close();
}finally{await browser.close();await app.close()}

/* Actual Chromium WebRTC-to-WebRTC viewer test using synthetic silent canvas sender.
 * Does not emulate Android or verify native MediaProjection.
 * Set PLAYWRIGHT_MODULE / CHROME_BIN when Playwright is installed elsewhere.
 */
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const http=require('node:http'),fs=require('node:fs'),path=require('node:path'),os=require('node:os'),assert=require('node:assert/strict');
(async()=>{
 let ip='127.0.0.1';try{ip=Object.values(os.networkInterfaces()).flat().find(x=>x.family==='IPv4'&&!x.internal)?.address||ip}catch{}
 const browser=await chromium.launch({headless:true,executablePath:process.env.CHROME_BIN||undefined,args:['--no-sandbox','--disable-dev-shm-usage','--no-proxy-server']});
 const context=await browser.newContext();const sender=await context.newPage();
 const viewer=await context.newPage();const errors=[];viewer.on('pageerror',e=>errors.push(String(e)));
 const dir=path.resolve(__dirname,'../app/src/main/assets/viewer');
 let connected=false,token='test-token';
 const server=http.createServer(async(req,res)=>{
  const respond=(code,obj)=>{res.writeHead(code,{'Content-Type':'application/json'});res.end(JSON.stringify(obj))};
  if(req.url==='/api/status')return respond(200,{ready:true,occupied: connected});
  if(req.url==='/sender'){res.setHeader('Content-Type','text/html');res.end('<html><body>Silent test sender</body></html>');return}
  if(req.method==='POST'){
   let raw='';for await(const chunk of req)raw+=chunk;const b=JSON.parse(raw);
   if(req.url==='/api/offer'){
    if(b.pin!=='123456')return respond(401,{error:'pin'});
    try{
      const answer=await sender.evaluate(async offer=>{
       if(window.testPC)window.testPC.close();
       const pc=window.testPC=new RTCPeerConnection({iceServers:[]});
       await pc.setRemoteDescription({type:'offer',sdp:offer});
       const c=document.createElement('canvas');c.width=480;c.height=320;
       const ctx=c.getContext('2d');let x=0;
       clearInterval(window.drawTimer);
       window.drawTimer=setInterval(()=>{ctx.fillStyle='#1768dc';ctx.fillRect(0,0,480,320);ctx.fillStyle='white';ctx.fillRect((x++*5)%400,100,70,70);ctx.font='24px sans-serif';ctx.fillText('HACHIHI test sender',30,42)},60);
       const stream=c.captureStream(15);pc.addTrack(stream.getVideoTracks()[0],stream);
       await pc.setLocalDescription(await pc.createAnswer());
       if(pc.iceGatheringState!=='complete')await new Promise((resolve,reject)=>{
        const timer=setTimeout(()=>reject(Error('ICE timeout')),7000);pc.onicegatheringstatechange=()=>{if(pc.iceGatheringState==='complete'){clearTimeout(timer);resolve()}};
       });
       return pc.localDescription.sdp;
      },b.sdp);connected=true;return respond(200,{type:'answer',sdp:answer,token});
    }catch(e){console.error(e);return respond(503,{error:'negotiation'})}
   }
   if(req.url==='/api/leave'){connected=false;await sender.evaluate(()=>window.testPC?.close()).catch(()=>{});return respond(200,{ok:true})}
   if(req.url==='/api/heartbeat')return respond(200,{ok:true,state:'CONNECTED'});
   return respond(404,{error:'not_found'});
  }
  const file=req.url==='/'?'index.html':req.url.slice(1);
  if(!['index.html','style.css','app.js','icon.svg','vendor/qrcode.js'].includes(file))return respond(404,{error:'not_found'});
  res.setHeader('Content-Type',{'html':'text/html','css':'text/css','js':'text/javascript','svg':'image/svg+xml'}[file.split('.').pop()]);
  res.end(fs.readFileSync(path.join(dir,file)));
 });
 await new Promise(r=>server.listen(0,'0.0.0.0',r));const url='http://'+ip+':'+server.address().port;
 try{
  await sender.goto(url+'/sender');await viewer.setViewportSize({width:1440,height:900});await viewer.goto(url);
  assert.equal(await viewer.evaluate(()=>typeof RTCPeerConnection),'function');
  console.log('PASS RTCPeerConnection available; secure context:',await viewer.evaluate(()=>isSecureContext));
  await viewer.locator('#pin').fill('000000');await viewer.locator('#connect').click();await viewer.waitForFunction(()=>document.querySelector('#message').textContent.includes('PIN không đúng'));
  console.log('PASS incorrect PIN feedback');
  await viewer.locator('#pin').fill('123456');await viewer.locator('#connect').click();
  await viewer.waitForFunction(()=>document.querySelector('#video').videoWidth>0&&document.querySelector('#connection').dataset.state==='live',{},{timeout:35000});
  await viewer.waitForFunction(()=>document.querySelector('#resolution').textContent.includes('480'),{},{timeout:10000});
  console.log('PASS actual browser-to-browser WebRTC video playback and stats');
  await viewer.locator('#theme').click();assert.equal(await viewer.locator('html').getAttribute('data-theme'),'dark');
  await viewer.locator('#language').click();assert.equal(await viewer.locator('html').getAttribute('lang'),'en');
  await viewer.locator('#help').click();assert.equal(await viewer.locator('dialog').evaluate(d=>d.open),true);await viewer.locator('dialog button').click();
  console.log('PASS theme, language, help');
  await viewer.locator('#disconnect').click();assert.equal(await viewer.locator('#video').evaluate(v=>v.srcObject),null);
  console.log('PASS disconnect clears player');
  await viewer.setViewportSize({width:390,height:844});
  assert(await viewer.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));assert.equal(errors.length,0,errors.join('\n'));
  console.log('PASS mobile layout and zero unhandled page errors');
  if(process.env.SCREENSHOT_PATH)await viewer.screenshot({path:process.env.SCREENSHOT_PATH,fullPage:true});
 }finally{await browser.close();server.close()}
})().catch(e=>{console.error(e);process.exitCode=1});

/* Real Chromium frontend test. Fake LAN signaling; no Android capture required.
   All requests are intercepted; test fails if any external request is made.
   PLAYWRIGHT_MODULE=... CHROME_BIN=... node tests/offline-browser-test.cjs
*/
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const root=path.resolve(__dirname,'../app/src/main/assets/viewer');
const origin='http://192.168.50.25:8765';
const routes={'/':'index.html','/style.css':'style.css','/app.js':'app.js','/vendor/qrcode.js':'vendor/qrcode.js','/icon.svg':'icon.svg'};
const mime={html:'text/html; charset=utf-8',css:'text/css; charset=utf-8',js:'text/javascript; charset=utf-8',svg:'image/svg+xml'};
const server=fs.readFileSync(path.resolve(__dirname,'../app/src/main/java/com/hachihi/cast/CastServer.java'),'utf8');
const csp=server.match(/r\.addHeader\("Content-Security-Policy","([^"]+)"\)/)[1];
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.CHROME_BIN||undefined,args:['--no-sandbox','--disable-dev-shm-usage','--disable-background-networking','--no-proxy-server']});
 const context=await browser.newContext({acceptDownloads:true});const external=[],local=new Set(),errors=[],dialogs=[];
 try{
  await context.route('**/*', async route=>{
    const url=new URL(route.request().url());
    if(url.origin!==origin){external.push(url.href);await route.abort();return;}
    local.add(url.pathname);
    if(url.pathname==='/api/status'){await route.fulfill({status:200,contentType:'application/json',body:JSON.stringify({ready:true,occupied:false,version:'1.0.1'})});return;}
    const file=routes[url.pathname];
    if(!file){await route.fulfill({status:404,body:'not found'});return;}
    await route.fulfill({status:200,headers:{'Content-Type':mime[file.split('.').pop()],'Content-Security-Policy':csp,'Cache-Control':'no-store','X-Content-Type-Options':'nosniff'},body:fs.readFileSync(path.join(root,file))});
  });
  const page=await context.newPage();
  page.on('pageerror',e=>errors.push(String(e)));page.on('console',m=>{if(m.type()==='error'&&m.text().includes('Content Security Policy'))errors.push(m.text())});
  page.on('dialog',async d=>{dialogs.push(d.message());await d.dismiss()});
  await page.goto(origin);await page.waitForFunction(()=>document.querySelector('#connection').textContent==='Sẵn sàng');
  for(const url of ['/', '/style.css','/app.js','/vendor/qrcode.js','/icon.svg','/api/status'])assert(local.has(url),'missing local request: '+url);
  assert.equal(await page.evaluate(()=>typeof qrcode),'function');
  await page.locator('#showQr').click();
  const qr=page.locator('#qrCanvas svg');await qr.waitFor();
  assert.equal(await page.locator('#qrAddress').innerText(),origin+'/');
  const modules=Number(await qr.getAttribute('data-modules'));assert(modules>=21);
  assert.equal(await qr.locator('rect').getAttribute('fill'),'#ffffff');
  const payload=await page.evaluate(()=>{
   const matrix=qrcode(0,'M');matrix.addData(location.origin+'/','Byte');matrix.make();
   return Array.from({length:matrix.getModuleCount()},(_,y)=>Array.from({length:matrix.getModuleCount()},(_,x)=>matrix.isDark(y,x)?'1':'0').join('')).join('\n');
  });
  if(process.env.MATRIX_PATH)fs.writeFileSync(process.env.MATRIX_PATH,payload);
  await page.locator('#qrDialog form button').click();
  await page.locator('#theme').click();assert.equal(await page.locator('html').getAttribute('data-theme'),'dark');
  await page.locator('#language').click();assert.equal(await page.locator('html').getAttribute('lang'),'en');
  await page.locator('#showQr').click();assert.equal(await page.locator('#qrCanvas svg rect').getAttribute('fill'),'#ffffff');await page.locator('#qrDialog form button').click();
  await page.locator('#feedback').click();await page.locator('#feedbackText').fill('Offline test report');
  const downloadPromise=page.waitForEvent('download');await page.locator('#saveFeedback').click();
  const download=await downloadPromise;assert.equal(download.suggestedFilename(),'HACHIHI-Cast-feedback.txt');
  const report=fs.readFileSync(await download.path(),'utf8');assert(report.includes('Offline test report'));assert(!report.includes(origin));assert(!report.includes('123456'));
  await page.locator('#onlineFeedback').click();assert.equal(dialogs.length,1); // cancel; no navigation, no outbound request
  await page.locator('#closeFeedback').click();
  await page.setViewportSize({width:390,height:844});assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  assert.deepEqual(external,[]);assert.deepEqual(errors,[]);
  console.log('PASS real Chromium: bundled JS/CSS/SVG/QR served locally; QR renders in light/dark; language, feedback download; no external request; no CSP violation; responsive.');
  console.log('LOCAL REQUESTS: '+[...local].sort().join(', '));
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1});

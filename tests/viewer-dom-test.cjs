/* DOM/controller test only. WebRTC and server are simulated; no real video. */
const assert=require('node:assert/strict'),fs=require('fs'),path=require('path');
const {JSDOM}=require(process.env.JSDOM_MODULE||'jsdom');
const dir=path.resolve(__dirname,'../app/src/main/assets/viewer');
const dom=new JSDOM(fs.readFileSync(path.join(dir,'index.html'),'utf8'),{url:'http://192.168.1.10:8765/',runScripts:'outside-only'});
const w=dom.window,d=w.document,$=id=>d.getElementById(id);let released=false;
class FakeRTC{
 constructor(){this.iceGatheringState='complete';this.connectionState='new'}
 addTransceiver(){}
 async createOffer(){return{type:'offer',sdp:'v=0\r\na=candidate:1 1 udp 123 192.168.1.2 55555 typ host\r\n'}}
 async setLocalDescription(s){this.localDescription=s}
 async setRemoteDescription(s){this.connectionState='connected';this.onconnectionstatechange?.()}
 close(){this.connectionState='closed'}
 async getStats(){return new Map()}
}
w.RTCPeerConnection=FakeRTC;
w.fetch=async(url,options)=>{
 let status=200,o={ready:true,occupied:false};
 if(url==='/api/offer'){
  const body=JSON.parse(options.body);
  if(body.pin!=='123456'){status=401;o={error:'pin'}}else{o={token:'abc',sdp:'v=0\r\n',type:'answer'}}
 }
 if(url==='/api/leave'){released=true;o={ok:true}}
 return{ok:status===200,json:async()=>o};
};
w.HTMLDialogElement.prototype.showModal=function(){this.setAttribute('open','')};
w.HTMLDialogElement.prototype.close=function(){this.removeAttribute('open')};
w.AbortSignal.timeout=()=>undefined;
w.eval(fs.readFileSync(path.join(dir,'vendor/qrcode.js'),'utf8'));
w.eval(fs.readFileSync(path.join(dir,'app.js'),'utf8'));
const wait=()=>new Promise(r=>setTimeout(r,20));
(async()=>{
 try{
  await wait();assert.equal($('connection').textContent,'Sẵn sàng');
  $('pin').value='12x34a56';$('pin').dispatchEvent(new w.Event('input'));assert.equal($('pin').value,'123456');
  $('pin').value='000000';$('pairForm').dispatchEvent(new w.Event('submit',{cancelable:true}));await wait();
  assert.equal($('message').textContent,'PIN không đúng.');assert.equal($('connect').disabled,false);console.log('PASS wrong PIN and input filtering');
  $('pin').value='123456';$('pairForm').dispatchEvent(new w.Event('submit',{cancelable:true}));await wait();
  assert.equal($('connection').dataset.state,'live');assert.equal($('disconnect').disabled,false);console.log('PASS successful mocked negotiation');
  $('language').click();assert.equal(d.documentElement.lang,'en');assert.equal($('connection').textContent,'Live');
  $('theme').click();assert.equal(d.documentElement.dataset.theme,'dark');
  $('help').click();assert($('dialog').hasAttribute('open'));console.log('PASS language, theme, help controls');
  $('disconnect').click();await wait();assert(released);assert.equal($('disconnect').disabled,true);console.log('PASS disconnect releases token');
  console.log('ALL MOCK DOM TESTS PASSED');
 }finally{w.close()}
})().catch(e=>{console.error(e);process.exitCode=1});

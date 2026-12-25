'use strict';
const $ = id => document.getElementById(id);
const translations={
 vi:{subtitle:'Nhận màn hình điện thoại qua LAN',title:'Chiếu điện thoại lên máy tính',intro:'Mở HACHIHI Cast trên điện thoại, bắt đầu chia sẻ và nhập PIN.',help:'Hướng dẫn',preview:'Màn hình trực tiếp',fit:'Vừa khung',fill:'Lấp đầy',full:'Toàn màn hình',waitingTitle:'Chờ màn hình điện thoại',waitingCopy:'Nhập PIN hiển thị trong ứng dụng Android.',resolution:'Độ phân giải',jitter:'Jitter',connectTitle:'Kết nối điện thoại',pinHint:'PIN gồm 6 số, chỉ có hiệu lực trong phiên hiện tại.',pinLabel:'PIN chia sẻ',connect:'Kết nối',disconnect:'Ngắt kết nối',quick:'Kết nối nhanh',step1:'Cùng một mạng Wi-Fi/LAN.',step2:'Bật chia sẻ trong app Android.',step3:'Nhập PIN, màn hình sẽ xuất hiện.',trusted:'Chỉ dùng mạng tin cậy. PIN và ghép nối HTTP chưa được mã hóa.',free:'Miễn phí · Không quảng cáo',about:'Giới thiệu',terms:'Điều khoản',feedback:'Góp ý',close:'Đóng',checking:'Đang kiểm tra…',ready:'Sẵn sàng',busy:'Đã có máy xem',connecting:'Đang kết nối…',live:'Đang chiếu',offline:'Mất kết nối',idle:'Đã ngắt kết nối',unsupported:'Trình duyệt không hỗ trợ WebRTC. Hãy mở Chrome hoặc Edge.',pin:'PIN không đúng.',rate_limit:'Đã thử sai quá nhiều. Chờ 60 giây.',negotiation:'Không thương lượng được video. Thử lại hoặc đổi Wi-Fi.',expired:'Phiên đã hết hạn. Kết nối lại.',network:'Không thể kết nối tới điện thoại. Kiểm tra cùng Wi-Fi.',timeout:'Hết thời gian kết nối. Kiểm tra Wi-Fi hoặc tường lửa.',connectedMsg:'Đã nhận video. Bản này chưa hỗ trợ âm thanh.',pairMsg:'Đang thương lượng WebRTC trực tiếp…',helpText:'1. Bắt đầu chia sẻ trên Android và cấp quyền.\n2. Mở URL LAN trên PC.\n3. Nhập PIN. Nhấn Toàn màn hình nếu cần.\nNếu không có kết nối, kiểm tra chế độ Wi-Fi khách hoặc cách ly thiết bị.\nAndroid 14+ cần xác nhận mỗi phiên; nội dung bảo vệ có thể hiển thị đen.',aboutText:'HACHIHI Cast 1.0.1 là bản thử nghiệm truyền video Android qua WebRTC trong LAN. Không quảng cáo, không tài khoản, không máy chủ ngoài. Chỉ một thiết bị xem; chưa hỗ trợ âm thanh hoặc điều khiển. Giao diện, icon và QR được đóng gói nội bộ. Góp ý cục bộ không cần Internet; form online là tùy chọn.',termsText:'Chỉ chia sẻ nội dung có quyền. Sử dụng trong LAN tin cậy: video WebRTC được mã hóa trên đường truyền nhưng PIN và tín hiệu ghép nối qua HTTP chưa được mã hóa. Không sử dụng mạng công cộng. Viewer có thể ghi lại màn hình. Hãy dừng khi xem dữ liệu nhạy cảm. Không bảo đảm mọi thiết bị đều tương thích.'},
 en:{subtitle:'Receive your phone screen over LAN',title:'Mirror your phone to your computer',intro:'Open HACHIHI Cast on your phone, start sharing, and enter the PIN.',help:'Help',preview:'Live screen',fit:'Fit',fill:'Fill',full:'Fullscreen',waitingTitle:'Waiting for phone screen',waitingCopy:'Enter the PIN displayed in the Android app.',resolution:'Resolution',jitter:'Jitter',connectTitle:'Connect your phone',pinHint:'The six-digit PIN is valid for this session only.',pinLabel:'Sharing PIN',connect:'Connect',disconnect:'Disconnect',quick:'Quick setup',step1:'Join the same Wi-Fi/LAN.',step2:'Start sharing in the Android app.',step3:'Enter PIN to view your screen.',trusted:'Use a trusted LAN only. PIN and HTTP signaling are not encrypted.',free:'Free · No ads',about:'About',terms:'Terms',feedback:'Feedback',close:'Close',checking:'Checking…',ready:'Ready',busy:'Viewer already paired',connecting:'Connecting…',live:'Live',offline:'Connection lost',idle:'Disconnected',unsupported:'WebRTC unavailable. Open Chrome or Edge.',pin:'Incorrect PIN.',rate_limit:'Too many guesses. Wait 60 seconds.',negotiation:'Video negotiation failed. Retry or change Wi-Fi.',expired:'Session expired. Reconnect.',network:'Cannot reach the phone. Check Wi-Fi.',timeout:'Connection timed out. Check Wi-Fi or firewall.',connectedMsg:'Receiving video. Audio is not supported in this build.',pairMsg:'Negotiating a direct WebRTC connection…',helpText:'1. Start sharing and confirm on Android.\n2. Open the LAN URL on PC.\n3. Enter the PIN. Use fullscreen if desired.\nIf connection fails, check guest Wi-Fi or client isolation.\nAndroid 14+ requires per-session consent; protected content may be black.',aboutText:'HACHIHI Cast 1.0.1 is a LAN WebRTC video mirroring POC. No ads, account or external server. One viewer; no audio or remote control. The UI, icons and QR generator are packaged locally. Local feedback works offline; the online form is optional.',termsText:'Only share content you have permission to share. Use trusted LAN: WebRTC media is encrypted in transit, but PIN and signaling over HTTP are not encrypted. Avoid public networks. A viewer may record the screen. Stop before displaying sensitive data. Device compatibility is not guaranteed.'}
};
Object.assign(translations.vi,{
 showQr:'Mã QR địa chỉ LAN',qrTitle:'Mở địa chỉ LAN bằng QR',
 qrNote:'Quét bằng thiết bị xem khác cùng mạng LAN. QR chỉ chứa URL, vẫn cần PIN; chỉ một máy xem cùng lúc.',
 qrFailed:'Không tạo được QR. Hãy sử dụng URL bên dưới.',
 feedbackNote:'Ghi nội dung và tải báo cáo cục bộ. Không tự động gửi dữ liệu ra ngoài.',
 feedbackLabel:'Nội dung góp ý',saveFeedback:'Tải báo lỗi (.txt)',onlineFeedback:'Mở form online (tùy chọn)',
 savedFeedback:'Đã yêu cầu tải báo cáo cục bộ.',feedbackRequired:'Vui lòng nhập nội dung góp ý.',
 onlineConfirm:'Mở Google Form bằng Internet? Ứng dụng không tự gửi nội dung đã nhập.'
});
Object.assign(translations.en,{
 showQr:'LAN address QR',qrTitle:'Open the LAN address with QR',
 qrNote:'Scan with another viewer on the same LAN. The QR contains only the URL; PIN is still required. One viewer at a time.',
 qrFailed:'Could not generate QR. Use the address below.',
 feedbackNote:'Enter feedback and download a local report. Nothing is sent automatically.',
 feedbackLabel:'Feedback',saveFeedback:'Download report (.txt)',onlineFeedback:'Open online form (optional)',
 savedFeedback:'Local report download requested.',feedbackRequired:'Please enter feedback.',
 onlineConfirm:'Open Google Form using the Internet? The app will not submit your entered feedback.'
});
function readPref(k,f){try{return localStorage.getItem(k)||f}catch{return f}}
function writePref(k,v){try{localStorage.setItem(k,v)}catch{}}
let lang=readPref('language','vi')==='en'?'en':'vi', dark=readPref('theme','light')==='dark', fit=true;
let pc=null,token='',state='checking',messageKey='',messageError=false,heartbeatTimer,statsTimer,deadline,attempt=0,previousStats=null,generating=false;
const tr=k=>translations[lang][k]||k;
function updateLanguage(){
 document.documentElement.lang=lang;document.documentElement.dataset.theme=dark?'dark':'light';
 document.querySelectorAll('[data-i]').forEach(el=>el.textContent=tr(el.dataset.i));
 $('language').textContent=lang==='vi'?'EN':'VI';$('theme').textContent=dark?'☀':'☾';$('fit').textContent=tr(fit?'fit':'fill');
 setState(state);setMessage(messageKey,messageError);
 if($('qrDialog').open)renderQr();
}
function setState(s){
 state=s;$('connection').textContent=tr(s);
 $('connection').dataset.state=s==='live'?'live':['checking','connecting','busy'].includes(s)?'working':s==='offline'?'error':'idle';
}
function setMessage(k,error=false){messageKey=k;messageError=error;$('message').textContent=k?tr(k):'';$('message').classList.toggle('error',error)}
function setControls(active){
 $('connect').disabled=active;$('pin').disabled=active;$('disconnect').disabled=!active;
}
function resetStats(){previousStats=null;for(const id of ['resolution','fps','bitrate','jitter'])$(id).textContent='—'}
async function api(path,body,keepalive=false){
 const r=await fetch(path,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body),cache:'no-store',keepalive,signal:keepalive?undefined:AbortSignal.timeout(30000)});
 let payload={};try{payload=await r.json()}catch{}
 if(!r.ok)throw new Error(payload.error||'network');
 return payload;
}
function leave(t){if(t)api('/api/leave',{token:t},true).catch(()=>{})}
function cleanup(notify=true){
 attempt++;if(notify)leave(token);token='';generating=false;
 clearInterval(heartbeatTimer);clearInterval(statsTimer);clearTimeout(deadline);
 const old=pc;pc=null;if(old){old.ontrack=null;old.onconnectionstatechange=null;old.close()}
 $('video').srcObject=null;$('empty').hidden=false;setControls(false);resetStats();
}
function fail(k){cleanup();setState('offline');setMessage(k,true)}
function waitGather(p){
 if(p.iceGatheringState==='complete')return Promise.resolve();
 return new Promise((resolve,reject)=>{
   const onChange=()=>{if(p.iceGatheringState==='complete'){clearTimeout(timer);p.removeEventListener('icegatheringstatechange',onChange);resolve()}};
   const timer=setTimeout(()=>{p.removeEventListener('icegatheringstatechange',onChange);reject(new Error('timeout'))},9000);
   p.addEventListener('icegatheringstatechange',onChange);onChange();
 });
}
async function connect(event){
 event.preventDefault();if(pc||generating)return;
 if(!window.RTCPeerConnection){fail('unsupported');return}
 const pin=$('pin').value.trim();if(!/^\d{6}$/.test(pin)){$('pin').reportValidity();return}
 generating=true;const id=++attempt;setControls(true);setState('connecting');setMessage('pairMsg');
 try{
   const p=new RTCPeerConnection({iceServers:[],iceTransportPolicy:'all',bundlePolicy:'max-bundle'});pc=p;
   p.addTransceiver('video',{direction:'recvonly'});
   p.ontrack=e=>{if(pc!==p||id!==attempt)return;$('video').srcObject=e.streams[0]||new MediaStream([e.track]);$('video').play().catch(()=>{});};
   p.onconnectionstatechange=()=>{
     if(pc!==p||id!==attempt)return;
     if(p.connectionState==='connected'){clearTimeout(deadline);setState('live');setMessage('connectedMsg');}
     else if(p.connectionState==='failed'||p.connectionState==='closed')fail('network');
     else if(p.connectionState==='disconnected'){setState('connecting');clearTimeout(deadline);deadline=setTimeout(()=>{if(pc===p&&p.connectionState!=='connected')fail('timeout')},10000)}
   };
   const offer=await p.createOffer();await p.setLocalDescription(offer);await waitGather(p);
   if(id!==attempt)return;
   if(!p.localDescription.sdp.includes('a=candidate:'))throw new Error('network');
   const answer=await api('/api/offer',{pin,sdp:p.localDescription.sdp});
   if(id!==attempt){leave(answer.token);return}
   token=answer.token;await p.setRemoteDescription({type:'answer',sdp:answer.sdp});
   if(id!==attempt)return;
   generating=false;$('pin').value='';
   heartbeatTimer=setInterval(async()=>{if(id!==attempt||!token)return;try{await api('/api/heartbeat',{token})}catch(e){if(id===attempt)fail(e.message==='expired'?'expired':'network')}},7000);
   statsTimer=setInterval(()=>updateStats(p,id),1000);
   if(p.connectionState!=='connected')deadline=setTimeout(()=>{if(pc===p&&p.connectionState!=='connected')fail('timeout')},15000);
 }catch(e){if(id===attempt)fail(Object.hasOwn(translations[lang],e.message)?e.message:'network')}
}
async function updateStats(p,id){
 if(id!==attempt||pc!==p)return;
 try{
  const report=await p.getStats();if(id!==attempt)return;
  let video;report.forEach(r=>{if(r.type==='inbound-rtp'&&(r.kind==='video'||r.mediaType==='video'))video=r});
  if(!video)return;const w=video.frameWidth||$('video').videoWidth,h=video.frameHeight||$('video').videoHeight;
  if(w&&h)$('resolution').textContent=w+' × '+h;
  if(w&&h&&$('video').readyState>=2)$('empty').hidden=true;
  if(video.framesPerSecond!==undefined)$('fps').textContent=String(Math.round(video.framesPerSecond));
  if(previousStats){const dt=(video.timestamp-previousStats.timestamp)/1000;if(dt>0){$('bitrate').textContent=((video.bytesReceived-previousStats.bytesReceived)*8/dt/1000000).toFixed(2)+' Mb/s';if(video.framesPerSecond===undefined)$('fps').textContent=String(Math.round((video.framesDecoded-previousStats.framesDecoded)/dt))}}
  if(video.jitter!==undefined)$('jitter').textContent=Math.round(video.jitter*1000)+' ms';
  previousStats=video;
 }catch{}
}
async function refreshStatus(){
 if(pc||generating)return;
 try{
  const r=await fetch('/api/status',{cache:'no-store',signal:AbortSignal.timeout(5000)});if(!r.ok)throw Error();
  const s=await r.json();if(!pc&&!generating)setState(s.occupied?'busy':'ready');
 }catch{if(!pc&&!generating)setState('offline')}
}
$('pairForm').addEventListener('submit',connect);
$('pin').addEventListener('input',e=>{e.target.value=e.target.value.replace(/\D/g,'').slice(0,6)});
$('disconnect').addEventListener('click',()=>{cleanup();setState('idle');setMessage('');refreshStatus()});
$('video').addEventListener('playing',()=>{$('empty').hidden=true;setState('live')});
$('fullscreen').addEventListener('click',async()=>{try{if(document.fullscreenElement)await document.exitFullscreen();else await $('stage').requestFullscreen()}catch{setMessage('unsupported',true)}});
$('fit').addEventListener('click',()=>{fit=!fit;$('video').classList.toggle('cover',!fit);$('fit').textContent=tr(fit?'fit':'fill')});
$('theme').addEventListener('click',()=>{dark=!dark;writePref('theme',dark?'dark':'light');updateLanguage()});
$('language').addEventListener('click',()=>{lang=lang==='vi'?'en':'vi';writePref('language',lang);updateLanguage()});
for(const id of ['help','about','terms'])$(id).addEventListener('click',()=>{$('dialogTitle').textContent=tr(id);$('dialogText').textContent=tr(id+'Text');$('dialog').showModal()});
function renderQr(){
 // Only encode the serving origin, never PIN, token, page query or fragment.
 const url=new URL('/',location.origin).href;
 const target=$('qrCanvas');target.replaceChildren();$('qrAddress').textContent=url;
 try{
  const code=qrcode(0,'M');code.addData(url,'Byte');code.make();
  const count=code.getModuleCount(),quiet=4,extent=count+quiet*2,ns='http://www.w3.org/2000/svg';
  const svg=document.createElementNS(ns,'svg');
  svg.setAttribute('viewBox','0 0 '+extent+' '+extent);svg.setAttribute('role','img');svg.setAttribute('aria-label',tr('qrTitle'));
  svg.setAttribute('shape-rendering','crispEdges');svg.dataset.modules=String(count);
  const bg=document.createElementNS(ns,'rect');bg.setAttribute('width',String(extent));bg.setAttribute('height',String(extent));bg.setAttribute('fill','#ffffff');svg.append(bg);
  let commands='';
  for(let y=0;y<count;y++)for(let x=0;x<count;x++)if(code.isDark(y,x))commands+='M'+(x+quiet)+' '+(y+quiet)+'h1v1h-1z';
  const pixels=document.createElementNS(ns,'path');pixels.setAttribute('fill','#000000');pixels.setAttribute('d',commands);
  svg.append(pixels);target.append(svg);
 }catch{target.textContent=tr('qrFailed')}
}
$('showQr').addEventListener('click',()=>{renderQr();$('qrDialog').showModal()});
$('feedback').addEventListener('click',()=>{$('feedbackStatus').textContent='';$('feedbackDialog').showModal()});
$('closeFeedback').addEventListener('click',()=>$('feedbackDialog').close());
$('saveFeedback').addEventListener('click',()=>{
 const text=$('feedbackText').value.trim();
 if(!text){$('feedbackStatus').textContent=tr('feedbackRequired');return;}
 // No PIN, token, SDP or IP is included automatically.
 const report='HACHIHI Cast 1.0.1\n'+new Date().toISOString()+'\n\n'+text+'\n';
 const url=URL.createObjectURL(new Blob([report],{type:'text/plain;charset=utf-8'}));
 const a=document.createElement('a');a.href=url;a.download='HACHIHI-Cast-feedback.txt';document.body.append(a);a.click();a.remove();
 setTimeout(()=>URL.revokeObjectURL(url),1000);$('feedbackStatus').textContent=tr('savedFeedback');
});
$('onlineFeedback').addEventListener('click',()=>{
 if(window.confirm(tr('onlineConfirm')))window.open('https://forms.gle/A5tALBJdtuPisvLv5','_blank','noopener,noreferrer');
});
window.addEventListener('pagehide',()=>cleanup());
updateLanguage();refreshStatus();setInterval(refreshStatus,5000);

'use strict';
const $ = id => document.getElementById(id);
const translations={
 vi:{subtitle:'Nhận màn hình điện thoại qua LAN',title:'Chiếu điện thoại lên máy tính',intro:'Mở HACHIHI Cast trên điện thoại, bắt đầu chia sẻ và nhập PIN.',help:'Hướng dẫn',preview:'Màn hình trực tiếp',fit:'Vừa khung',fill:'Lấp đầy',full:'Toàn màn hình',waitingTitle:'Chờ màn hình điện thoại',waitingCopy:'Nhập PIN hiển thị trong ứng dụng Android.',resolution:'Độ phân giải',jitter:'Jitter',connectTitle:'Kết nối điện thoại',pinHint:'PIN gồm 6 số, chỉ có hiệu lực trong phiên hiện tại.',pinLabel:'PIN chia sẻ',connect:'Kết nối',disconnect:'Ngắt kết nối',quick:'Kết nối nhanh',step1:'Cùng một mạng Wi-Fi/LAN.',step2:'Bật chia sẻ trong app Android.',step3:'Nhập PIN, màn hình sẽ xuất hiện.',trusted:'Chỉ dùng mạng tin cậy. PIN và ghép nối HTTP chưa được mã hóa.',free:'Miễn phí · Không quảng cáo',about:'Giới thiệu',terms:'Điều khoản',feedback:'Góp ý',close:'Đóng',checking:'Đang kiểm tra…',ready:'Sẵn sàng',busy:'Đã đủ máy xem',connecting:'Đang kết nối…',live:'Đang chiếu',offline:'Mất kết nối',idle:'Đã ngắt kết nối',unsupported:'Trình duyệt không hỗ trợ WebRTC. Hãy mở Chrome hoặc Edge.',pin:'PIN không đúng.',rate_limit:'Đã thử sai quá nhiều. Chờ 60 giây.',negotiation:'Không thương lượng được video. Thử lại hoặc đổi Wi-Fi.',expired:'Phiên đã hết hạn. Kết nối lại.',network:'Không thể kết nối tới điện thoại. Kiểm tra cùng Wi-Fi.',timeout:'Hết thời gian kết nối. Kiểm tra Wi-Fi hoặc tường lửa.',connectedMsg:'Đã nhận video. Bản này chưa hỗ trợ âm thanh.',pairMsg:'Đang thương lượng WebRTC trực tiếp…',helpText:'1. Bắt đầu chia sẻ trên Android và cấp quyền.\n2. Mở URL LAN trên PC.\n3. Nhập PIN. Nhấn Toàn màn hình nếu cần.\nNếu không có kết nối, kiểm tra chế độ Wi-Fi khách hoặc cách ly thiết bị.\nAndroid 14+ cần xác nhận mỗi phiên; nội dung bảo vệ có thể hiển thị đen.',aboutText:'HACHIHI Cast 1.0.1 là bản thử nghiệm truyền video Android qua WebRTC trong LAN. Không quảng cáo, không tài khoản, không máy chủ ngoài. Hỗ trợ tối đa 6 thiết bị xem cùng lúc và bút vẽ 2 chiều; chưa hỗ trợ âm thanh hoặc điều khiển từ xa. Giao diện, icon và QR được đóng gói nội bộ. Góp ý cục bộ không cần Internet; form online là tùy chọn.',termsText:'Chỉ chia sẻ nội dung có quyền. Sử dụng trong LAN tin cậy: video WebRTC được mã hóa trên đường truyền nhưng PIN và tín hiệu ghép nối qua HTTP chưa được mã hóa. Không sử dụng mạng công cộng. Viewer có thể ghi lại màn hình. Hãy dừng khi xem dữ liệu nhạy cảm. Không bảo đảm mọi thiết bị đều tương thích.'},
 en:{subtitle:'Receive your phone screen over LAN',title:'Mirror your phone to your computer',intro:'Open HACHIHI Cast on your phone, start sharing, and enter the PIN.',help:'Help',preview:'Live screen',fit:'Fit',fill:'Fill',full:'Fullscreen',waitingTitle:'Waiting for phone screen',waitingCopy:'Enter the PIN displayed in the Android app.',resolution:'Resolution',jitter:'Jitter',connectTitle:'Connect your phone',pinHint:'The six-digit PIN is valid for this session only.',pinLabel:'Sharing PIN',connect:'Connect',disconnect:'Disconnect',quick:'Quick setup',step1:'Join the same Wi-Fi/LAN.',step2:'Start sharing in the Android app.',step3:'Enter PIN to view your screen.',trusted:'Use a trusted LAN only. PIN and HTTP signaling are not encrypted.',free:'Free · No ads',about:'About',terms:'Terms',feedback:'Feedback',close:'Close',checking:'Checking…',ready:'Ready',busy:'Viewer limit reached',connecting:'Connecting…',live:'Live',offline:'Connection lost',idle:'Disconnected',unsupported:'WebRTC unavailable. Open Chrome or Edge.',pin:'Incorrect PIN.',rate_limit:'Too many guesses. Wait 60 seconds.',negotiation:'Video negotiation failed. Retry or change Wi-Fi.',expired:'Session expired. Reconnect.',network:'Cannot reach the phone. Check Wi-Fi.',timeout:'Connection timed out. Check Wi-Fi or firewall.',connectedMsg:'Receiving video. Audio is not supported in this build.',pairMsg:'Negotiating a direct WebRTC connection…',helpText:'1. Start sharing and confirm on Android.\n2. Open the LAN URL on PC.\n3. Enter the PIN. Use fullscreen if desired.\nIf connection fails, check guest Wi-Fi or client isolation.\nAndroid 14+ requires per-session consent; protected content may be black.',aboutText:'HACHIHI Cast 1.0.1 is a LAN WebRTC video mirroring POC. No ads, account or external server. Supports up to 6 concurrent viewers and 2-way drawing; no audio or remote control. The UI, icons and QR generator are packaged locally. Local feedback works offline; the online form is optional.',termsText:'Only share content you have permission to share. Use trusted LAN: WebRTC media is encrypted in transit, but PIN and signaling over HTTP are not encrypted. Avoid public networks. A viewer may record the screen. Stop before displaying sensitive data. Device compatibility is not guaranteed.'}
};
Object.assign(translations.vi,{
 showQr:'Mã QR địa chỉ LAN',qrTitle:'Mở địa chỉ LAN bằng QR',
 qrNote:'Quét bằng thiết bị xem khác cùng mạng LAN. QR chỉ chứa URL, vẫn cần PIN; tối đa 6 máy xem cùng lúc.',
 qrFailed:'Không tạo được QR. Hãy sử dụng URL bên dưới.',
 feedbackNote:'Ghi nội dung và tải báo cáo cục bộ. Không tự động gửi dữ liệu ra ngoài.',
 feedbackLabel:'Nội dung góp ý',saveFeedback:'Tải báo lỗi (.txt)',onlineFeedback:'Mở form online (tùy chọn)',
 savedFeedback:'Đã yêu cầu tải báo cáo cục bộ.',feedbackRequired:'Vui lòng nhập nội dung góp ý.',
 onlineConfirm:'Mở Google Form bằng Internet? Ứng dụng không tự gửi nội dung đã nhập.'
});
Object.assign(translations.en,{
 showQr:'LAN address QR',qrTitle:'Open the LAN address with QR',
 qrNote:'Scan with another viewer on the same LAN. The QR contains only the URL; PIN is still required. Up to 6 viewers at once.',
 qrFailed:'Could not generate QR. Use the address below.',
 feedbackNote:'Enter feedback and download a local report. Nothing is sent automatically.',
 feedbackLabel:'Feedback',saveFeedback:'Download report (.txt)',onlineFeedback:'Open online form (optional)',
 savedFeedback:'Local report download requested.',feedbackRequired:'Please enter feedback.',
 onlineConfirm:'Open Google Form using the Internet? The app will not submit your entered feedback.'
});
Object.assign(translations.vi,{
 drawPen:'Bút vẽ',drawEraser:'Tẩy',drawUndo:'Hoàn tác',drawClear:'Xóa',
 sizeS:'S',sizeM:'M',sizeL:'L',
 tabScreen:'Màn hình trực tiếp',tabFiles:'Truyền file',
 filesTitle:'Truyền file LAN',
 filesHint:'Gửi/nhận file trực tiếp qua Wi-Fi nội bộ (tối đa 200 MB/file). Hãy ghép nối bằng PIN trước khi truyền.',
 filesDevicePlaceholder:'Tên máy này (tùy chọn)',
 filesUploadBtn:'Gửi file lên điện thoại',
 filesClearHistory:'Xóa lịch sử',
 filesSubList:'Danh sách file',
 filesSubHist:'Lịch sử',
 filesEmptyList:'Chưa có file nào. Chọn file để gửi hoặc thêm file từ điện thoại.',
 filesEmptyHist:'Chưa có lịch sử truyền file.',
 filesDownload:'Tải về',filesDelete:'Xóa',
 filesOk:'Thành công',filesFail:'Thất bại',
 filesNeedPair:'Hãy kết nối bằng PIN trước khi truyền file.',
 filesPickFirst:'Vui lòng chọn 1 file trước.',
 filesTooLarge:'File vượt quá giới hạn 200 MB.',
 filesUploading:'Đang gửi file…',
 filesUploaded:'Đã gửi thành công: ',
 filesUploadFail:'Gửi thất bại: ',
 filesDownloading:'Đang tải file…',
 filesDownloaded:'Đã tải về: ',
 filesFrom:'Từ',filesTo:'Đến',filesReason:'Lý do'
});
Object.assign(translations.en,{
 drawPen:'Draw',drawEraser:'Eraser',drawUndo:'Undo',drawClear:'Clear',
 sizeS:'S',sizeM:'M',sizeL:'L',
 tabScreen:'Live screen',tabFiles:'Files',
 filesTitle:'LAN File Transfer',
 filesHint:'Send/receive files directly over local Wi-Fi (max 200 MB/file). Pair with PIN first.',
 filesDevicePlaceholder:'This device name (optional)',
 filesUploadBtn:'Send file to phone',
 filesClearHistory:'Clear history',
 filesSubList:'Files',
 filesSubHist:'History',
 filesEmptyList:'No files yet. Choose a file to upload or share from Android.',
 filesEmptyHist:'No transfer history yet.',
 filesDownload:'Download',filesDelete:'Delete',
 filesOk:'Success',filesFail:'Failed',
 filesNeedPair:'Pair with the PIN before transferring files.',
 filesPickFirst:'Please select a file first.',
 filesTooLarge:'File exceeds the 200 MB limit.',
 filesUploading:'Uploading file…',
 filesUploaded:'Uploaded: ',
 filesUploadFail:'Upload failed: ',
 filesDownloading:'Downloading…',
 filesDownloaded:'Downloaded: ',
 filesFrom:'From',filesTo:'To',filesReason:'Reason'
});
function readPref(k,f){try{return localStorage.getItem(k)||f}catch{return f}}
function writePref(k,v){try{localStorage.setItem(k,v)}catch{}}
let lang=readPref('language','vi')==='en'?'en':'vi', dark=readPref('theme','light')==='dark', fit=true;
let pc=null,token='',state='checking',messageKey='',messageError=false,heartbeatTimer,statsTimer,drawTimer,filesTimer,deadline,attempt=0,previousStats=null,generating=false,viewerCount=0,maxViewers=6;
let drawActive=false,drawEraser=false,drawColor='#ef4444',drawWidth=0.009,drawVersion=-1,drawStrokes=[],localDrawing=false,localPoints=[];
let filesVersion=-1,fileEntries=[],historyEntries=[],filesTab='list',activeView='screen';
const tr=k=>translations[lang][k]||k;
function updateLanguage(){
 document.documentElement.lang=lang;document.documentElement.dataset.theme=dark?'dark':'light';
 document.querySelectorAll('[data-i]').forEach(el=>el.textContent=tr(el.dataset.i));
 $('language').textContent=lang==='vi'?'EN':'VI';$('theme').textContent=dark?'☀':'☾';$('fit').textContent=tr(fit?'fit':'fill');
 if($('deviceName'))$('deviceName').placeholder=tr('filesDevicePlaceholder');
 setState(state);setMessage(messageKey,messageError);renderFilesUi();
 if($('qrDialog').open)renderQr();
}
function setState(s){
 state=s;
 let label=tr(s);
 if(viewerCount>0&&(s==='ready'||s==='live'||s==='busy'))label+=' ('+viewerCount+'/'+maxViewers+')';
 $('connection').textContent=label;
 $('connection').dataset.state=s==='live'?'live':['checking','connecting','busy'].includes(s)?'working':s==='offline'?'error':'idle';
}
function setMessage(k,error=false){messageKey=k;messageError=error;$('message').textContent=k?tr(k):'';$('message').classList.toggle('error',error)}
function setControls(active){
 $('connect').disabled=active;$('pin').disabled=active;$('disconnect').disabled=!active;
 setDrawControls(active);
 setFileControls(active);
}
function setFileControls(active){
 if($('uploadBtn'))$('uploadBtn').disabled=!active;
 if($('clearHistoryBtn'))$('clearHistoryBtn').disabled=!active||historyEntries.length===0;
}
function setDrawControls(active){
 if(!$('drawBar'))return;
 if(!active){drawActive=false;if($('drawCanvas'))$('drawCanvas').classList.remove('drawing');}
 for(const id of ['drawToggle','eraserToggle','drawUndo','drawClear'])if($(id))$(id).disabled=!active;
 if($('drawToggle')){$('drawToggle').classList.toggle('active',drawActive&&!drawEraser);$('drawToggle').setAttribute('aria-pressed',String(drawActive&&!drawEraser));}
 if($('eraserToggle')){$('eraserToggle').classList.toggle('active',drawActive&&drawEraser);$('eraserToggle').setAttribute('aria-pressed',String(drawActive&&drawEraser));}
}
function resetStats(){previousStats=null;for(const id of ['resolution','fps','bitrate','jitter'])$(id).textContent='—'}
async function api(path,body,keepalive=false){
 const r=await fetch(path,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body),cache:'no-store',keepalive,signal:keepalive?undefined:AbortSignal.timeout(30000)});
 let payload={};try{payload=await r.json()}catch{}
 if(!r.ok){const err=new Error(payload.error||'network');if(payload.detail)err.detail=String(payload.detail);throw err;}
 return payload;
}
function leave(t){if(t)api('/api/leave',{token:t},true).catch(()=>{})}
function cleanup(notify=true){
 attempt++;if(notify)leave(token);token='';generating=false;
 clearInterval(heartbeatTimer);clearInterval(statsTimer);clearInterval(drawTimer);clearInterval(filesTimer);clearTimeout(deadline);
 drawVersion=-1;drawStrokes=[];localDrawing=false;localPoints=[];renderDraw();
 filesVersion=-1;fileEntries=[];historyEntries=[];renderFilesUi();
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
   token=answer.token;
   if(typeof answer.viewers==='number')viewerCount=answer.viewers;
   if(typeof answer.maxViewers==='number')maxViewers=answer.maxViewers;
   await p.setRemoteDescription({type:'answer',sdp:answer.sdp});
   if(id!==attempt)return;
   generating=false;$('pin').value='';
   heartbeatTimer=setInterval(async()=>{
    if(id!==attempt||!token)return;
    try{
     const hb=await api('/api/heartbeat',{token});
     if(id===attempt&&hb){
      if(typeof hb.viewers==='number')viewerCount=hb.viewers;
      if(typeof hb.maxViewers==='number')maxViewers=hb.maxViewers;
      if(state==='live')setState('live');
     }
    }catch(e){if(id===attempt)fail(e.message==='expired'?'expired':'network')}
   },7000);
   statsTimer=setInterval(()=>updateStats(p,id),1000);
   drawTimer=setInterval(()=>pollDraw(id),300);pollDraw(id);
   filesTimer=setInterval(()=>pollFiles(id),2000);pollFiles(id);
   if(p.connectionState!=='connected')deadline=setTimeout(()=>{if(pc===p&&p.connectionState!=='connected')fail('timeout')},15000);
 }catch(e){
  if(id===attempt){
   const key=Object.hasOwn(translations[lang],e.message)?e.message:'network';
   fail(key);
   if(e.detail)$('message').textContent=tr(key)+' ('+e.detail+')';
  }
 }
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
  const s=await r.json();
  if(typeof s.viewers==='number')viewerCount=s.viewers;
  if(typeof s.maxViewers==='number')maxViewers=s.maxViewers;
  if(!pc&&!generating)setState(s.occupied?'busy':'ready');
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
function drawCtx(){
 const c=$('drawCanvas');if(!c)return null;
 try{return c.getContext('2d')}catch{return null}
}
function syncCanvasSize(){
 const c=$('drawCanvas');if(!c)return null;
 const r=c.getBoundingClientRect();const w=Math.max(1,Math.round(r.width)),h=Math.max(1,Math.round(r.height));
 if(c.width!==w||c.height!==h){c.width=w;c.height=h}
 return c;
}
function paintStroke(ctx,pts,w,h,color,widthNorm,eraser){
 if(!Array.isArray(pts)||pts.length<2)return;
 const shortSide=Math.max(1,Math.min(w,h));
 ctx.save();
 ctx.lineCap='round';ctx.lineJoin='round';
 ctx.lineWidth=Math.max(2,Number(widthNorm||0.008)*shortSide*(eraser?2.6:1));
 if(eraser){ctx.globalCompositeOperation='destination-out';ctx.strokeStyle='#000000';}
 else{ctx.globalCompositeOperation='source-over';ctx.strokeStyle=/^#[0-9a-fA-F]{6}$/.test(color)?color:'#ef4444';}
 ctx.beginPath();
 let x0=pts[0]*w,y0=pts[1]*h;ctx.moveTo(x0,y0);
 if(pts.length===2){ctx.lineTo(x0+0.1,y0+0.1);}
 else{
  for(let i=2;i<pts.length;i+=2){const x=pts[i]*w,y=pts[i+1]*h;ctx.quadraticCurveTo(x0,y0,(x0+x)/2,(y0+y)/2);x0=x;y0=y;}
  ctx.lineTo(x0,y0);
 }
 ctx.stroke();ctx.restore();
}
function renderDraw(){
 const c=syncCanvasSize();const ctx=drawCtx();if(!c||!ctx)return;
 ctx.clearRect(0,0,c.width,c.height);
 for(const s of drawStrokes)paintStroke(ctx,s.points,c.width,c.height,s.color,s.width,Boolean(s.eraser));
 if(localDrawing&&localPoints.length>=2)paintStroke(ctx,localPoints,c.width,c.height,drawColor,drawWidth,drawEraser);
}
async function pollDraw(id){
 if(id!==attempt||!token)return;
 try{
  const res=await api('/api/draw/state',{token,since:drawVersion});
  if(id!==attempt||!res||typeof res.version!=='number')return;
  if(!res.unchanged&&Array.isArray(res.strokes)){drawVersion=res.version;drawStrokes=res.strokes;renderDraw();}
 }catch{}
}
function canvasPoint(e){
 const c=$('drawCanvas');const r=c.getBoundingClientRect();
 return [Math.max(0,Math.min(1,(e.clientX-r.left)/Math.max(1,r.width))),Math.max(0,Math.min(1,(e.clientY-r.top)/Math.max(1,r.height)))];
}
if($('drawToggle')){
 $('drawToggle').addEventListener('click',()=>{if(!token)return;drawActive=!(drawActive&&!drawEraser);drawEraser=false;$('drawCanvas').classList.toggle('drawing',drawActive);setDrawControls(true)});
 $('eraserToggle').addEventListener('click',()=>{if(!token)return;drawActive=!(drawActive&&drawEraser);drawEraser=true;$('drawCanvas').classList.toggle('drawing',drawActive);setDrawControls(true)});
 $('drawUndo').addEventListener('click',async()=>{if(!token)return;try{await api('/api/draw/action',{token,action:'undo'});pollDraw(attempt)}catch{}});
 $('drawClear').addEventListener('click',async()=>{if(!token)return;try{await api('/api/draw/action',{token,action:'clear'});pollDraw(attempt)}catch{}});
 document.querySelectorAll('.swatch').forEach(b=>b.addEventListener('click',()=>{
  drawColor=b.dataset.color||'#ef4444';drawEraser=false;
  document.querySelectorAll('.swatch').forEach(x=>x.classList.toggle('active',x===b));
  if(token){drawActive=true;$('drawCanvas').classList.add('drawing');setDrawControls(true);}
 }));
 document.querySelectorAll('.size-btn').forEach(b=>b.addEventListener('click',()=>{
  drawWidth=Number(b.dataset.width)||0.009;
  document.querySelectorAll('.size-btn').forEach(x=>x.classList.toggle('active',x===b));
 }));
 const dc=$('drawCanvas');
 if(dc){
  dc.addEventListener('pointerdown',e=>{if(!drawActive||!token)return;dc.setPointerCapture?.(e.pointerId);localDrawing=true;localPoints=canvasPoint(e);renderDraw();});
  dc.addEventListener('pointermove',e=>{
   if(!localDrawing)return;const [nx,ny]=canvasPoint(e);const len=localPoints.length;
   if(len>=2){const dx=nx-localPoints[len-2],dy=ny-localPoints[len-1];if(dx*dx+dy*dy<0.000015)return;}
   if(len<1200){localPoints.push(nx,ny);renderDraw();}
  });
  const finish=async()=>{
   if(!localDrawing)return;localDrawing=false;const pts=localPoints.slice();localPoints=[];renderDraw();
   if(pts.length<2||!token)return;
   try{await api('/api/draw/stroke',{token,color:drawColor,width:drawWidth,eraser:drawEraser,points:pts});pollDraw(attempt)}catch{}
  };
  dc.addEventListener('pointerup',finish);dc.addEventListener('pointercancel',finish);
  window.addEventListener('resize',renderDraw);
 }
}
function fmtSize(b){
 const n=Math.max(0,Number(b)||0);
 if(n<1024)return n+' B';
 const kb=n/1024;if(kb<1024)return kb.toFixed(1)+' KB';
 const mb=kb/1024;if(mb<1024)return mb.toFixed(2)+' MB';
 return (mb/1024).toFixed(2)+' GB';
}
function fmtTime(ms){
 if(!ms)return '—';
 const d=new Date(ms),p=v=>String(v).padStart(2,'0');
 return p(d.getDate())+'/'+p(d.getMonth()+1)+'/'+d.getFullYear()+' '+p(d.getHours())+':'+p(d.getMinutes())+':'+p(d.getSeconds());
}
function setViewTab(v){
 activeView=v;
 if($('screenView'))$('screenView').hidden=v!=='screen';
 if($('filesView'))$('filesView').hidden=v!=='files';
 if($('tabScreen')){$('tabScreen').classList.toggle('active',v==='screen');$('tabScreen').setAttribute('aria-selected',String(v==='screen'));}
 if($('tabFiles')){$('tabFiles').classList.toggle('active',v==='files');$('tabFiles').setAttribute('aria-selected',String(v==='files'));}
 if(v==='files'&&token)pollFiles(attempt);
 if(v==='screen')renderDraw();
}
function setFilesSubTab(t){
 filesTab=t;
 if($('filesListPanel'))$('filesListPanel').hidden=t!=='list';
 if($('filesHistPanel'))$('filesHistPanel').hidden=t!=='history';
 if($('webFilesListTab')){$('webFilesListTab').classList.toggle('active',t==='list');$('webFilesListTab').setAttribute('aria-selected',String(t==='list'));}
 if($('webFilesHistTab')){$('webFilesHistTab').classList.toggle('active',t==='history');$('webFilesHistTab').setAttribute('aria-selected',String(t==='history'));}
}
function renderFilesUi(){
 if(!$('filesList')||!$('filesHistory'))return;
 if($('webFilesListTab'))$('webFilesListTab').textContent=tr('filesSubList')+' ('+fileEntries.length+')';
 if($('webFilesHistTab'))$('webFilesHistTab').textContent=tr('filesSubHist')+' ('+historyEntries.length+')';
 setFileControls(Boolean(token));

 const fl=$('filesList');fl.replaceChildren();
 if(fileEntries.length===0){
  const e=document.createElement('div');e.className='files-empty';e.textContent=token?tr('filesEmptyList'):tr('filesNeedPair');fl.append(e);
 }else{
  for(const f of fileEntries){
   const card=document.createElement('div');card.className='file-card';
   const row=document.createElement('div');row.className='file-row';
   const info=document.createElement('div');info.className='file-info';
   const name=document.createElement('div');name.className='file-name';name.textContent=f.name||'file';
   const meta=document.createElement('div');meta.className='file-meta';
   meta.textContent=fmtSize(f.sizeBytes)+' • '+tr('filesFrom')+': '+(f.sender||'—')+' • '+fmtTime(f.addedAtMs);
   info.append(name,meta);
   const acts=document.createElement('div');acts.className='file-actions';
   const dl=document.createElement('button');dl.type='button';dl.className='primary';dl.textContent=tr('filesDownload');
   dl.addEventListener('click',()=>downloadFile(f));
   const del=document.createElement('button');del.type='button';del.className='secondary';del.textContent=tr('filesDelete');
   del.addEventListener('click',()=>deleteFile(f));
   acts.append(dl,del);row.append(info,acts);card.append(row);fl.append(card);
  }
 }

 const hl=$('filesHistory');hl.replaceChildren();
 if(historyEntries.length===0){
  const e=document.createElement('div');e.className='files-empty';e.textContent=token?tr('filesEmptyHist'):tr('filesNeedPair');hl.append(e);
 }else{
  for(const h of historyEntries){
   const card=document.createElement('div');card.className='hist-card';
   const top=document.createElement('div');top.className='hist-top';
   const badge=document.createElement('span');badge.className='hist-badge '+(h.ok?'ok':'fail');
   badge.textContent=tr(h.ok?'filesOk':'filesFail');
   const ts=document.createElement('span');ts.className='hist-time';ts.textContent=fmtTime(h.ts);
   top.append(badge,ts);
   const name=document.createElement('div');name.className='file-name';
   name.textContent=(h.fileName||'file')+' ('+fmtSize(h.sizeBytes)+')';
   const route=document.createElement('div');route.className='hist-route';
   route.textContent=tr('filesFrom')+': '+(h.from||'—')+' → '+tr('filesTo')+': '+(h.to||'—');
   card.append(top,name,route);
   if(!h.ok&&h.error){
    const err=document.createElement('div');err.className='hist-err';err.textContent=tr('filesReason')+': '+h.error;
    card.append(err);
   }
   hl.append(card);
  }
 }
}
async function pollFiles(id){
 if(id!==attempt||!token)return;
 try{
  const res=await api('/api/files/state',{token,since:filesVersion});
  if(id!==attempt||!res||typeof res.version!=='number')return;
  if(!res.unchanged&&Array.isArray(res.files)&&Array.isArray(res.history)){
   filesVersion=res.version;fileEntries=res.files;historyEntries=res.history;renderFilesUi();
  }
 }catch{}
}
function getDeviceName(){
 const v=$('deviceName')?.value.trim()||'';
 if(v)writePref('deviceName',v);
 return v;
}
async function uploadFile(){
 if(!token){setUploadMsg(tr('filesNeedPair'),true);return;}
 const f=$('fileInput')?.files?.[0];
 if(!f){setUploadMsg(tr('filesPickFirst'),true);return;}
 if(f.size>200*1024*1024){setUploadMsg(tr('filesTooLarge'),true);return;}
 setUploadMsg(tr('filesUploading'),false);
 $('uploadBtn').disabled=true;
 try{
  const r=await fetch('/api/files/upload',{
   method:'POST',
   headers:{
    'Content-Type':f.type||'application/octet-stream',
    'X-Token':token,
    'X-File-Name':encodeURIComponent(f.name||'file'),
    'X-Device-Name':encodeURIComponent(getDeviceName())
   },
   body:f,cache:'no-store'
  });
  let payload={};try{payload=await r.json()}catch{}
  if(!r.ok)throw new Error(payload.error||'upload_failed');
  $('fileInput').value='';
  setUploadMsg(tr('filesUploaded')+(payload.name||f.name),false);
  pollFiles(attempt);
 }catch(e){
  setUploadMsg(tr('filesUploadFail')+(e.message||'network'),true);
  pollFiles(attempt);
 }finally{
  $('uploadBtn').disabled=!token;
 }
}
async function downloadFile(f){
 if(!token)return;
 setUploadMsg(tr('filesDownloading'),false);
 try{
  const r=await fetch('/api/files/download',{
   method:'POST',
   headers:{'Content-Type':'application/json'},
   body:JSON.stringify({token,id:f.id,deviceName:getDeviceName()}),
   cache:'no-store'
  });
  if(!r.ok)throw new Error('download_failed');
  const blob=await r.blob();
  const url=URL.createObjectURL(blob);
  const a=document.createElement('a');a.href=url;a.download=f.name||'file';
  document.body.append(a);a.click();a.remove();
  setTimeout(()=>URL.revokeObjectURL(url),1500);
  setUploadMsg(tr('filesDownloaded')+(f.name||'file'),false);
  pollFiles(attempt);
 }catch(e){
  setUploadMsg(tr('filesUploadFail')+(e.message||'download_failed'),true);
  pollFiles(attempt);
 }
}
async function deleteFile(f){
 if(!token)return;
 try{await api('/api/files/delete',{token,id:f.id});pollFiles(attempt);}catch{}
}
async function clearFileHistory(){
 if(!token)return;
 try{await api('/api/files/clear-history',{token});pollFiles(attempt);}catch{}
}
function setUploadMsg(text,err){
 const el=$('uploadStatus');if(!el)return;
 el.textContent=text;el.classList.toggle('error',Boolean(err));
}
if($('tabScreen')){
 $('tabScreen').addEventListener('click',()=>setViewTab('screen'));
 $('tabFiles').addEventListener('click',()=>setViewTab('files'));
 $('webFilesListTab').addEventListener('click',()=>setFilesSubTab('list'));
 $('webFilesHistTab').addEventListener('click',()=>setFilesSubTab('history'));
 $('uploadBtn').addEventListener('click',uploadFile);
 $('clearHistoryBtn').addEventListener('click',clearFileHistory);
 if($('deviceName'))$('deviceName').value=readPref('deviceName','');
}
setDrawControls(false);
setFileControls(false);
window.addEventListener('pagehide',()=>cleanup());
updateLanguage();
let pendingHashPin='';
try{
 const m=location.hash.match(/^#pin=(\d{6})$/);
 if(m){
  pendingHashPin=m[1];
  $('pin').value=pendingHashPin;
  history.replaceState(null,'',location.pathname+location.search);
 }
}catch{}
refreshStatus().then(()=>{
 if(pendingHashPin&&state==='ready'&&!pc&&!generating){
  const pinVal=pendingHashPin;pendingHashPin='';
  $('pin').value=pinVal;
  connect({preventDefault(){}});
 }
});
setInterval(refreshStatus,5000);

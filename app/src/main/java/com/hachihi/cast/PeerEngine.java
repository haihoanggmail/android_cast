package com.hachihi.cast;

import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjection;
import org.webrtc.*;
import java.util.Collections;
import java.util.concurrent.*;


/** Capture once per Android consent; replace peer connections without reusing consent. */
final class PeerEngine implements AutoCloseable {
    private EglBase egl;
    private PeerConnectionFactory factory;
    private SurfaceTextureHelper texture;
    private ScreenCapturerAndroid capture;
    private VideoSource source;
    private VideoTrack track;
    private PeerConnection pc;
    private volatile String owner;
    private int maxEdge, fps, bitrate;
    private int width,height;
    volatile String state="WAITING";
    private boolean closed;
    private static boolean initialized;
    private static synchronized void init(Context c){
        if(!initialized){
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(c).createInitializationOptions());
            initialized=true;
        }
    }
    PeerEngine(Context context,Intent consent, MediaProjection.Callback callback,int w,int h,int quality){
        maxEdge=quality==2?1920:quality==0?960:1280;
        fps=quality==0?20:30;
        bitrate=quality==2?5_000_000:quality==0?1_500_000:3_000_000;
        try {
            init(context);
            egl=EglBase.create();
            factory=PeerConnectionFactory.builder()
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(egl.getEglBaseContext(),true,true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(egl.getEglBaseContext()))
                .createPeerConnectionFactory();
            texture=SurfaceTextureHelper.create("cast-frames",egl.getEglBaseContext());
            source=factory.createVideoSource(true);
            capture=new ScreenCapturerAndroid(consent,callback);
            capture.initialize(texture,context,source.getCapturerObserver());
            int[] size=scaled(w,h); width=size[0];height=size[1];
            source.adaptOutputFormat(width,height,fps);
            capture.startCapture(width,height,fps);
            track=factory.createVideoTrack("hachihi-screen",source);
        } catch(RuntimeException e){close();throw e;}
    }
    private int[] scaled(int w,int h){
        double ratio=Math.min(1.0,(double)maxEdge/Math.max(Math.max(w,h),1));
        return new int[]{Math.max(2,((int)(w*ratio))&~1),Math.max(2,((int)(h*ratio))&~1)};
    }
    synchronized void resize(int w,int h){
        if(closed||capture==null||w<2||h<2)return;
        int[] size=scaled(w,h);
        if(size[0]==width&&size[1]==height)return;
        width=size[0]; height=size[1];
        capture.changeCaptureFormat(width,height,fps);
        source.adaptOutputFormat(width,height,fps);
    }
    private static final class SdpWait implements SdpObserver {
        final CountDownLatch latch=new CountDownLatch(1);
        SessionDescription result; String error;
        @Override public void onCreateSuccess(SessionDescription s){result=s;latch.countDown();}
        @Override public void onSetSuccess(){latch.countDown();}
        @Override public void onCreateFailure(String s){error=s;latch.countDown();}
        @Override public void onSetFailure(String s){error=s;latch.countDown();}
        void await() throws Exception {
            if(!latch.await(5,TimeUnit.SECONDS))throw new TimeoutException("SDP timeout");
            if(error!=null)throw new IllegalStateException(error);
        }
    }
    synchronized String answer(String token,String offer) throws Exception {
        if(closed)throw new IllegalStateException("Capture closed");
        disconnectCurrent();
        owner=token; state="CONNECTING";
        CountDownLatch gathered=new CountDownLatch(1);
        PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(Collections.emptyList());
        config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        config.continualGatheringPolicy=PeerConnection.ContinualGatheringPolicy.GATHER_ONCE;
        pc=factory.createPeerConnection(config,new PeerConnection.Observer(){
            @Override public void onSignalingChange(PeerConnection.SignalingState s){}
            @Override public void onIceConnectionChange(PeerConnection.IceConnectionState s){
                if(token.equals(owner))state=s.name();
            }
            @Override public void onIceConnectionReceivingChange(boolean b){}
            @Override public void onIceGatheringChange(PeerConnection.IceGatheringState s){
                if(s==PeerConnection.IceGatheringState.COMPLETE)gathered.countDown();
            }
            @Override public void onIceCandidate(IceCandidate c){}
            @Override public void onIceCandidatesRemoved(IceCandidate[] c){}
            @Override public void onAddStream(MediaStream s){}
            @Override public void onRemoveStream(MediaStream s){}
            @Override public void onDataChannel(DataChannel c){c.close();}
            @Override public void onRenegotiationNeeded(){}
            @Override public void onAddTrack(RtpReceiver r,MediaStream[] s){}
        });
        if(pc==null)throw new IllegalStateException("Peer unavailable");
        try{
            SdpWait remote=new SdpWait();
            pc.setRemoteDescription(remote,new SessionDescription(SessionDescription.Type.OFFER,offer)); remote.await();
            RtpSender sender=pc.addTrack(track,Collections.singletonList("hachihi"));
            if(sender==null)throw new IllegalStateException("Video sender unavailable");
            RtpParameters params=sender.getParameters();
            for(RtpParameters.Encoding encoding:params.encodings){encoding.maxBitrateBps=bitrate;encoding.maxFramerate=fps;}
            sender.setParameters(params);
            SdpWait create=new SdpWait();pc.createAnswer(create,new MediaConstraints());create.await();
            SdpWait local=new SdpWait();pc.setLocalDescription(local,create.result);local.await();
            if(pc.iceGatheringState()!=PeerConnection.IceGatheringState.COMPLETE&&!gathered.await(8,TimeUnit.SECONDS))
                throw new TimeoutException("ICE gathering timeout");
            SessionDescription answer=pc.getLocalDescription();
            if(answer==null||!answer.description.contains("a=candidate:"))throw new IllegalStateException("No LAN ICE candidate");
            return answer.description;
        }catch(Exception e){disconnectCurrent();throw e;}
    }
    private void disconnectCurrent(){
        owner=null;
        PeerConnection old=pc;pc=null;
        if(old!=null){old.close();old.dispose();}
        state="WAITING";
    }
    synchronized void disconnect(String token){if(token!=null&&token.equals(owner))disconnectCurrent();}
    @Override public synchronized void close(){
        if(closed)return; closed=true;
        try{disconnectCurrent();}catch(Exception ignored){}
        if(track!=null)try{track.dispose();}catch(Exception ignored){}
        if(capture!=null){
            try{capture.stopCapture();}catch(Exception ignored){}
            try{capture.dispose();}catch(Exception ignored){}
        }
        if(source!=null)try{source.dispose();}catch(Exception ignored){}
        if(texture!=null)try{texture.dispose();}catch(Exception ignored){}
        if(factory!=null)try{factory.dispose();}catch(Exception ignored){}
        if(egl!=null)try{egl.release();}catch(Exception ignored){}
    }
}

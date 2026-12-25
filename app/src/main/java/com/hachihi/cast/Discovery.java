package com.hachihi.cast;

import java.net.*;
import java.nio.charset.StandardCharsets;

/** Optional Windows discovery; sends address only, never PIN or media. */
final class Discovery implements AutoCloseable {
    private final DatagramSocket socket;
    private volatile boolean closed;
    Discovery(Lan.Address lan, int httpPort) throws Exception {
        socket=new DatagramSocket(null);
        socket.setReuseAddress(false);
        socket.bind(new InetSocketAddress(8766));
        Thread thread=new Thread(()->{
            byte[] buf=new byte[128];
            while(!closed){
                try{
                    DatagramPacket p=new DatagramPacket(buf,buf.length);socket.receive(p);
                    if(!lan.contains(p.getAddress()))continue;
                    if(!"HACHIHI_CAST_DISCOVER_V1".equals(new String(p.getData(),0,p.getLength(),StandardCharsets.US_ASCII)))continue;
                    byte[] reply=("HACHIHI_CAST_V1 "+lan.host()+":"+httpPort).getBytes(StandardCharsets.US_ASCII);
                    socket.send(new DatagramPacket(reply,reply.length,p.getAddress(),p.getPort()));
                }catch(Exception e){if(!closed)break;}
            }
        },"cast-discovery");
        thread.setDaemon(true);thread.start();
    }
    @Override public void close(){closed=true;socket.close();}
}

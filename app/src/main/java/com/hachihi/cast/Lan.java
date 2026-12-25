package com.hachihi.cast;

import android.content.Context;
import android.net.*;
import java.net.*;


final class Lan {
    static final class Address {
        final Inet4Address ip; final int prefix;
        Address(Inet4Address ip,int prefix){this.ip=ip;this.prefix=prefix;}
        String host(){return ip.getHostAddress();}
        boolean contains(InetAddress other){
            if(!(other instanceof Inet4Address)) return false;
            byte[] a=ip.getAddress(), b=other.getAddress();
            for(int i=0;i<4;i++){
                int bits=Math.min(8,Math.max(0,prefix-i*8));
                int mask=bits==0?0:((0xff << (8-bits)) & 0xff);
                if((a[i]&mask)!=(b[i]&mask))return false;
            }
            return true;
        }
    }
    /** Reject routed/public ICE addresses; retain local IPv4 and mDNS host candidates. */
    static String localOffer(String offer,Address lan){
        StringBuilder out=new StringBuilder();
        for(String line:offer.split("\\r?\\n")){
            if(line.startsWith("a=candidate:")){
                String[] f=line.split("\\s+");
                if(f.length<8||!"typ".equals(f[6])||!"host".equals(f[7]))continue;
                String ip=f[4];boolean local=ip.matches("[A-Za-z0-9-]{1,100}\\.local");
                if(!local&&ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")){
                    try{local=lan.contains(InetAddress.getByName(ip));}catch(Exception ignored){}
                }
                if(!local)continue;
            }
            if(!line.isEmpty())out.append(line).append("\r\n");
        }
        return out.toString();
    }
    static Address find(Context c){
        ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if(cm==null)return null;
        for(Network n:cm.getAllNetworks()){
            NetworkCapabilities cap=cm.getNetworkCapabilities(n);
            if(cap==null || !(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)))continue;
            LinkProperties lp=cm.getLinkProperties(n);
            if(lp==null)continue;
            for(LinkAddress la:lp.getLinkAddresses()){
                InetAddress a=la.getAddress();
                if(a instanceof Inet4Address && !a.isLoopbackAddress() && !a.isLinkLocalAddress() && la.getPrefixLength()>0)
                    return new Address((Inet4Address)a,la.getPrefixLength());
            }
        }
        return null;
    }
}

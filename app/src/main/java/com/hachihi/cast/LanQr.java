package com.hachihi.cast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.net.URI;
import java.util.EnumMap;
import java.util.Map;

/** Encode only the validated local HTTP viewer address. Never include PIN or session token. */
final class LanQr {
    private LanQr(){}
    static String viewerUrl(String address){
        URI uri=URI.create(address);
        String host=uri.getHost();
        if(!"http".equals(uri.getScheme())||host==null||!host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")||
                uri.getPort()<1||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null||
                !(uri.getPath().isEmpty()||"/".equals(uri.getPath())))throw new IllegalArgumentException("LAN IPv4 URL required");
        return "http://"+host+":"+uri.getPort()+"/";
    }
    static BitMatrix encode(String address,int size)throws WriterException{
        return encodeRaw(viewerUrl(address),size);
    }
    /** Builds an opt-in quick-connect link with the PIN in the URL #fragment (never sent in HTTP requests). */
    static String quickConnectUrl(String address,String pin){
        String base=viewerUrl(address);
        if(pin==null||!pin.matches("[0-9]{6}"))throw new IllegalArgumentException("Six-digit PIN required");
        return base+"#pin="+pin;
    }
    static BitMatrix encodeRaw(String content,int size)throws WriterException{
        Map<EncodeHintType,Object> hints=new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION,ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN,4);
        return new QRCodeWriter().encode(content,BarcodeFormat.QR_CODE,size,size,hints);
    }
}

package com.hachihi.cast;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.decoder.Decoder;
import java.nio.file.*;
import java.util.*;
public final class LanQrTest {
    private static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);System.out.println("PASS "+m);}
    public static void main(String[] args)throws Exception{
        String url="http://192.168.50.25:8765/";
        BitMatrix nativeQr=LanQr.encode("http://192.168.50.25:8765",280);
        int w=nativeQr.getWidth(),h=nativeQr.getHeight();int[] pixels=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)pixels[y*w+x]=nativeQr.get(x,y)?0xff000000:0xffffffff;
        BinaryBitmap image=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)));
        Map<DecodeHintType,Object> hints=new EnumMap<>(DecodeHintType.class);hints.put(DecodeHintType.PURE_BARCODE,Boolean.TRUE);
        check(new QRCodeReader().decode(image,hints).getText().equals(url),"Native QR decodes to LAN URL");
        for(String bad:new String[]{"http://192.168.1.2:8765/?pin=123456","http://192.168.1.2:8765/#token","https://example.com","http://user@192.168.1.2:8765/","http://192.168.1.2:8765/else"}){
            try{LanQr.viewerUrl(bad);throw new AssertionError("accepted "+bad);}catch(IllegalArgumentException expected){}
        }
        check(true,"QR URL validation blocks credentials, query, fragment and non-HTTP/IPv4 URL");
        if(args.length>0){
            List<String> rows=Files.readAllLines(Paths.get(args[0]));BitMatrix jsMatrix=new BitMatrix(rows.size());
            for(int y=0;y<rows.size();y++){checkLine(rows.get(y),rows.size());for(int x=0;x<rows.size();x++)if(rows.get(y).charAt(x)=='1')jsMatrix.set(x,y);}
            check(new Decoder().decode(jsMatrix).getText().equals(url),"Bundled JavaScript QR independently decoded by ZXing");
        }
    }
    private static void checkLine(String line,int n){if(line.length()!=n||!line.matches("[01]+"))throw new AssertionError("matrix invalid");}
}

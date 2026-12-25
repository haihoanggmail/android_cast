package com.hachihi.cast;
import java.net.*;
public class LanOfferTest{
 public static void main(String[] args)throws Exception{
  Lan.Address address=new Lan.Address((Inet4Address)InetAddress.getByName("192.168.10.25"),24);
  if(!address.contains(InetAddress.getByName("192.168.10.100")))throw new AssertionError("LAN address rejected");
  if(address.contains(InetAddress.getByName("192.168.11.100")))throw new AssertionError("routed address accepted");
  String input="v=0\r\na=candidate:1 1 udp 123 192.168.10.2 5001 typ host\r\na=candidate:2 1 udp 123 8.8.8.8 5002 typ host\r\na=candidate:3 1 udp 123 device-name.local 5003 typ host\r\na=candidate:4 1 udp 123 192.168.10.2 5004 typ srflx\r\n";
  String output=Lan.localOffer(input,address);
  if(!output.contains("192.168.10.2 5001")||!output.contains("device-name.local")||output.contains("8.8.8.8")||output.contains("typ srflx"))throw new AssertionError(output);
  System.out.println("PASS local subnet and candidate filtering");
 }
}

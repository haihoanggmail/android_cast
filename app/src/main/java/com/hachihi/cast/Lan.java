package com.hachihi.cast;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;

final class Lan {
    static final class Address {
        final Inet4Address ip;
        final int prefix;

        Address(Inet4Address ip, int prefix) { this.ip = ip; this.prefix = prefix; }

        String host() { return ip.getHostAddress(); }

        boolean contains(InetAddress other) {
            if (!(other instanceof Inet4Address)) return false;
            byte[] a = ip.getAddress(), b = other.getAddress();
            for (int i = 0; i < 4; i++) {
                int bits = Math.min(8, Math.max(0, prefix - i * 8));
                int mask = bits == 0 ? 0 : ((0xff << (8 - bits)) & 0xff);
                if ((a[i] & mask) != (b[i] & mask)) return false;
            }
            return true;
        }
    }

    /** Reject routed/public ICE addresses; retain local IPv4 and mDNS host candidates. */
    static String localOffer(String offer, Address lan) {
        StringBuilder out = new StringBuilder();
        for (String line : offer.split("\\r?\\n")) {
            if (line.startsWith("a=candidate:")) {
                String[] f = line.split("\\s+");
                if (f.length < 8 || !"typ".equals(f[6]) || !"host".equals(f[7])) continue;
                String ip = f[4];
                boolean local = ip.matches("[A-Za-z0-9-]{1,100}\\.local");
                if (!local && ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) {
                    try { local = lan.contains(InetAddress.getByName(ip)); } catch (Exception ignored) {}
                }
                if (!local) continue;
            }
            if (!line.isEmpty()) out.append(line).append("\r\n");
        }
        return out.toString();
    }

    private static boolean isPrivateIpv4(Inet4Address addr) {
        byte[] b = addr.getAddress();
        int first = b[0] & 0xff;
        int second = b[1] & 0xff;
        return first == 10
                || (first == 172 && second >= 16 && second <= 31)
                || (first == 192 && second == 168);
    }

    private static Address pickAddress(ConnectivityManager cm, Network n, boolean requirePrivate) {
        NetworkCapabilities cap = cm.getNetworkCapabilities(n);
        if (cap == null || !(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) {
            return null;
        }
        LinkProperties lp = cm.getLinkProperties(n);
        if (lp == null) return null;
        for (LinkAddress la : lp.getLinkAddresses()) {
            InetAddress a = la.getAddress();
            if (!(a instanceof Inet4Address)) continue;
            if (a.isLoopbackAddress() || a.isLinkLocalAddress() || la.getPrefixLength() <= 0) continue;
            Inet4Address v4 = (Inet4Address) a;
            if (!requirePrivate || isPrivateIpv4(v4)) {
                return new Address(v4, la.getPrefixLength());
            }
        }
        return null;
    }

    /** Prefer the active default Wi-Fi/Ethernet network and RFC1918 private IPv4 addresses. */
    static Address find(Context c) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return null;
        List<Network> candidates = new ArrayList<>();
        Network active = cm.getActiveNetwork();
        if (active != null) candidates.add(active);
        for (Network n : cm.getAllNetworks()) {
            if (active == null || !active.equals(n)) candidates.add(n);
        }
        for (Network n : candidates) {
            Address addr = pickAddress(cm, n, true);
            if (addr != null) return addr;
        }
        for (Network n : candidates) {
            Address addr = pickAddress(cm, n, false);
            if (addr != null) return addr;
        }
        return null;
    }
}

package io.github.wrngwrld.mmiobd;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;

/** The MMI's Wi-Fi: the same addresses in every car, 10.173.189.x, the MMI itself is 1. Asked for as a network without internet, so that Android keeps it although it leads nowhere */
final class Wifi extends ConnectivityManager.NetworkCallback implements Bridge.Find {
    private final ConnectivityManager manager; private volatile Bridge.Place place; private volatile Network network;
    Wifi(Context c) { manager = c.getSystemService(ConnectivityManager.class); }
    void start() { manager.requestNetwork(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), this); }
    void stop() { manager.unregisterNetworkCallback(this); place = null; network = null; }
    @Override public Bridge.Place place() { return place; }
    /** null while the phone is not in the MMI's Wi-Fi */
    Network network() { return network; }
    @Override public void onLinkPropertiesChanged(Network n, LinkProperties l) {
        for (LinkAddress a : l.getLinkAddresses()) { byte[] b = a.getAddress().getAddress(); if (b.length != 4 || b[0] != 10 || b[1] != (byte) 173 || b[2] != (byte) 189) continue;
            try { InetAddress mmi = InetAddress.getByAddress(new byte[] { 10, (byte) 173, (byte) 189, 1 }); network = n; place = new Bridge.Place() { @Override public InetAddress mmi() { return mmi; } @Override public void bind(DatagramSocket s) throws IOException { n.bindSocket(s); } }; } catch (IOException e) { /* four bytes are an address */ } return; }
        if (n.equals(network)) onLost(n);
    }
    @Override public void onLost(Network n) { if (n.equals(network)) { place = null; network = null; } }
}

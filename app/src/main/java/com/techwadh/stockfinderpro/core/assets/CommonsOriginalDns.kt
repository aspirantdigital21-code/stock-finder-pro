package com.techwadh.stockfinderpro.core.assets

import okhttp3.Dns
import java.net.InetAddress
import java.net.UnknownHostException

/** OkHttp 4.12 implements Dns as a Kotlin interface, not a fun interface. */
internal class CommonsOriginalDns(private val delegate:Dns=Dns.SYSTEM):Dns{
    override fun lookup(hostname:String):List<InetAddress>{
        if(hostname!="upload.wikimedia.org")throw UnknownHostException("Original host blocked")
        val addresses=delegate.lookup(hostname).filter(::publicAddress)
        if(addresses.isEmpty())throw UnknownHostException("No permitted original address")
        return addresses
    }
    private fun publicAddress(a:InetAddress):Boolean{
        val b=a.address
        // Initial route is deliberately IPv4-only, deny non-global ranges (including carrier NAT).
        if(b.size!=4||a.isAnyLocalAddress||a.isLoopbackAddress||a.isLinkLocalAddress||a.isSiteLocalAddress||a.isMulticastAddress)return false
        val x=b[0].toInt() and 255;val y=b[1].toInt() and 255
        return x in 1..223&&x!=127&&!(x==100&&y in 64..127)&&!(x==192&&y in setOf(0,2))&&
            !(x==198&&y in setOf(18,19,51))&&!(x==203&&y==0)
    }
}

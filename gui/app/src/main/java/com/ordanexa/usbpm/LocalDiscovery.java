package com.ordanexa.usbpm;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** One bounded, local-only mDNS scan, with serialized legacy NSD resolution. */
final class LocalDiscovery {
    static final String PAIR="_adb-tls-pairing._tcp.";
    static final String CONNECT="_adb-tls-connect._tcp.";
    private static boolean local(InetAddress a){
        if(a==null||a.isAnyLocalAddress()||a.isMulticastAddress())return false;
        if(a.isLoopbackAddress())return true;
        try{return NetworkInterface.getByInetAddress(a)!=null;}catch(SocketException e){return false;}
    }
    static int find(Context c,String type)throws Exception{
        if(!PAIR.equals(type)&&!CONNECT.equals(type))throw new IllegalArgumentException("Invalid discovery type");
        NsdManager nsd=(NsdManager)c.getSystemService(Context.NSD_SERVICE);
        if(nsd==null)throw new IllegalStateException("mDNS unavailable; use manual port");
        BlockingQueue<NsdServiceInfo> queue=new LinkedBlockingQueue<>();
        Set<String> seen=new HashSet<>();Set<Integer> ports=new HashSet<>();
        CountDownLatch stopped=new CountDownLatch(1);
        NsdManager.DiscoveryListener listener=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String t){}
            public void onDiscoveryStopped(String t){stopped.countDown();}
            public void onStartDiscoveryFailed(String t,int e){stopped.countDown();}
            public void onStopDiscoveryFailed(String t,int e){stopped.countDown();}
            public void onServiceFound(NsdServiceInfo info){
                synchronized(seen){if(seen.add(info.getServiceName())&&seen.size()<=32)queue.offer(info);}
            }
            public void onServiceLost(NsdServiceInfo info){}
        };
        boolean started=false;
        try{
            nsd.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,listener);started=true;
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(7);
            while(System.nanoTime()<deadline&&stopped.getCount()!=0){
                NsdServiceInfo info=queue.poll(350,TimeUnit.MILLISECONDS);
                if(info==null)continue;
                CompletableFuture<NsdServiceInfo> f=new CompletableFuture<>();
                nsd.resolveService(info,new NsdManager.ResolveListener(){
                    public void onResolveFailed(NsdServiceInfo i,int e){f.complete(null);}
                    public void onServiceResolved(NsdServiceInfo i){f.complete(i);}
                });
                NsdServiceInfo resolved;
                try{resolved=f.get(2,TimeUnit.SECONDS);}catch(TimeoutException e){break;}
                if(resolved!=null&&local(resolved.getHost())&&resolved.getPort()>0&&resolved.getPort()<=65535)
                    ports.add(resolved.getPort());
            }
        }finally{
            if(started){try{nsd.stopServiceDiscovery(listener);stopped.await(1,TimeUnit.SECONDS);}catch(Exception ignored){}}
        }
        if(ports.size()!=1)throw new IllegalStateException(ports.isEmpty()?"No local "+(PAIR.equals(type)?"pairing":"connection")+" port discovered. Check Wireless debugging, or enter the port manually.":"Multiple local ports discovered. Enter the displayed port manually.");
        return ports.iterator().next();
    }
}

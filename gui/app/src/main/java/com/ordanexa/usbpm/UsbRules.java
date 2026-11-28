package com.ordanexa.usbpm;

import android.content.*;
import android.content.pm.*;
import android.content.res.XmlResourceParser;
import android.hardware.usb.*;
import java.util.*;
import java.util.regex.*;
import org.xmlpull.v1.XmlPullParser;

final class UsbRules {
    static String id(UsbDevice d) { return String.format(Locale.ROOT,"%04x:%04x",d.getVendorId(),d.getProductId()); }
    static String key(UsbDevice d) { return id(d)+" "+d.getDeviceClass()+"/"+d.getDeviceSubclass()+"/"+d.getDeviceProtocol()+" "+String.valueOf(d.getManufacturerName())+" "+String.valueOf(d.getProductName()); }
    static String name(UsbDevice d) { return d.getProductName()==null?id(d):d.getProductName(); }
    static int number(XmlResourceParser p,String key) {
        String s=p.getAttributeValue(null,key);
        if(s==null) return -1;
        try { return s.startsWith("0x")||s.startsWith("0X")?Integer.parseInt(s.substring(2),16):Integer.parseInt(s); }
        catch(Exception e) { return Integer.MIN_VALUE; }
    }
    static boolean eq(int f,int x) { return f==-1||f==x; }
    static boolean cls(int c,int s,int p,int dc,int ds,int dp) { return eq(c,dc)&&eq(s,ds)&&eq(p,dp); }
    static boolean str(String f,String x) { return f==null||f.equals(x); }
    static Map<String,String> handlers(PackageManager pm,UsbDevice d) {
        Map<String,String> result=new TreeMap<>();
        for(ResolveInfo r:pm.queryIntentActivities(new Intent(UsbManager.ACTION_USB_DEVICE_ATTACHED),PackageManager.GET_META_DATA)) {
            String pkg=r.activityInfo.packageName;
            try(XmlResourceParser p=r.activityInfo.loadXmlMetaData(pm,UsbManager.ACTION_USB_DEVICE_ATTACHED)) {
                if(p==null) continue;
                while(p.next()!=XmlPullParser.END_DOCUMENT) {
                    if(p.getEventType()!=XmlPullParser.START_TAG||!p.getName().equals("usb-device")) continue;
                    int v=number(p,"vendor-id"),i=number(p,"product-id"),c=number(p,"class"),s=number(p,"subclass"),pr=number(p,"protocol");
                    if(!eq(v,d.getVendorId())||!eq(i,d.getProductId())||!str(p.getAttributeValue(null,"manufacturer-name"),d.getManufacturerName())||!str(p.getAttributeValue(null,"product-name"),d.getProductName())) continue;
                    if(p.getAttributeValue(null,"serial-number")!=null) { result.putIfAbsent(pkg,"USB filter: serial match unknown"); continue; }
                    boolean match=cls(c,s,pr,d.getDeviceClass(),d.getDeviceSubclass(),d.getDeviceProtocol());
                    for(int j=0;!match&&j<d.getInterfaceCount();j++) {
                        UsbInterface f=d.getInterface(j);
                        match=cls(c,s,pr,f.getInterfaceClass(),f.getInterfaceSubclass(),f.getInterfaceProtocol());
                    }
                    if(match) result.put(pkg,v!=-1&&i!=-1?"Exact USB VID/PID handler":"Class / wildcard USB handler");
                }
            } catch(Exception e) { result.putIfAbsent(pkg,"USB handler; filter unreadable"); }
        }
        return result;
    }
    // AOSP/Samsung text dump: extract balanced named blocks by indentation.
    static List<String> blocks(String text,String key) {
        List<String> out=new ArrayList<>();
        String[] lines=text.split("\\r?\\n");
        for(int i=0;i<lines.length;i++) {
            String trimmed=lines[i].trim();
            if(trimmed.equals(key+"={")) {
                int end=objectEnd(lines,i);
                if(end>=i) { out.add(join(lines,i,end));i=end; }
            } else if(trimmed.equals(key+"=[")) {
                int indent=lines[i].indexOf(key);
                for(int j=i+1;j<lines.length;j++) {
                    String line=lines[j].trim();
                    if(line.startsWith("]")&&lines[j].indexOf(']')==indent) { i=j;break; }
                    if(line.equals("{")||line.equals(key+"={")) {
                        int end=objectEnd(lines,j);
                        if(end<j)break;
                        out.add(join(lines,j,end));j=end;
                    }
                }
            }
        }
        return out;
    }
    private static int objectEnd(String[] lines,int start) {
        int indent=0;while(indent<lines[start].length()&&Character.isWhitespace(lines[start].charAt(indent)))indent++;
        for(int j=start+1;j<lines.length;j++)
            if((lines[j].trim().equals("}")||lines[j].trim().equals("},"))&&lines[j].indexOf('}')==indent)return j;
        return -1;
    }
    private static String join(String[] lines,int start,int end) {
        StringBuilder b=new StringBuilder();
        for(int i=start;i<=end;i++)b.append(lines[i]).append('\n');
        return b.toString();
    }
    static String field(String b,String key) {
        Matcher m=Pattern.compile("(?m)^\\s*"+Pattern.quote(key)+"=([^\\r\\n]+)$").matcher(b);
        return m.find()?m.group(1).trim():null;
    }
    static boolean match(String b,UsbDevice d) {
        return String.valueOf(d.getVendorId()).equals(field(b,"vendor_id"))&&String.valueOf(d.getProductId()).equals(field(b,"product_id"))&&
            String.valueOf(d.getDeviceClass()).equals(field(b,"class"))&&String.valueOf(d.getDeviceSubclass()).equals(field(b,"subclass"))&&
            String.valueOf(d.getDeviceProtocol()).equals(field(b,"protocol"))&&
            Objects.equals(String.valueOf(d.getManufacturerName()),field(b,"manufacturer_name"))&&Objects.equals(String.valueOf(d.getProductName()),field(b,"product_name"));
    }
    static Map<String,String> observed(String dump,UsbDevice d,List<ApplicationInfo> installed) {
        Map<String,String> out=new HashMap<>();
        Map<Integer,List<String>> uids=new HashMap<>();
        for(ApplicationInfo app:installed) uids.computeIfAbsent(app.uid,k->new ArrayList<>()).add(app.packageName);
        for(String profile:blocks(dump,"user_permissions")) {
            if(!"0".equals(field(profile,"user_id"))) continue;
            for(String b:blocks(profile,"device_persistent_permissions")) if(match(b,d)) {
                boolean serialKnown="null".equals(field(b,"serial_number"));
                for(String u:blocks(b,"uid_permission")) {
                    try {
                        int uid=Integer.parseInt(field(u,"uid"));
                        String grant=field(u,"is_granted");
                        if(!"true".equals(grant)&&!"false".equals(grant)) continue;
                        for(String pkg:uids.getOrDefault(uid,Collections.emptyList())) append(out,pkg,(serialKnown?"Persistent "+("true".equals(grant)?"allow":"deny"):"Possible persistent rule (serial not verified)"));
                    } catch(Exception ignored) {}
                }
            }
            for(String b:blocks(profile,"device_permissions")) if(d.getDeviceName().equals(field(b,"device_name"))) {
                Matcher m=Pattern.compile("(?m)^\\s*uids=(\\d+)\\s*$").matcher(b);
                while(m.find()) for(String pkg:uids.getOrDefault(Integer.parseInt(m.group(1)),Collections.emptyList())) append(out,pkg,"Current attach grant");
            }
        }
        for(String b:blocks(dump,"device_preferences")) if(match(b,d)) {
            for(String u:blocks(b,"user_package")) {
                String pkg=field(u,"package_name");
                if(pkg!=null&&"0".equals(field(u,"user_id"))) append(out,pkg,"Default handler (matching filter; serial not verified)");
            }
        }
        // Some firmware does not expose denied handler preferences in dumpsys.
        for(String kind:new String[]{"device_preference_denied","device_preferences_denied","device_preference_denied_list"}) {
            for(String b:blocks(dump,kind)) if(match(b,d)) {
                for(String u:blocks(b,"user_package")) {
                    String pkg=field(u,"package_name");
                    if(pkg!=null&&"0".equals(field(u,"user_id"))) append(out,pkg,"Handler exclusion observed (serial not verified)");
                }
            }
        }
        return out;
    }
    static void append(Map<String,String> map,String pkg,String value) { map.merge(pkg,value,(a,b)->a+" · "+b); }
}

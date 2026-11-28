package com.ordanexa.usbpm;

import android.content.Context;
import android.os.Build;
import android.util.Base64;
import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.Certificate;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;
import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbStream;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** Only loopback, ephemeral key, fixed validated operations; no user shell. */
final class LocalAdb extends AbsAdbConnectionManager {
    // LibADB caches its TLS context process-wide. Keep its key consistent until process exit.
    private static LocalAdb instance;
    static synchronized LocalAdb get(Context context) throws Exception {
        if(instance==null) instance=new LocalAdb(context);
        return instance;
    }
    private final PrivateKey key;
    private final Certificate cert;
    private String dir;
    private final Context ctx;
    private LocalAdb(Context context) throws Exception {
        ctx = context.getApplicationContext();
        setApi(Build.VERSION.SDK_INT);
        setTimeout(15, TimeUnit.SECONDS);
        setThrowOnUnauthorised(true);
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        key = pair.getPrivate();
        X500Name name = new X500Name("CN=USB Permission Manager");
        long now = System.currentTimeMillis();
        cert = new JcaX509CertificateConverter().getCertificate(
            new JcaX509v3CertificateBuilder(name, new BigInteger(128, new SecureRandom()).abs().add(BigInteger.ONE),
            new Date(now-60000), new Date(now+86400000L), name, pair.getPublic())
            .build(new JcaContentSignerBuilder("SHA256withRSA").build(key)));
    }
    @Override protected PrivateKey getPrivateKey() { return key; }
    @Override protected Certificate getCertificate() { return cert; }
    @Override protected String getDeviceName() { return "USB Permission Manager"; }

    void pairLocal(int port, String code) throws Exception {
        if (isConnected()) throw new IllegalStateException("Disconnect first");
        port(port);
        if (!code.matches("[0-9]{6}")) throw new IllegalArgumentException("Six-digit pairing code required");
        if (!pair("127.0.0.1", port, code)) throw new IOException("Pairing rejected");
    }
    void connectLocal(int port) throws Exception {
        if (isConnected()) throw new IllegalStateException("Disconnect first");
        port(port);
        if (!connect("127.0.0.1", port) && !isConnected()) throw new IOException("Connection refused");
        if (!shell("id -u").trim().equals("2000")) throw new SecurityException("Not an authorized shell");
        if (!shell("dumpsys package com.android.shell | grep MANAGE_USB").contains("android.permission.MANAGE_USB: granted=true"))
            throw new SecurityException("Shell MANAGE_USB not granted");
        install();
    }
    private static void port(int n) { if (n<1 || n>65535) throw new IllegalArgumentException("Invalid port"); }
    private static byte[] bytes(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[4096]; int n;
        while ((n=in.read(b))!=-1) {
            if (n==0) continue;
            if (out.size()+n>limit) throw new IOException("Response too large");
            out.write(b,0,n);
        }
        return out.toByteArray();
    }
    private String shell(String command) throws Exception {
        String marker="__USBPM_"+UUID.randomUUID().toString().replace("-","")+"_";
        String suffix="; r=$?; printf '\\n"+marker+"%s\\n' \"$r\"";
        try (AdbStream stream=openStream("shell:"+command+suffix)) {
            // Some adbd builds close their stream immediately after sending the status.
            ByteArrayOutputStream result=new ByteArrayOutputStream();
            InputStream in=stream.openInputStream(); byte[] buf=new byte[4096];
            while (true) {
                int n;
                try { n=in.read(buf); } catch (IOException e) {
                    if (result.toString("UTF-8").contains(marker)) break;
                    throw e;
                }
                if (n<0) break;
                if (n==0) continue;
                if (result.size()+n>4000000) throw new IOException("Shell response too large");
                result.write(buf,0,n);
                String tail=result.toString("UTF-8");
                if (Pattern.compile(Pattern.quote(marker)+"[0-9]+\\r?\\n").matcher(tail).find()) break;
            }
            String response=result.toString("UTF-8");
            Matcher m=Pattern.compile(Pattern.quote(marker)+"([0-9]+)\\r?\\n").matcher(response);
            if (!m.find()) throw new IOException("No command completion marker");
            String body=response.substring(0,m.start()).trim();
            if (!m.group(1).equals("0")) throw new IOException("Command failed ("+m.group(1)+"): "+body);
            return body;
        }
    }
    private void install() throws Exception {
        byte[] dex;
        try (InputStream in=ctx.getAssets().open("helper.dex")) { dex=bytes(in,1000000); }
        dir=shell("umask 077; mktemp -d /data/local/tmp/usbpm.XXXXXXXX").trim();
        if (!dir.matches("/data/local/tmp/usbpm\\.[A-Za-z0-9]+")) { dir=null; throw new IOException("Unexpected helper directory"); }
        String b64=Base64.encodeToString(dex,Base64.NO_WRAP);
        for (int pos=0;pos<b64.length();pos+=512) {
            shell("printf '%s' '"+b64.substring(pos,Math.min(pos+512,b64.length()))+"' >> "+dir+"/helper.b64");
        }
        shell("base64 -d "+dir+"/helper.b64 > "+dir+"/helper.dex && chmod 400 "+dir+"/helper.dex && rm "+dir+"/helper.b64");
        StringBuilder hex=new StringBuilder();
        for (byte b:MessageDigest.getInstance("SHA-256").digest(dex)) hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if (!shell("sha256sum "+dir+"/helper.dex").startsWith(hex+" ")) throw new SecurityException("DEX checksum mismatch");
    }
    String snapshot() throws Exception { return shell("dumpsys usb"); }
    String apply(String action,String vidpid,String pkg,int expectedUid) throws Exception {
        if (dir==null || !isConnected()) throw new IllegalStateException("Connect first");
        if (!action.matches("grant|deny|block-launch|unblock-launch") || !vidpid.matches("[0-9a-f]{4}:[0-9a-f]{4}") ||
                !pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+") || expectedUid<10000 || expectedUid>=100000)
            throw new IllegalArgumentException("Invalid target");
        String installed=shell("pm list packages --user 0 -U");
        String expected="package:"+pkg+" uid:"+expectedUid;
        int same=0; boolean exact=false;
        for (String line:installed.split("\\r?\\n")) {
            String l=line.trim();
            if (l.equals(expected)) exact=true;
            if (l.endsWith(" uid:"+expectedUid)) same++;
        }
        if (!exact || same!=1) throw new SecurityException("Package changed or shared UID: no modification");
        return shell("CLASSPATH="+dir+"/helper.dex app_process /system/bin com.ordanexa.tools.UsbPermissionHelper "+action+" "+vidpid+" "+pkg);
    }
    void finishSession() {
        try { if (dir!=null && isConnected()) shell("rm -r "+dir); } catch(Exception ignored) {}
        dir=null;
        try { disconnect(); } catch(Exception ignored) {}
    }
}

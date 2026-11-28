package com.ordanexa.usbpm;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/** Private ADB identity encrypted at rest with a non-exportable Android Keystore AES key. */
final class AdbIdentity {
    private static final String ALIAS="usbpm.adb.identity.v1";
    final PrivateKey key;
    final Certificate cert;
    private AdbIdentity(PrivateKey key,Certificate cert){this.key=key;this.cert=cert;}
    private static AtomicFile file(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"adb-identity.v1"));}
    private static SecretKey wrappingKey(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        Key k=ks.getKey(ALIAS,null);
        if(k instanceof SecretKey)return (SecretKey)k;
        if(!create)throw new GeneralSecurityException("Stored ADB key unavailable. Forget the pairing in Settings, then clear app data and pair again.");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return g.generateKey();
    }
    static AdbIdentity loadOrCreate(Context c)throws Exception{
        AtomicFile f=file(c);
        if(f.getBaseFile().exists()){
            try{
                byte[] raw=f.readFully();
                if(raw.length<29||raw.length>32768||raw[0]!=1)throw new IOException("Invalid identity format");
                byte[] iv=java.util.Arrays.copyOfRange(raw,1,13);
                Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE,wrappingKey(false),new GCMParameterSpec(128,iv));
                byte[] plain=cipher.doFinal(raw,13,raw.length-13);
                try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(plain))){
                    int n=in.readInt();if(n<1||n>16384)throw new IOException("Invalid key length");
                    byte[] pk=new byte[n];in.readFully(pk);
                    int m=in.readInt();if(m<1||m>16384)throw new IOException("Invalid certificate length");
                    byte[] crt=new byte[m];in.readFully(crt);
                    if(in.available()!=0)throw new IOException("Unexpected trailing data");
                    try{
                        return new AdbIdentity(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pk)),
                            CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(crt)));
                    }finally{java.util.Arrays.fill(pk,(byte)0);}
                }finally{java.util.Arrays.fill(plain,(byte)0);}
            }catch(Exception e){throw new GeneralSecurityException("Cannot open saved ADB identity. Forget the pairing in Android Settings, then clear app data and pair again.",e);}
        }
        KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");gen.initialize(2048);
        KeyPair pair=gen.generateKeyPair();
        X500Name name=new X500Name("CN=USB Permission Manager");
        long now=System.currentTimeMillis();
        Certificate cert=new JcaX509CertificateConverter().getCertificate(
            new JcaX509v3CertificateBuilder(name,new BigInteger(128,new SecureRandom()).abs().add(BigInteger.ONE),
                new Date(now-60000),new Date(now+3650L*86400000L),name,pair.getPublic())
                .build(new JcaContentSignerBuilder("SHA256withRSA").build(pair.getPrivate())));
        byte[] pk=pair.getPrivate().getEncoded(),crt=cert.getEncoded();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(bytes)){out.writeInt(pk.length);out.write(pk);out.writeInt(crt.length);out.write(crt);}
        byte[] plain=bytes.toByteArray();
        try{
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,wrappingKey(true));
            byte[] iv=cipher.getIV();if(iv.length!=12)throw new GeneralSecurityException("Unexpected GCM IV");
            byte[] encrypted=cipher.doFinal(plain);
            FileOutputStream os=f.startWrite();
            try{os.write(1);os.write(iv);os.write(encrypted);f.finishWrite(os);}
            catch(Exception e){f.failWrite(os);throw e;}
        }finally{java.util.Arrays.fill(pk,(byte)0);java.util.Arrays.fill(plain,(byte)0);}
        return new AdbIdentity(pair.getPrivate(),cert);
    }
}

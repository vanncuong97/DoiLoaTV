package vn.cuong.doiloa;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAKeyGenParameterSpec;
import java.util.Locale;

// Never export the private key. Only the public fingerprint is displayed.
final class LocalIdentity {
    private static final String ALIAS = "vn.cuong.doiloa.local.v1";
    private static final String PROVIDER = "AndroidKeyStore";
    private static final byte[] SHA1_INFO = {
        0x30,0x21,0x30,0x09,0x06,0x05,0x2b,0x0e,0x03,0x02,0x1a,0x05,0x00,0x04,0x14
    };
    private final RSAPublicKey pub;
    private final PrivateKey signing;
    private final byte[] binary;

    static synchronized LocalIdentity get(boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance(PROVIDER);
        store.load(null);
        if (!store.containsAlias(ALIAS)) {
            if (!create) return null;
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA", PROVIDER);
            generator.initialize(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(new RSAKeyGenParameterSpec(2048, RSAKeyGenParameterSpec.F4))
                .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .build());
            generator.generateKeyPair();
        }
        return new LocalIdentity(store);
    }

    static synchronized void forget() throws Exception {
        KeyStore store = KeyStore.getInstance(PROVIDER);
        store.load(null);
        store.deleteEntry(ALIAS);
    }

    private LocalIdentity(KeyStore store) throws Exception {
        pub = (RSAPublicKey)store.getCertificate(ALIAS).getPublicKey();
        signing = (PrivateKey)store.getKey(ALIAS, null);
        BigInteger n = pub.getModulus();
        if (n.bitLength()!=2048 || !pub.getPublicExponent().equals(RSAKeyGenParameterSpec.F4))
            throw new IllegalArgumentException("Expected ADB RSA2048");
        ByteBuffer buf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(64);
        buf.putInt(n.modInverse(BigInteger.ONE.shiftLeft(32)).negate().intValue());
        writeLittle(buf,n);
        writeLittle(buf,BigInteger.ONE.shiftLeft(4096).mod(n));
        buf.putInt(65537);
        binary = buf.array();
    }
    private static void writeLittle(ByteBuffer buf, BigInteger value) {
        byte[] bytes = value.toByteArray();
        for (int i=0; i<256; i++) buf.put(i<bytes.length ? bytes[bytes.length-1-i] : (byte)0);
    }
    String fingerprint() throws Exception {
        // MD5 here is solely the format of Android's confirmation dialog.
        byte[] hashed = MessageDigest.getInstance("MD5").digest(binary);
        StringBuilder out = new StringBuilder();
        for (byte b: hashed) {
            if (out.length()!=0) out.append(':');
            out.append(String.format(Locale.ROOT,"%02X",b&255));
        }
        return out.toString();
    }
    byte[] publicMessage() {
        return (Base64.encodeToString(binary,Base64.NO_WRAP)+" DoiLoa@localhost\0")
            .getBytes(StandardCharsets.US_ASCII);
    }
    byte[] sign(byte[] token) throws Exception {
        if (token.length != 20) throw new IllegalArgumentException("Invalid token");
        Signature sig = Signature.getInstance("NONEwithRSA");
        sig.initSign(signing);
        sig.update(SHA1_INFO);
        sig.update(token);
        return sig.sign();
    }
    void check() throws Exception {
        byte[] message = "DoiLoa-local-signature-test".getBytes(StandardCharsets.US_ASCII);
        byte[] signature = sign(MessageDigest.getInstance("SHA-1").digest(message));
        Signature verifier = Signature.getInstance("SHA1withRSA");
        verifier.initVerify(pub);
        verifier.update(message);
        if (!verifier.verify(signature)) throw new IllegalStateException("Key self-test failed");
    }
}

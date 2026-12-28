package exile;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.US_ASCII;

final class CheckUpdate {
    private static String hash(byte[] input) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
    }
    private static byte[] sign(KeyPair pair,int version,byte[] jar,byte[] zip) throws Exception {
        String msg="Exilecraft/1 "+version+" "+hash(jar)+" "+hash(zip);
        var signer=Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(msg.getBytes(US_ASCII));
        return (msg+" "+Base64.getEncoder().encodeToString(signer.sign())).getBytes(US_ASCII);
    }
    private static void reject(Path root, PublicKey key, byte[] meta, byte[] body) throws Exception {
        try {
            SelfUpdate.refresh(root,key,100,id->id.equals("latest")?meta:body);
            throw new AssertionError("Accepted invalid update");
        } catch (IOException | GeneralSecurityException expected) { }
    }
    static void run(Path root) throws Exception {
        var gen=KeyPairGenerator.getInstance("Ed25519");
        var keys=gen.generateKeyPair();
        var pub=keys.getPublic();
        byte[] jar="new launcher".getBytes(US_ASCII);
        var bytes=new ByteArrayOutputStream();
        try (var z=new ZipOutputStream(bytes)) {
            z.putNextEntry(new ZipEntry("Exilecraft/Exilecraft.jar"));
            z.write(jar);
        }
        var archive=bytes.toByteArray();
        var meta=sign(keys,101,jar,archive);
        SelfUpdate.refresh(root,pub,100,id->id.equals("latest")?meta:archive);
        var local=SelfUpdate.installed(root,pub,100);
        assert local.size()==1 && local.getFirst().number()==101;
        SelfUpdate.refresh(root,pub,101,id->{
            if (!id.equals("latest")) throw new AssertionError("Downloaded unchanged JAR");
            return meta;
        });
        SelfUpdate.refresh(root,pub,101,id->{
            if (!id.equals("latest")) throw new AssertionError("Accepted downgrade");
            return sign(keys,99,jar,archive);
        });
        reject(root,pub,sign(gen.generateKeyPair(),102,jar,archive),archive);
        reject(root,pub,sign(keys,102,jar,archive),jar);
        reject(root,pub,sign(keys,102,new byte[9],archive),archive);
        assert SelfUpdate.installed(root,pub,100).equals(local);
        SelfUpdate.refresh(root,pub,101,id->id.equals("latest")?sign(keys,102,jar,archive):archive);
        var newest=SelfUpdate.installed(root,pub,100).getFirst();
        Files.writeString(SelfUpdate.binary(root,newest),"tampered");
        assert SelfUpdate.installed(root,pub,100).equals(local);
        System.out.println("PASS signed update, unchanged, downgrade, wrong key, corrupt ZIP and JAR, damaged cache recovery");
    }
}

package exile;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** The original JAR remains the bootstrap and offline fallback, including on Windows. */
final class SelfUpdate {
    static final int LIMIT=8<<20;
    static final String CHILD="exile.launched";
    static String status="Automatic updates";
    private static final Path HOME=Target.HOME.resolve(".exilecraft/launcher");
    record Version(int number,String jar,String archive,String signed) {}
    interface Source { byte[] get(String name) throws Exception; }

    static PublicKey pinned() throws Exception {
        try(var in=SelfUpdate.class.getResourceAsStream("/update.pub")) {
            var der=Base64.getMimeDecoder().decode(in.readAllBytes());
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der));
        }
    }
    static Version verify(String text,PublicKey key) throws Exception {
        String[] fields=text.split(" ",-1);
        if (fields.length!=5 || !fields[0].equals("Exilecraft/1") ||
                !fields[1].matches("[1-9][0-9]{0,9}") || !fields[2].matches("[0-9a-f]{64}") ||
                !fields[3].matches("[0-9a-f]{64}")) throw new IOException("Invalid launcher release");
        Signature verifier=Signature.getInstance("Ed25519");
        verifier.initVerify(key);
        verifier.update(text.substring(0,text.lastIndexOf(' ')).getBytes(StandardCharsets.US_ASCII));
        if (!verifier.verify(Base64.getDecoder().decode(fields[4]))) throw new SignatureException("Unsigned release");
        return new Version(Integer.parseInt(fields[1]),fields[2],fields[3],text);
    }
    private static String hash(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    static Path binary(Path root,Version v) { return root.resolve(v.number()+"-"+v.jar()+".jar"); }
    static Path record(Path root,Version v) { return root.resolve(v.number()+".sig"); }

    static List<Version> installed(Path root, PublicKey key,int base) throws IOException {
        List<Version> found=new ArrayList<>();
        try (DirectoryStream<Path> files=Files.newDirectoryStream(root,"*.sig")) {
            for (var path:files) try {
                if (!Files.isRegularFile(path,NOFOLLOW_LINKS) || Files.size(path)>512) continue;
                Version v=verify(Files.readString(path),key);
                Path jar=binary(root,v);
                if (path.equals(record(root,v)) && v.number()>base && Files.isRegularFile(jar,NOFOLLOW_LINKS)
                        && Files.size(jar)<=LIMIT && Release.sha(jar,"SHA-256").equals(v.jar())) found.add(v);
            } catch (Exception invalid) { /* An incomplete or damaged cache is never executed. */ }
        }
        found.sort(Comparator.comparingInt(Version::number).reversed());
        return found;
    }
    static void atomic(Path root,Path output,byte[] data) throws IOException {
        var temp=Files.createTempFile(root,"new-",".part");
        try {
            Files.write(temp,data);
            Files.move(temp,output,ATOMIC_MOVE,REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
    static void refresh(Path root, PublicKey key, int current, Source source) throws Exception {
        byte[] head=source.get("latest");
        if (head.length>512) throw new IOException("Oversized launcher entry");
        Version v=verify(new String(head,StandardCharsets.US_ASCII),key);
        if (v.number()<=current || Files.exists(root.resolve(v.jar()+".failed"))) return;
        byte[] archive=source.get(v.archive());
        if (archive.length>LIMIT || !hash(archive).equals(v.archive())) throw new IOException("Damaged launcher archive");
        try (var z=new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry e; (e=z.getNextEntry())!=null;) {
                byte[] data=z.readNBytes(LIMIT+1);
                if (data.length>LIMIT) throw new IOException("Oversized launcher");
                if (!"Exilecraft/Exilecraft.jar".equals(e.getName())) continue;
                if (!hash(data).equals(v.jar())) throw new IOException("Launcher checksum mismatch");
                atomic(root,binary(root,v),data);
                atomic(root,record(root,v),head);
                return;
            }
        }
        throw new IOException("Launcher missing from release");
    }

    static boolean start(Delivery source,String[] args) {
        if (source==null || System.getProperty(CHILD)!=null) return false;
        try {
            var key=pinned();
            int base=Changes.data.build();
            Files.createDirectories(HOME);
            if (Files.isSymbolicLink(HOME)) return false;
            try (var channel=FileChannel.open(HOME.resolve("update.lock"),StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,NOFOLLOW_LINKS); var lock=channel.tryLock()) {
                if (lock==null) return false;
                var local=installed(HOME,key,base);
                int current=local.isEmpty()?base:local.getFirst().number();
                try {
                    refresh(HOME,key,current,id->{
                        var job=new FutureTask<>(()->source.updateBytes(id));
                        Thread.startVirtualThread(job);
                        try { return job.get(id.equals("latest") ? 5 : 50,TimeUnit.SECONDS); }
                        finally { job.cancel(true); }
                    });
                    status="Launcher up to date";
                } catch (Exception unavailable) {
                    status="Update unavailable · using verified copy";
                }
                var versions=installed(HOME,key,base);
                versions.removeIf(v->Files.exists(HOME.resolve(v.jar()+".failed")));
                for (int i=2;i<versions.size();i++) {
                    Version old=versions.get(i);
                    try {
                        Files.deleteIfExists(binary(HOME,old));
                        Files.deleteIfExists(record(HOME,old));
                    } catch (IOException inUse) { /* Retry next startup. */ }
                }
                for (Version v:versions.stream().limit(2).toList()) {
                    if (launch(binary(HOME,v),args)) return true;
                    atomic(HOME,HOME.resolve(v.jar()+".failed"),new byte[0]);
                    status="Recovered previous launcher";
                }
            }
        } catch (Exception unavailable) { status="Using bundled launcher"; }
        return false;
    }

    static void ready() {
        String name=System.getProperty(CHILD,"");
        if (name.matches("[a-zA-Z0-9-]+")) try {
            Files.createFile(HOME.resolve(name+".ready"));
        } catch (IOException ignored) { /* The parent also checks process state. */ }
    }

    // A signed self-update starts a separate JVM. Forward only the two bounded lab choices.
    static List<String> labOptions(String heap, String tracking) {
        var lab=new ArrayList<String>();
        if ("3840".equals(heap) || "3584".equals(heap)) lab.add("-Dexilecraft.trialHeapMiB="+heap);
        if ("summary".equals(tracking)) lab.add("-Dexilecraft.benchmarkNmt=summary");
        return lab;
    }

    private static boolean launch(Path jar,String[] args) throws Exception {
        String ticket=UUID.randomUUID().toString();
        Path java=Path.of(System.getProperty("java.home"),"bin",Target.WIN ? "javaw.exe" : "java");
        var command=new ArrayList<>(List.of(java.toString(),"-D"+CHILD+"="+ticket,
                "-Duser.home="+Target.HOME,"-Dexile.status="+status));
        command.addAll(labOptions(System.getProperty("exilecraft.trialHeapMiB"),System.getProperty("exilecraft.benchmarkNmt")));
        Collections.addAll(command,"-jar",jar.toString());
        Collections.addAll(command,args);
        Process child=new ProcessBuilder(command).inheritIO().start();
        if (args.length>0 && args[0].startsWith("--")) {
            int code=child.waitFor();
            if (code==0) return true;
            if (args[0].equals("--version")) return false;
            System.exit(code);
        }
        var signal=HOME.resolve(ticket+".ready");
        for (int n=0;n<200;n++) {
            if (Files.deleteIfExists(signal)) return true;
            if (child.waitFor(100,TimeUnit.MILLISECONDS))
                return Files.deleteIfExists(signal) || child.exitValue()==0;
        }
        return true; // Slow launch, never duplicate a live window.
    }
}

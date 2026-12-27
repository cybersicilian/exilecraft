package exile;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import static exile.Release.*;

/** Auth is bound to a local origin, never to a URL supplied by a release or a dependency. */
final class Delivery {
    static final List<String> CHANNELS = List.of("stable","beta","nightly");
    static final String INDEX = ".content.json";
    long receivedBytes;
    int receivedFiles;
    private final URI origin;
    final Microsoft login;
    private final String readKey;
    final String initialChannel;

    static Delivery bundled() throws IOException {
        var in=Delivery.class.getResourceAsStream("/launcher-access.json");
        return in==null ? null : new Delivery(parse(in,4096),true);
    }

    boolean shared() { return readKey!=null; }
    boolean ready() { return shared() || login.signedIn(); }
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    Delivery(Path settings) throws IOException {
        this(parse(Files.newInputStream(settings),4096),false);
    }

    private Delivery(JsonObject data, boolean embedded) throws IOException {
        origin = URI.create(data.get("endpoint").getAsString());

        if (!"https".equals(origin.getScheme()) || origin.getHost()==null || origin.getUserInfo()!=null ||
                origin.getRawQuery()!=null || origin.getRawFragment()!=null ||
                !Set.of("","/").contains(origin.getPath()))
            throw new IOException("Check the private HTTPS endpoint in delivery.json");
        if (embedded) {
            initialChannel=data.get("channel").getAsString();
            readKey=data.get("read").getAsString();
            if (!"launcher".equals(data.get("mode").getAsString()) || !CHANNELS.contains(initialChannel)
                    || !readKey.matches("[a-zA-Z0-9_-]{64}"))
                throw new IOException("Invalid launcher package. Get a fresh copy.");
            login=null;
        } else {
            initialChannel="stable";
            readKey=null;
            login=new Microsoft(client, origin, data);
        }
    }

    byte[] updateBytes(String id) throws Exception {
        if (!shared() || !(id.equals("latest") || id.matches("[0-9a-f]{64}"))) throw new IOException("Update unavailable");
        boolean head=id.equals("latest");
        var request=HttpRequest.newBuilder(origin.resolve("/v1/updates/"+id))
                .header("Authorization","Bearer "+readKey)
                .timeout(Duration.ofSeconds(head ? 4 : 45)).build();
        var result=client.send(request,HttpResponse.BodyHandlers.ofInputStream());
        try (var stream=result.body()) {
            if (result.statusCode()!=200) throw new IOException("Update unavailable");
            return stream.readNBytes(head ? 513 : SelfUpdate.LIMIT+1);
        }
    }

    private InputStream request(String path, List<String> hashes) throws IOException {
        var req = HttpRequest.newBuilder(origin.resolve("/v1/" + path)).timeout(Duration.ofMinutes(2))
                .header("Authorization","Bearer " + (shared() ? readKey : login.token())).header("User-Agent","Exilecraft/2");
        if (hashes != null) req.POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(hashes)));
        try {
            var result = client.send(req.build(),HttpResponse.BodyHandlers.ofInputStream());
            if (result.statusCode()==200) return result.body();
            result.body().close();
            if (result.statusCode()==401 || result.statusCode()==403) {
                if (shared()) throw new IOException("This launcher has been retired. Get a new copy from the group.");
                login.clear();
            }
            if (result.statusCode()==404 && path.startsWith("channels/"))
                throw new IOException("No build on this channel yet. Choose another release channel.");
            throw new IOException("Private delivery HTTP " + result.statusCode() + " for " + path);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Transfer interrupted");
        }
    }

    private static String hash(String h) throws IOException {
        if (!h.matches("[a-f0-9]{64}")) throw new IOException("Invalid SHA-256");
        return h;
    }
    Release check(String channel) throws IOException {
        if (!CHANNELS.contains(channel)) throw new IOException("Unknown channel");
        var pointer = parse(request("channels/" + channel,null),4096);
        String id = hash(pointer.get("manifest").getAsString());
        if (pointer.has("versionId") || Changes.packVersion(id)!=null)
            return new Release(version(pointer,id),origin,id,this);
        // A previous Worker can serve new manifests but omits the version from its pointer.
        Path temp = Files.createTempDirectory("exile-version-");
        try {
            var data = manifest(id,temp);
            return new Release(version(data,id),origin,id,this);
        } finally { Instances.cleanup(temp); }
    }

    private JsonObject manifest(String id, Path stage) throws IOException {
        Path file = stage.resolve(INDEX);
        write(request("manifests/" + hash(id),null),file,16*MIB);
        if (!sha(file,"SHA-256").equals(id)) throw new IOException("Manifest checksum mismatch");
        var json = parse(Files.newInputStream(file),16<<20);
        if (json.get("schema").getAsInt()!=1) throw new IOException("Unsupported release format");
        var deps = json.getAsJsonObject("dependencies");
        if (!Target.MC.equals(deps.get("minecraft").getAsString()) || !Target.NEO.equals(deps.get("neoforge").getAsString()))
            throw new IOException("This release needs a newer launcher");
        return json;
    }

    // Reuse by digest even if an override moved between versions.
    private Map<String,Path> prior(List<Path> games) {
        var byHash = new HashMap<String,Path>();
        for (Path game : games) {
            Path root = game.getParent();
            if (root==null || !Files.isRegularFile(root.resolve(Instances.RECEIPT))) continue;
            try {
                Path file = root.resolve(INDEX);
                if (!Files.isRegularFile(file) || !root.getFileName().toString().equals("Exilecraft-"+sha(file,"SHA-256").substring(0,12))) continue;
                for (var item : parse(Files.newInputStream(file),16<<20).getAsJsonArray("overrides")) {
                    var row = item.getAsJsonArray();
                    Path src = game.resolve(row.get(0).getAsString()).normalize();
                    if (src.startsWith(game)) byHash.putIfAbsent(row.get(1).getAsString(),src);
                }
            } catch (IOException | RuntimeException ignored) { /* A cache miss falls back to the network. */ }
        }
        return byHash;
    }

    void install(Release r, Pack pack, Path next) throws IOException {
        var json = manifest(r.sha256(),next);
        if (!r.title().equals(version(json,r.sha256()))) throw new IOException("Modpack version mismatch");
        var list = json.getAsJsonArray("overrides");
        var known = prior(pack.reuse);
        var pending = new LinkedHashMap<String,List<Path>>();
        var sizes = new HashMap<String,Long>();
        var names = new HashSet<Path>();
        int n=0;
        for (var item:list) {
            var row = item.getAsJsonArray();
            String path = row.get(0).getAsString(), digest = hash(row.get(1).getAsString());
            long size = row.get(2).getAsLong();
            Path dest = pack.output(path,size);
            if (!names.add(dest) || (sizes.putIfAbsent(digest,size)!=null && sizes.get(digest)!=size))
                throw new IOException("Conflicting entries in release");
            if (++n%200==0) pack.status.accept("Verifying local files   " + n + " / " + list.size());
            if (pack.reuse(dest,digest,size,"SHA-256",known.get(digest))) continue;
            pending.computeIfAbsent(digest, k -> new ArrayList<>()).add(dest);
        }
        pack.dependencies(json);
        var batch = new ArrayList<String>();
        var groups = new ArrayDeque<List<String>>();
        for (String h : pending.keySet()) {
            if (sizes.get(h)>65536) groups.add(List.of(h));
            else {
                batch.add(h);
                if (batch.size()==32) {
                    groups.add(List.copyOf(batch));
                    batch.clear();
                }
            }
        }
        if (!batch.isEmpty()) groups.add(List.copyOf(batch));
        // Bound outstanding requests. Join every writer before the staging directory can be removed.
        try (var pool = Executors.newFixedThreadPool(6)) {
            var done = new ExecutorCompletionService<Integer>(pool);
            int active=0, completed=0;
            try {
                while (active>0 || !groups.isEmpty()) {
                    while (active<6 && !groups.isEmpty()) {
                        var group=groups.remove();
                        done.submit(() -> {
                            fetch(pack,group,pending,sizes,sizes.get(group.getFirst())<=65536);
                            return group.size();
                        });
                        active++;
                    }
                    completed+=done.take().get();
                    active--;
                    pack.status.accept("Receiving changed files   " + completed + " / " + pending.size());
                }
            } catch (ExecutionException e) {
                pool.shutdownNow();
                if (e.getCause() instanceof IOException cause) throw cause;
                throw new IOException("Download failed",e.getCause());
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
                throw new InterruptedIOException("Transfer interrupted");
            }
        }
        if (!Files.isRegularFile(next.resolve(".minecraft/mods/exile_core.jar")))
            throw new IOException("Incomplete client release");
    }

    private void fetch(Pack pack, List<String> group, Map<String,List<Path>> paths,
                       Map<String,Long> sizes, boolean small) throws IOException {
        try (var in = small ? request("batch",group) : request("files/"+group.getFirst(),null)) {
            for (String h : group) {
                var copies = paths.get(h);
                Path dest = copies.getFirst();
                long size = sizes.get(h);
                if (small) write(new ByteArrayInputStream(in.readNBytes((int)size)),dest,size);
                else write(in,dest,size);
                if (Files.size(dest)!=size || !sha(dest,"SHA-256").equals(h))
                    throw new IOException("Verification failed for " + dest.getFileName());
                synchronized (this) {
                    pack.cache(dest,h);
                    receivedBytes += size;
                    receivedFiles++;
                }
                for (int i=1; i<copies.size(); i++) Files.copy(dest,copies.get(i));
            }
            if (small && in.read()!=-1) throw new IOException("Unexpected data in file batch");
        }
    }
}

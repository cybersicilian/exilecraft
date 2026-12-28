package exile;

import com.google.gson.*;
import java.awt.Component;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.swing.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** A local operator supplies the destination independently of the release channel.
 * No free-form log messages, crash dumps, exception messages or process arguments go on the wire. */
final class Reports {
    private static final int LIMIT = 256 * 1024;
    private static final Pattern FAILURE = Pattern.compile(
            "^(?:Caused by: )?((?:[a-zA-Z_$][a-zA-Z0-9_$]*\\.){1,14}[A-Za-z0-9_$]+(?:Exception|Error))(?::|$)");
    private static final Pattern FRAME = Pattern.compile(
            "^at (?:[A-Za-z0-9_@./$+~-]+/)?((?:[A-Za-z_$][A-Za-z0-9_$]*\\.){2,20}[A-Za-z0-9_$]+)\\([A-Za-z0-9_$]+\\.java:(\\d{1,6})\\)");
    private final Path base, queue, off;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("exile-diagnostics").factory());
    private final Map<Path,Long> checked = new HashMap<>();
    private volatile List<Instances.Installed> clients = List.of();
    private volatile boolean enabled;
    private URI endpoint;
    private String token;
    private HttpClient client;
    private Consumer<String> indicator = text -> {};

    Reports(Path base) {
        this.base = base;
        off = base.resolve("reports-off");
        queue = base.resolve("outbox");
        Path config = base.resolve("diagnostics.json");
        if (!Files.isRegularFile(config, NOFOLLOW_LINKS)) return;
        try {
            var settings = Release.parse(Files.newInputStream(config), 4096);
            URI uri = URI.create(settings.get("endpoint").getAsString());
            String key = settings.get("token").getAsString();
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null || !"/v1/reports".equals(uri.getPath())
                    || !key.matches("[A-Za-z0-9_-]{32,128}")) return;
            client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                    .followRedirects(HttpClient.Redirect.NEVER).version(HttpClient.Version.HTTP_1_1).build();
            token = key;
            endpoint = uri;
            enabled = !Files.exists(off);
        } catch (RuntimeException | IOException invalid) { /* fail closed */ }
    }

    void start(Consumer<String> display) {
        indicator = display;
        showState();
        if (endpoint != null) worker.scheduleWithFixedDelay(this::tick, 1, 30, TimeUnit.SECONDS);
    }
    void watch(List<Instances.Installed> items) { clients = List.copyOf(items); }
    private void showState() {
        indicator.accept(endpoint == null ? "Logs · Offline" : enabled ? "Logs · Auto" : "Logs · Off");
    }
    void settings(Component owner) {
        if (endpoint == null) {
            JOptionPane.showMessageDialog(owner, "No reports are being sent.\nConfigure the private receiver in " +
                    base.resolve("diagnostics.json"), "Diagnostics", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        var box = new JCheckBox("Automatically send diagnostic logs", enabled);
        Object[] content = {box, "Private receiver    " + endpoint.getAuthority(),
                "Includes build, OS, Java, launcher events, error counts and stack locations.",
                "Excludes raw messages, chat, account details, paths and worlds.",
                "Turning reporting off clears queued reports."};
        if (JOptionPane.showConfirmDialog(owner, content, "Diagnostics", JOptionPane.OK_CANCEL_OPTION)
                == JOptionPane.OK_OPTION) {
            try { setEnabled(box.isSelected()); }
            catch (IOException e) { JOptionPane.showMessageDialog(owner, "Could not save reporting preference."); }
        }
    }
    void setEnabled(boolean value) throws IOException {
        if (endpoint == null) return;
        if (!value) {
            enabled = false;
            Files.writeString(off, "", CREATE, TRUNCATE_EXISTING);
            if (Files.isDirectory(queue)) try (var files = Files.list(queue)) {
                for (Path f : files.filter(Reports::owned).toList()) Files.deleteIfExists(f);
            }
        } else {
            Files.deleteIfExists(off);
            enabled = true;
        }
        showState();
    }

    static List<String> entries(String text) {
        Set<String> entries = new LinkedHashSet<>();
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.contains("[CHAT]") || line.length() > 2000) continue;
            var error = FAILURE.matcher(line);
            var frame = FRAME.matcher(line);
            if (error.find() && error.group(1).length() <= 180) entries.add(error.group(1));
            else if (frame.find() && frame.group(1).length() <= 180)
                entries.add(frame.group(1) + ":" + frame.group(2));
            if (entries.size() == 32) break;
        }
        return List.copyOf(entries);
    }

    private static String tail(Path file) throws IOException {
        try (var input = FileChannel.open(file, READ, NOFOLLOW_LINKS)) {
            input.position(Math.max(0, input.size()-LIMIT));
            ByteBuffer buf = ByteBuffer.allocate(LIMIT);
            while (buf.hasRemaining() && input.read(buf) > 0) { }
            return StandardCharsets.UTF_8.decode(buf.flip()).toString();
        }
    }

    private void capture(Instances.Installed item, Path file, boolean crash) throws IOException {
        if (!enabled || !Files.isRegularFile(file, NOFOLLOW_LINKS) || Files.isSymbolicLink(file.getParent())) return;
        long stamp = Files.getLastModifiedTime(file).toMillis();
        if (checked.getOrDefault(file, -1L) == stamp || stamp < System.currentTimeMillis()-7*86400000L) return;
        String raw = tail(file);
        int errors = (int)raw.lines().filter(l -> !l.contains("[CHAT]") &&
                (l.contains("/ERROR]") || l.contains("/FATAL]"))).count();
        var frames = entries(raw);
        if (crash || errors > 0 || !frames.isEmpty()) {
            String report = envelope(crash ? "crash" : "game", item.hash(), errors, frames, stamp);
            Path mark = base.resolve(item.id() + (crash ? ".crash" : ".game"));
            if (!Files.exists(mark) || !Files.readString(mark).equals(Long.toString(stamp))) {
                enqueue(report);
                Files.writeString(mark, Long.toString(stamp));
            }
        }
        checked.put(file, stamp);
    }
    static String envelope(String event, String hash, int errors, List<String> lines, long time) {
        return Release.JSON.toJson(Map.of("schema",1,"event",event,"release",hash,"time",time,
                "os",Target.MAC ? "macOS" : Target.WIN ? "Windows" : "Linux",
                "java",Runtime.version().feature(),"errors",errors,"entries",lines));
    }
    void event(String event, String hash, Exception error) {
        if (!enabled) return;
        String body = envelope(event,hash,error == null ? 0 : 1,
                error == null ? List.of() : List.of(error.getClass().getName()),System.currentTimeMillis());
        worker.execute(() -> {
            try { enqueue(body); send(); }
            catch (Exception ignored) { indicator.accept("Logs · Pending"); }
        });
    }
    private static boolean owned(Path p) {
        return p.getFileName().toString().matches("[a-f0-9]{64}[.]json") && Files.isRegularFile(p, NOFOLLOW_LINKS);
    }
    private void enqueue(String report) throws IOException {
        if (!enabled) return;
        Files.createDirectories(queue);
        try (var files = Files.list(queue)) {
            var items = files.filter(Reports::owned).sorted(Comparator.comparingLong(p -> p.toFile().lastModified())).toList();
            for (int i=0; i<=items.size()-32; i++) Files.deleteIfExists(items.get(i));
        }
        Path temp = Files.createTempFile(queue,"report-",".tmp");
        try {
            Files.writeString(temp,report);
            if (enabled) Files.move(temp,queue.resolve(Release.sha(temp,"SHA-256")+".json"),StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    private void send() throws IOException, InterruptedException {
        if (!enabled || !Files.isDirectory(queue)) return;
        try (var files = Files.list(queue)) {
            for (Path file : files.filter(Reports::owned).toList()) {
                if (!enabled) return;
                if (Files.size(file)>16384 || !file.getFileName().toString().equals(Release.sha(file,"SHA-256")+".json"))
                    continue;
                var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(10))
                        .header("Authorization","Bearer " + token).header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofFile(file)).build();
                int code = client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
                if (code < 200 || code >= 300) throw new IOException("Delivery failed");
                Files.deleteIfExists(file);
            }
        }
        showState();
    }
    void tick() {
        if (!enabled) return;
        try {
            for (var item : clients) {
                capture(item,item.game().resolve("logs/latest.log"),false);
                Path reports = item.game().resolve("crash-reports");
                if (Files.isDirectory(reports,NOFOLLOW_LINKS)) try (var files = Files.list(reports)) {
                    var latest = files.filter(p -> p.getFileName().toString().endsWith(".txt"))
                            .max(Comparator.comparingLong(p -> p.toFile().lastModified()));
                    if (latest.isPresent()) capture(item,latest.get(),true);
                }
            }
            send();
        } catch (Exception ignored) { indicator.accept("Logs · Pending"); }
    }
}

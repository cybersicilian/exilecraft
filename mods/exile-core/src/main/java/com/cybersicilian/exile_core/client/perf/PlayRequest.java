package com.cybersicilian.exile_core.client.perf;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Shared with the launcher. The game never accepts an output path from a request. */
public record PlayRequest(Path file, String build, String options, String session) {
    public PlayRequest(Path file, String build, String options) { this(file,build,options,""); }
    public static final String STARTUP_MARKER = "com/cybersicilian/exile_core/client/perf/PlayRequest$Startup.class";

    /** Game-owned signals for the native observer. No network coordinates or secrets in a request. */
    public static final class Startup {
        private final Path root;
        private volatile boolean done;

        public Startup(Path game, String id) {
            if (!id.matches("[a-f0-9]{16}")) throw new IllegalArgumentException();
            root = folder(game).resolve(".startup-"+id);
        }
        public void signal(String name) {
            if (!name.matches("core|joined|stopped|failed") || done) return;
            if (!name.equals("core")) done=true;
            write(name,Long.toString(ProcessHandle.current().pid()));
        }
        void heap() {
            var jvm = Runtime.getRuntime();
            if (!done) write("heap",(jvm.totalMemory()-jvm.freeMemory())+" "+jvm.maxMemory());
        }
        private void write(String name,String content) {
            try {
                if (Files.isDirectory(root,NOFOLLOW_LINKS))
                    Files.writeString(root.resolve(name),content,StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING,NOFOLLOW_LINKS);
            } catch (IOException | RuntimeException ignored) { /* Never block the game on diagnostics. */ }
        }
    }

    public static final String MARKER = "com/cybersicilian/exile_core/client/perf/PlayRequest.class";
    public static final String TRIAL_MARKER = "com/cybersicilian/exile_core/client/perf/WindowsTrial.class";
    public boolean trial() { return file == null; }
    private static final String FLAG = ".record-next-game";
    private static final long TTL = 15 * 60_000L;

    public static Path folder(Path game) { return game.resolve("Exilecraft Reports"); }

    public static Path arm(Path game, String build, String options) throws IOException {
        if (!options.matches("[01]{0,512}")) throw new IOException("Invalid recording settings.");
        return write(game,build,options);
    }

    public static String armTrial(Path game, String build) throws IOException {
        String id = UUID.randomUUID().toString().replace("-","").substring(0,16);
        write(game,build,"windows-v2:"+id);
        return id;
    }

    private static Path write(Path game, String build, String options) throws IOException {
        if (!build.matches("[a-f0-9]{64}"))
            throw new IOException("Invalid recording settings.");
        var root = folder(game);
        if (!Files.exists(root, NOFOLLOW_LINKS)) Files.createDirectory(root);
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) throw new IOException("Check the reports folder.");
        Path tmp = Files.createTempFile(root, ".request-", ".tmp");
        try {
            Files.writeString(tmp, build + ":" + options, NOFOLLOW_LINKS);
            return Files.move(tmp, root.resolve(FLAG), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static void cancel(Path game) throws IOException {
        var root = folder(game);
        if (Files.isDirectory(root, NOFOLLOW_LINKS)) Files.deleteIfExists(root.resolve(FLAG));
    }

    static PlayRequest claim(Path game) throws IOException {
        var root = folder(game);
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) return null;
        var flag = root.resolve(FLAG);
        if (!Files.isRegularFile(flag, NOFOLLOW_LINKS)) return null;
        String id = UUID.randomUUID().toString();
        var claimed = Files.move(flag, root.resolve(".claim-" + id));
        try {
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(claimed, NOFOLLOW_LINKS).toMillis();
            if (age < -2000 || age > TTL || Files.size(claimed) > 577) return null;
            String line = Files.readString(claimed);
            if (line.matches("[a-f0-9]{64}:windows-v2:[a-f0-9]{16}"))
                return new PlayRequest(null,line.substring(0,64),"",line.substring(line.length()-16));
            if (line.matches("[a-f0-9]{64}:windows-v1")) return new PlayRequest(null, line.substring(0,64), "");
            if (!line.matches("[a-f0-9]{64}:[01]{0,512}")) return null;
            var stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("uuuu-MM-dd-HHmmss"));
            var file = root.resolve("Exilecraft-" + stamp + "-" + id.substring(0, 8) + ".jsonl.gz");
            return new PlayRequest(file, line.substring(0,64), line.substring(65));
        } finally {
            Files.deleteIfExists(claimed);
        }
    }
}

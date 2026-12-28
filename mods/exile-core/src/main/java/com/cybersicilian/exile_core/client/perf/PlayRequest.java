package com.cybersicilian.exile_core.client.perf;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Shared with the launcher. The game never accepts an output path from a request. */
public record PlayRequest(Path file, String build, String options) {
    public static final String MARKER = "com/cybersicilian/exile_core/client/perf/PlayRequest.class";
    public static final String TRIAL_MARKER = "com/cybersicilian/exile_core/client/perf/WindowsTrial.class";
    public boolean trial() { return file == null; }
    private static final String FLAG = ".record-next-game";
    private static final long TTL = 15 * 60_000L;

    public static Path folder(Path game) { return game.resolve("Exilecraft Reports"); }

    public static Path arm(Path game, String build, String options) throws IOException {
        return arm(game, build, options, false);
    }

    public static Path armTrial(Path game, String build) throws IOException {
        return arm(game, build, "", true);
    }

    private static Path arm(Path game, String build, String options, boolean trial) throws IOException {
        if (!build.matches("[a-f0-9]{64}") || !options.matches("[01]{0,512}"))
            throw new IOException("Invalid recording settings.");
        var root = folder(game);
        if (!Files.exists(root, NOFOLLOW_LINKS)) Files.createDirectory(root);
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) throw new IOException("Check the reports folder.");
        Path tmp = Files.createTempFile(root, ".request-", ".tmp");
        try {
            Files.writeString(tmp, build + ":" + (trial ? "windows-v1" : options), NOFOLLOW_LINKS);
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

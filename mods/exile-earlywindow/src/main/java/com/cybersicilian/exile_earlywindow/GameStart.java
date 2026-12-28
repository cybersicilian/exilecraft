package com.cybersicilian.exile_earlywindow;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Shared by the early window and the launcher. A fresh directory for each launch prevents
 * a previous game, a different build or a stale acknowledgement from closing the window. */
public final class GameStart implements AutoCloseable {
    private static final String PREFIX = ".exilecraft-opening-";
    private static final long WAIT = TimeUnit.MINUTES.toMillis(10);
    private final Path directory;
    private final Path signal;
    private final long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WAIT);

    private GameStart(Path directory) {
        this.directory = directory;
        signal = directory.resolve("started");
        directory.toFile().deleteOnExit();
    }

    public static GameStart request(Path game) {
        try {
            if (Files.isDirectory(game, NOFOLLOW_LINKS))
                return new GameStart(Files.createDirectory(game.resolveSibling(PREFIX + java.util.UUID.randomUUID())));
        } catch (IOException | RuntimeException unavailable) { /* Leaving the launcher open is safe. */ }
        return null;
    }

    // The playtest process can close before Core initializes. Signal even when auto-close is off.
    private static void identifyTrial(Path game) {
        try {
            var reports=game.resolve("Exilecraft Reports");
            var request=reports.resolve(".record-next-game");
            if (!Files.isDirectory(reports,NOFOLLOW_LINKS) || !Files.isRegularFile(request,NOFOLLOW_LINKS)
                    || Files.size(request)>128) return;
            String line=Files.readString(request);
            if (!line.matches("[a-f0-9]{64}:windows-v2:[a-f0-9]{16}")) return;
            var root=reports.resolve(".startup-"+line.substring(line.length()-16));
            if (Files.isDirectory(root,NOFOLLOW_LINKS))
                Files.writeString(root.resolve("early"),Long.toString(ProcessHandle.current().pid()),StandardOpenOption.CREATE_NEW);
        } catch (IOException | RuntimeException ignored) { /* Optional early startup evidence. */ }
    }

    /** Called once, after the selected client's early display initializes. No process arguments. */
    public static void acknowledge(Path game) {
        if (game == null) return;
        identifyTrial(game);
        try (var candidates = Files.newDirectoryStream(game.resolveSibling("."), PREFIX + "*")) {
            Path newest = null;
            long latest = System.currentTimeMillis() - WAIT;
            for (var path : candidates) {
                if (!Files.isDirectory(path, NOFOLLOW_LINKS)
                        || !path.getFileName().toString().matches(PREFIX + "[a-f0-9-]{36}")) continue;
                long created = Files.getLastModifiedTime(path, NOFOLLOW_LINKS).toMillis();
                if (created >= latest) {
                    newest = path;
                    latest = created;
                }
            }
            if (newest != null) Files.createFile(newest.resolve("started"));
        } catch (IOException | RuntimeException unavailable) { /* Never hold up startup. */ }
    }

    public boolean received() {
        return Files.isDirectory(directory, NOFOLLOW_LINKS) && Files.isRegularFile(signal, NOFOLLOW_LINKS);
    }

    public boolean await() {
        try {
            while (System.nanoTime() - deadline < 0 && Files.isDirectory(directory, NOFOLLOW_LINKS)) {
                if (received()) return true;
                Thread.sleep(500);
            }
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    @Override public void close() {
        try {
            if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) return;
            Files.deleteIfExists(signal);
            Files.deleteIfExists(directory);
        } catch (IOException | RuntimeException unavailable) { /* Cleanup is best effort. */ }
    }
}

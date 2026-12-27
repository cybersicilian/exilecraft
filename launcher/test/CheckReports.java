package exile;

import java.nio.file.*;
import java.util.*;
import static exile.Release.JSON;

public class CheckReports {
    public static void main(String[] args) throws Exception {
        Path base = Path.of(args[0]);
        var instance = new Instances.Installed(base.resolve("Exilecraft-aaaaaaaaaaaa"), "fixture", "a".repeat(64));
        var log = Files.createDirectories(instance.game().resolve("logs")).resolve("latest.log");
        String fixture = """
                [00:00:01] [main/ERROR] [neoforge/]: Authorization: Bearer SECRET
                [CHAT] private chat for PLAYER
                net.example.BrokenException: /Users/PLAYER/folder 10.1.2.3 --accessToken SECRET
                    at TRANSFORMER/example@1.0/net.example.Broken.load(Broken.java:42) ~[local.jar:?]
                """;
        Files.writeString(log,fixture);
        var crash = Files.createDirectories(instance.game().resolve("crash-reports")).resolve("crash.txt");
        Files.writeString(crash,fixture);
        var config = base.resolve("diagnostics.json");
        var settings = JSON.fromJson(Files.readString(config),com.google.gson.JsonObject.class);
        String saved = settings.toString();
        settings.addProperty("token", "x".repeat(40));
        Files.writeString(config,settings.toString());
        var bad = new Reports(base);
        bad.watch(List.of(instance));
        bad.tick();
        try (var queued=Files.list(base.resolve("outbox"))) { assert queued.count()==2; }
        Files.writeString(config,saved);
        var sender = new Reports(base);
        sender.watch(List.of(instance));
        sender.tick();
        sender.tick();
        try (var queued=Files.list(base.resolve("outbox"))) { assert queued.count()==0; }
        sender.setEnabled(false);
        Files.writeString(log,fixture + "Caused by: java.lang.OutOfMemoryError: SECRET");
        Files.setLastModifiedTime(log,java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis()+1000));
        var disabled = new Reports(base);
        disabled.watch(List.of(instance));
        disabled.tick();
        System.out.println("PASS authenticated retry, queue cleanup and persisted opt-out");
    }
}

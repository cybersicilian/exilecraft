package exile;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static exile.Instances.*;
import static exile.Release.*;

public class Check {
    private static void entry(ZipOutputStream zip, String name, String value) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(value.getBytes());
        zip.closeEntry();
    }

    static Release sample(Path root, String tag, String override) throws IOException {
        Path archive = root.resolve(tag + ".mrpack");
        String hash = sha(Files.writeString(root.resolve("payload"),"mod"), "SHA-512");
        var deps = Map.of("minecraft", Target.MC, "neoforge", Target.NEO);
        var mod = Map.of("path","mods/dependency.jar", "hashes", Map.of("sha512",hash),
                "fileSize",3,"downloads",List.of("http://example.invalid/never"));
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            entry(zip, "modrinth.index.json", JSON.toJson(Map.of("game","minecraft","name","Exilecraft",
                    "formatVersion",1,"dependencies",deps,"files",List.of(mod, Map.of("env", Map.of("client","unsupported"))))));
            entry(zip, "overrides/mods/exile_core.jar",tag);
            entry(zip, "overrides/config/rules",tag);
            entry(zip, "client-overrides/config/rules",tag + "-client");
            entry(zip, "server-overrides/mods/exile_writer.jar","host");
            entry(zip, "overrides/" + override, tag);
        }
        Path channel = root.resolve("release.json");
        Files.writeString(channel, JSON.toJson(Map.of("release",tag, "file",archive.getFileName().toString(),
                "sha256",sha(archive,"SHA-256"))));
        return Release.read(channel.toString());
    }
    static Target official(Path dir) throws IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("launcher_profiles.json"),"{\"profiles\":{\"other\":{\"name\":\"Personal\"}},\"settings\":{}}");
        var versions = Files.createDirectories(dir.resolve("versions/" + Target.LOADER));
        Files.writeString(versions.resolve(Target.LOADER + ".json"),
                JSON.toJson(Map.of("id",Target.LOADER,"inheritsFrom",Target.MC)));
        Target t = Target.at(dir);
        return new Target(t.root(), t.profiles(), () -> false);
    }
    /** Reference the cache only in our temporary launcher. Registration can move optional files. */
    static void reuseOnly(Target fixture, Path source) throws IOException {
        if (fixture.prism()) throw new IllegalArgumentException("Expected a temporary official profile");
        var config=parse(Files.newInputStream(fixture.profiles()),16<<20);
        var profiles=config.getAsJsonObject("profiles");
        profiles.add("reuse",JSON.toJsonTree(Map.of("gameDir",source.toAbsolutePath().toString())));
        Files.writeString(fixture.profiles(),JSON.toJson(config));
        assert fixture.localGames().contains(source.toAbsolutePath());
    }

    static Installed apply(Target t, Release r, Path previous) throws Exception {
        return install(t, r, previous, false, msg -> {});
    }
    static void refuse(Target t, Release r, Path previous, String reason) throws Exception {
        try { apply(t,r,previous); throw new AssertionError("Accepted " + reason); }
        catch (IOException e) { if (!e.getMessage().contains(reason)) throw e; }
        assert !Files.exists(t.instances().resolve(r.id()));
    }

    static void suite(Path root) throws Exception {
        var t = official(root.resolve("Minecraft Java"));
        Path seed = Files.createDirectories(root.resolve("old game"));
        Files.writeString(Files.createDirectories(seed.resolve("mods")).resolve("dependency.jar"),"mod");
        var first = sample(root,"v1","mods/dropped.jar");
        refuse(new Target(t.root(),t.profiles(),() -> true), first, seed, "Close Minecraft");
        var clean = official(root.resolve("No NeoForge"));
        Files.delete(clean.root().resolve("versions/" + Target.LOADER + "/" + Target.LOADER + ".json"));
        refuse(clean,first,seed,"needs installation");
        var a = apply(t,first,seed);
        assert t.ready() && a.equals(apply(t,first,null));
        Files.writeString(Files.createDirectories(a.game().resolve("saves/World")).resolve("level.dat"),"world");
        Files.writeString(a.game().resolve("options.txt"),"keys");
        var b = apply(t,sample(root,"v2","mods/new.jar"),a.game());
        assert list(t).size() == 2;
        assert Files.readString(b.game().resolve("saves/World/level.dat")).equals("world");
        assert Files.readString(b.game().resolve("options.txt")).equals("keys");
        Files.writeString(b.game().resolve("options.txt"),"changed");
        assert Files.readString(a.game().resolve("options.txt")).equals("keys");
        assert Files.readString(b.game().resolve("config/rules")).equals("v2-client");
        assert Files.exists(a.game().resolve("mods/dropped.jar"));
        assert !Files.exists(b.game().resolve("mods/dropped.jar"));
        assert !Files.exists(b.game().resolve("mods/exile_writer.jar"));
        String before = Files.readString(t.profiles());
        var profiles = JsonParser.parseString(before).getAsJsonObject().getAsJsonObject("profiles");
        assert profiles.size()==3 && profiles.has("other") && profiles.has(a.id()) && profiles.has(b.id());
        assert Files.isDirectory(t.instances().resolve(".profile-backups"));
        refuse(t,sample(root,"bad","mods/../../outside"),null,"Unsafe");
        refuse(t,sample(root,"world","saves/level.dat"),null,"Unsupported");
        refuse(t,new Release("bad",first.archive(),"0".repeat(64)),null,"mismatch");
        if (!Target.WIN) {
            Files.createSymbolicLink(a.game().resolve("saves/link"), seed);
            refuse(t,sample(root,"linked","mods/another.jar"),a.game(),"linked");
        }
        assert before.equals(Files.readString(t.profiles()));
        Path prism = Files.createDirectory(root.resolve("Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"InstanceDir=My Instances\n");
        assert Target.at(prism).prism();
        var p = new Target(prism.toRealPath(),null, () -> false);
        assert p.prism() && p.instances().endsWith("My Instances");
        var instance = apply(p,first,seed);
        assert Files.readString(instance.dir().resolve("mmc-pack.json")).contains("net.neoforged");
        assert Files.readString(instance.dir().resolve("instance.cfg")).contains("MaxMemAlloc="+p.memory().maxMiB());
        assert p.command(instance.id()).contains(instance.id());
        var empty = official(root.resolve("Unmodified"));
        Files.writeString(seed.resolve("mods/dependency.jar"),"bad");
        refuse(empty,first,seed,"Could not verify");
        assert list(empty).isEmpty();
        System.out.println("PASS official + Prism, channel, update, repeat, rollback, layers, hash, path and migration failures");
    }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("exile-test-");
        try {
            suite(root);
            CheckOffload.run(root);
            CheckVersions.run(root);
            CheckChanges.run();
            CheckMemory.run(root);
            CheckOptimizations.run(root);
            CheckClientFeatures.run(root);
            CheckGameStart.run(root);
            CheckPlayReports.run(root);
            CheckReuse.run(root);
            CheckUpdate.run(root);
            CheckServers.run(root);
            if (args.length > 0) {
                Target target = official(root.resolve("Real Release"));
                Release release = Release.read(args[0]);
                if (!args[1].isEmpty()) reuseOnly(target,Path.of(args[1]));
                var installed = apply(target,release,null);
                Path game = installed.game();
                assert list(target).size() == 1;
                assert !Files.exists(game.resolve("saves"));
                try (var mods = Files.list(game.resolve("mods"))) {
                    assert Files.isRegularFile(game.resolve("mods/exile_core.jar"));
                    assert !Files.exists(game.resolve("mods/exile_writer.jar"));
                    assert !Files.exists(game.resolve("mods/exile_lens.jar"));
                    assert Files.isDirectory(game.resolve("moonlight-global-datapacks/exile-progression"));
                    target.register(game,release.id(),release.title());
                    System.out.println("PASS real client " + release.title() + " with " + mods.count() + " mods");
                }
            }
        } finally { cleanup(root); }
    }
}

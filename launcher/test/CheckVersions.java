package exile;

import java.nio.file.*;
import java.util.Map;
import java.util.zip.*;
import static exile.Release.*;

final class CheckVersions {
    static void run(Path root) throws Exception {
        var pack = root.resolve("Exilecraft-abcdef123456.mrpack");
        try (var zip = new ZipOutputStream(Files.newOutputStream(pack))) {
            zip.putNextEntry(new ZipEntry("modrinth.index.json"));
            zip.write("{\"versionId\":\"1.2.3-beta.2\"}".getBytes());
        }
        var release = read(pack.toString());
        assert release.title().equals("1.2.3-beta.2");
        var feed = root.resolve("version-feed.json");
        Files.writeString(feed, JSON.toJson(Map.of("release","Build abc1234", "versionId",release.title(),
                "file",pack.getFileName().toString(),"sha256",release.sha256())));
        assert read(feed.toString()).equals(release);
        assert legacyLabel("Private Alpha 44f91ba79").equals("Private Alpha");
        assert legacyLabel("Exilecraft-abcdef123456.mrpack").equals("Unversioned pack");
        var alpha = Changes.data.entries().stream().filter(e -> "0.1.0-alpha.20261227".equals(e.versionId()))
                .findFirst().orElseThrow();
        assert Changes.packVersion(alpha.archive()).equals(alpha.versionId());
        String hash = alpha.manifest(), id = "Exilecraft-" + hash.substring(0,12);
        String prior = "Exilecraft Nightly   ·   "+hash.substring(0,10)+"  ·  "+hash.substring(0,8);
        String title = "Exilecraft " + alpha.versionId();
        var prism = Files.createDirectory(root.resolve("Version Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"");
        for (var t : java.util.List.of(Check.official(root.resolve("Version MC")),new Target(prism,null,()->false))) {
            Path dir = t.instances().resolve(id), game = Files.createDirectories(dir.resolve(".minecraft"));
            Files.writeString(dir.resolve(Instances.RECEIPT),JSON.toJson(Map.of("sha256",hash,"title",prior)));
            if (t.prism()) t.prismConfig(dir,prior);
            else t.register(game,id,prior);
            var item = Instances.list(t).getFirst();
            assert item.title().equals(title) && item.id().equals(id);
            Path settings = t.prism() ? dir.resolve("instance.cfg") : t.profiles();
            String original = Files.readString(settings);
            t.register(game,id,item.title());
            assert Files.readString(settings).contains(title) && !Files.readString(settings).contains(prior);
            String custom = original.replace(prior,"Personal name");
            Files.writeString(settings,custom);
            t.register(game,id,item.title());
            assert Files.readString(settings).equals(custom);
        }
        System.out.println("PASS pack versions, archive and feed, legacy profiles, preserved names and directory IDs");
    }
}

package exile;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import static exile.MemoryMode.*;

final class CheckCarry {
    static String read(Target t, Instances.Installed item) throws IOException {
        if (t.prism()) return Files.readString(item.dir().resolve("instance.cfg"));
        return Release.parse(Files.newInputStream(t.profiles()),16<<20).getAsJsonObject("profiles")
                .getAsJsonObject(item.id()).get("javaArgs").getAsString();
    }

    static void run(Path root) throws Exception {
        var seed = Files.createDirectories(root.resolve("carry-seed/mods"));
        Files.writeString(seed.resolve("dependency.jar"), "mod");
        var prism = Files.createDirectory(root.resolve("Carry Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"), "");
        var first = Check.sample(root,"carry-first","mods/first.jar");
        var second = Check.sample(root,"carry-next","mods/next.jar");
        var third = Check.sample(root,"carry-fresh","mods/fresh.jar");
        var external = Check.sample(root,"carry-import","mods/import.jar");
        var unverified = Check.sample(root,"carry-unverified","mods/unverified.jar");
        var switched = Check.sample(root,"carry-settings","mods/settings.jar");
        for (var t : List.of(Check.official(root.resolve("Carry Minecraft")), new Target(prism,null,()->false))) {
            var old = Check.apply(t,first,seed.getParent());
            Path character = Files.createDirectories(old.game().resolve("exile_core"));
            Files.writeString(character.resolve("sleeper_slots.dat"), "roster");
            Files.writeString(character.resolve("sleeper_retiring.dat"), "pending deletions");
            Files.writeString(character.resolve("unrelated.dat"), "not player data");
            Path path = t.prism() ? old.dir().resolve("instance.cfg") : t.profiles();
            String custom = t.prism() ? "MaxMemAlloc=6144" : "-Xmx6G -Dmycustom=true";
            String modified = Files.readString(path).replace(t.prism() ? "MaxMemAlloc=8192" : "-Xmx8G", custom);
            if (t.prism()) modified += "PreLaunchCommand=do-not-copy\n[Other]\nMaxMemAlloc=12\n";
            Files.writeString(path,modified);
            var next = Check.apply(t,second,old.game());
            assert Files.readString(next.game().resolve("exile_core/sleeper_slots.dat")).equals("roster");
            assert Files.readString(next.game().resolve("exile_core/sleeper_retiring.dat")).equals("pending deletions");
            assert Files.notExists(next.game().resolve("exile_core/unrelated.dat"));
            assert read(t,next).contains(custom) && !read(t,next).contains("do-not-copy");
            assert read(t,old).contains(custom);
            assert t.register(next.game(),next.id(),next.title()) == Target.Registration.CUSTOM;
            // Both fixtures are edited again after several intervening installs.
            Files.createFile(old.dir().resolve(".keep"));
            var fresh = Check.apply(t,third,null);
            Files.createFile(fresh.dir().resolve(".keep"));
            assert read(t,fresh).contains(STANDARD.jvm()) && !read(t,fresh).contains(custom);
            Files.writeString(seed.getParent().getParent().resolve("instance.cfg"),
                    "[General]\nMaxMemAlloc=6144\nOverrideMemory=true\n");
            var imported = Check.apply(t,external,seed.getParent());
            assert !read(t,imported).contains(custom);
            Files.writeString(old.dir().resolve(".content.json"), "wrong index");
            var untrusted = Check.apply(t,unverified,old.game());
            assert !read(t,untrusted).contains(custom);
            assert read(t,old).contains(custom);
            // A generated preset follows the new build's capabilities, even on an older release.
            Path settings = t.prism() ? fresh.dir().resolve("instance.cfg") : t.profiles();
            String generated = Files.readString(settings).replace(t.prism()?STANDARD.prismSettings():STANDARD.official(),
                    t.prism()?COMPACT.prismSettings():COMPACT.official());
            Files.writeString(settings, generated);
            assert read(t,fresh).contains(COMPACT.jvm());
            var back = Check.apply(t,switched,fresh.game());
            assert read(t,back).contains(STANDARD.jvm());
            assert !read(t,back).contains("exilecraft.compact");
        }
        if (!Target.WIN) {
            Path linkSource = Files.createDirectories(root.resolve("carry-linked"));
            Files.writeString(Files.createDirectories(linkSource.resolve("mods")).resolve("dependency.jar"), "mod");
            Files.createSymbolicLink(linkSource.resolve("exile_core"), seed.getParent());
            var target = Check.official(root.resolve("Carry linked Minecraft"));
            try {
                Check.apply(target, Check.sample(root, "carry-linked-release", "mods/linked.jar"), linkSource);
                throw new AssertionError("Linked roster directory accepted");
            } catch (IOException expected) { assert expected.getMessage().contains("linked directory"); }
        }
        System.out.println("PASS managed player migration keeps custom settings, ignores unrelated profiles and hooks");
    }
}

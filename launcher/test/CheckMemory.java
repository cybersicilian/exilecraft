package exile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import static exile.MemoryMode.*;

final class CheckMemory {
    static void run(Path root) throws Exception {
        assert AUTO.resolve(8192)==COMPACT && AUTO.resolve(7904)==COMPACT;
        assert AUTO.resolve(16384)==STANDARD && AUTO.resolve(0)==STANDARD;
        assert COMPACT.resolve(131072)==COMPACT && STANDARD.resolve(8192)==STANDARD;
        assert AUTO.display(8192).equals("Auto · 8 GB PC · Experimental");
        assert COMPACT.display(131072).contains("Experimental");
        assert AUTO.display(8193).equals("Auto · Standard") && !STANDARD.toString().contains("Experimental");
        assert AUTO.display(0).equals("Auto · Unknown");
        var pref=root.resolve("preferences/memory");
        assert read(pref)==AUTO;
        COMPACT.save(pref);
        assert read(pref)==COMPACT;
        Files.writeString(pref,"stale");
        assert read(pref)==AUTO;
        assert COMPACT.official().startsWith("-Xmx4G ");
        assert COMPACT.official().contains("-Dexilecraft.compact=true");
        assert STANDARD.official().startsWith("-Xmx8G ");
        var prism=Files.createDirectory(root.resolve("Memory Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"");
        var release=Check.sample(root,"memory","mods/memory.jar");
        var source=Files.createDirectories(root.resolve("memory-old/mods"));
        Files.writeString(source.resolve("dependency.jar"),"mod");
        for(var target:List.of(Check.official(root.resolve("Memory MC")),new Target(prism,null,()->false))) {
            var normal=target.withMemory(STANDARD);
            var low=target.withMemory(COMPACT);
            var a=Instances.install(normal,release,source.getParent(),false,ignored->{});
            var settings=target.prism()?a.dir().resolve("instance.cfg"):target.profiles();
            assert low.register(a.game(),a.id(),a.title()) == Target.Registration.LEGACY;
            assert Files.readString(settings).contains(STANDARD.jvm());
            try (var jar=new ZipOutputStream(Files.newOutputStream(a.game().resolve("mods/exile_core.jar")))) {
                jar.putNextEntry(new ZipEntry(SUPPORT));
                jar.closeEntry();
            }
            assert COMPACT.forGame(a.game()) == COMPACT;
            String orig=Files.readString(settings);
            assert orig.contains(STANDARD.jvm());
            String named=orig.replace(a.title(),"My game");
            if(target.prism()) named=named.replace("\n","\r\n")+"notes=preserve\r\n";
            Files.writeString(settings,named);
            try {
                new Target(target.root(),target.profiles(),()->true,COMPACT).register(a.game(),a.id(),a.title());
                throw new AssertionError("Rewrote settings while launcher open");
            } catch(IOException expected){assert expected.getMessage().contains("Close Minecraft");}
            assert Files.readString(settings).equals(named);
            assert low.register(a.game(),a.id(),a.title()) == Target.Registration.MANAGED;
            String namedForBackup=named;
            try(var backups=Files.list(target.instances().resolve(".profile-backups"))) {
                assert backups.anyMatch(f -> {
                    try { return Files.readString(f).equals(namedForBackup); } catch(IOException e) { throw new AssertionError(e); }
                });
            }
            String changed=Files.readString(settings);
            assert changed.contains("My game");
            assert changed.contains(COMPACT.jvm()) && !changed.contains(STANDARD.jvm());
            assert changed.contains(target.prism()?"MaxMemAlloc=4096":"-Xmx4G ");
            low.register(a.game(),a.id(),a.title());
            assert changed.equals(Files.readString(settings));
            var manual=low.withHeap(6);
            assert manual.register(a.game(),a.id(),a.title())==Target.Registration.MANAGED;
            String six=Files.readString(settings);
            assert six.contains(target.prism()?"MaxMemAlloc=6144":"-Xmx6G ");
            assert six.contains("-Dexilecraft.compact=true");
            assert six.contains("-Dexilecraft.heapGiB=6");
            String customSize=six.replace(target.prism()?"6144":"-Xmx6G",target.prism()?"7168":"-Xmx7G");
            Files.writeString(settings,customSize);
            assert low.register(a.game(),a.id(),a.title())==Target.Registration.CUSTOM;
            assert Files.readString(settings).equals(customSize);
            Files.writeString(settings,six);
            normal.register(a.game(),a.id(),a.title());
            assert named.equals(Files.readString(settings));
            for(String custom : List.of(named.replace(STANDARD.jvm(),"-Dcustom=true"),
                    named.replace(target.prism()?"8192":"-Xmx8G",target.prism()?"6500":"-Xmx6500M"))) {
                Files.writeString(settings,custom);
                assert low.register(a.game(),a.id(),a.title()) == Target.Registration.CUSTOM;
                assert custom.equals(Files.readString(settings));
            }
            assert Instances.list(target).size()==1;
            assert Files.isDirectory(a.game());
        }
        CheckCarry.run(root);
        CheckHeap.run(root);
        CheckCompactMod.run(root);
        assert COMPACT.updatePrism(STANDARD.prismSettings()+"MaxMemAlloc=12\n").endsWith("MaxMemAlloc=12\n");
        System.out.println("PASS memory mode detection, persistence, official + Prism, safe round trip, custom settings and busy lock");
    }
}

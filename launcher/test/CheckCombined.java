package exile;

import java.nio.file.*;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Run with a disposable compact-mod.json pin for the fixture content "fixture". */
final class CheckCombined {
    public static void main(String[] args) throws Exception {
        Path root=Files.createTempDirectory("exile-combined-");
        try {
            Path prism=Files.createDirectory(root.resolve("Prism"));
            Files.writeString(prism.resolve("prismlauncher.cfg"), "");
            var release=Check.sample(root,"combined","mods/extra.jar");
            Path seed=Files.createDirectories(root.resolve("seed/mods"));
            Files.writeString(seed.resolve("dependency.jar"),"mod");
            var pin=CompactMod.pinned();
            for(var target:List.of(Check.official(root.resolve("Official")),new Target(prism,null,()->false))) {
                var item=Check.apply(target,release,seed.getParent());
                Path game=item.game(), mods=game.resolve("mods"), active=mods.resolve(pin.name());
                try(var jar=new ZipOutputStream(Files.newOutputStream(mods.resolve("exile_core.jar")))) {
                    jar.putNextEntry(new ZipEntry(MemoryMode.SUPPORT)); jar.closeEntry();
                }
                Files.writeString(active,"fixture");
                Path roster=Files.createDirectories(game.resolve("exile_core")).resolve("sleeper_slots.dat");
                Files.writeString(roster,"account and server roster");
                Path world=Files.createDirectories(game.resolve("saves/world")).resolve("level.dat");
                Files.writeString(world,"world");
                for(var mode:List.of(MemoryMode.COMPACT,MemoryMode.AUTO.resolve(8192))) {
                    var compact=target.withMemory(mode).withHeap(6);
                    assert compact.register(game,item.id(),item.title())==Target.Registration.MANAGED;
                    assert Files.notExists(active) && Files.readString(pin.parked(game)).equals("fixture");
                    String settings=CheckCarry.read(target,item);
                    assert settings.contains("-Dexilecraft.compact=true") && settings.contains("-Dexilecraft.heapGiB=6");
                    assert target.withMemory(MemoryMode.STANDARD).register(game,item.id(),item.title())==Target.Registration.MANAGED;
                    assert Files.readString(active).equals("fixture") && Files.notExists(pin.parked(game));
                    assert !CheckCarry.read(target,item).contains("-Dexilecraft.compact=true");
                    assert Files.readString(roster).equals("account and server roster");
                    assert Files.readString(world).equals("world");
                }
            }
            System.out.println("PASS combined explicit and Auto Compact, heap, roster and world round trips on official + Prism fixtures");
        } finally {
            try(var paths=Files.walk(root)) {
                for(var path:paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }
}

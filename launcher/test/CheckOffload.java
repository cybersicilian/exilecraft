package exile;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import static exile.Check.*;
import static exile.Instances.*;

final class CheckOffload {
    static void run(Path root) throws Exception {
        Path prism = Files.createDirectory(root.resolve("Offload Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"), "");
        for (Target t : List.of(official(root.resolve("Offload MC")), new Target(prism, null, () -> false))) {
            Path seed = Files.createDirectories(t.root().resolve("seed"));
            Files.writeString(Files.createDirectories(seed.resolve("mods")).resolve("dependency.jar"),"mod");
            var first = sample(root, "cold1", "mods/first.jar");
            var a = apply(t, first, seed);
            Files.writeString(Files.createDirectories(a.game().resolve("saves/Cold")).resolve("level.dat"), "original");
            Files.writeString(a.game().resolve("mods/personal.jar"), "extra");
            Files.writeString(a.game().resolve("options.txt"), "keys");
            var b = apply(t, sample(root, "cold2", "mods/shared.jar"), a.game());
            locked(t, () -> {
                try { markGood(t, a); throw new AssertionError("Changed pin during install"); }
                catch (IOException expected) { assert expected.getMessage().contains("in progress"); }
                return null;
            });
            markGood(t, b);
            Files.writeString(b.game().resolve("saves/Cold/level.dat"), "new");
            refuse(t, sample(root, "broken", "saves/mistake"), b.game(), "Unsupported");
            assert Offload.archived(t).isEmpty() && list(t).size()==2;
            var c = apply(t, sample(root, "cold3", "mods/shared.jar"), b.game());
            assert list(t).size()==2 && pointed(t,ACTIVE,list(t)).equals(c);
            var cold = Offload.archived(t).getFirst();
            assert cold.archived() && cold.hash().equals(a.hash()) && !Files.exists(a.dir());
            assert !Files.exists(cold.game().resolve("mods/dependency.jar"));
            assert Files.readString(cold.game().resolve("mods/first.jar")).equals("cold1");
            assert Files.readString(cold.game().resolve("mods/personal.jar")).equals("extra");
            assert Files.readString(cold.game().resolve("saves/Cold/level.dat")).equals("original");
            if (!t.prism()) {
                String profiles = Files.readString(t.profiles());
                assert !profiles.contains(a.id()) && profiles.contains(b.id()) && profiles.contains("Personal");
            }
            var d = apply(t, sample(root, "cold4", "mods/last.jar"), c.game());
            assert list(t).containsAll(List.of(b,c,d)) && rollback(t).equals(b);
            assert Files.readString(b.game().resolve("saves/Cold/level.dat")).equals("new");
            for (var item : list(t)) Files.writeString(item.game().resolve("mods/dependency.jar"),"bad");
            try { Offload.restore(t, cold, s -> {}); throw new AssertionError("Restored invalid bytes"); }
            catch (IOException expected) { assert expected.getMessage().contains("Missing verified copy"); }
            assert !Files.exists(a.dir()) && pointed(t,ACTIVE,list(t)).equals(b);
            Files.writeString(d.game().resolve("mods/dependency.jar"), "mod");
            var restored = apply(t, first, null);
            assert restored.equals(a) && Offload.archived(t).isEmpty();
            assert Files.readString(a.game().resolve("mods/dependency.jar")).equals("mod");
            assert Files.readString(a.game().resolve("saves/Cold/level.dat")).equals("original");
            assert Files.readString(a.game().resolve("options.txt")).equals("keys");
            assert pointed(t,ACTIVE,list(t)).equals(a);
            Files.writeString(c.dir().resolve(".keep"),"");
            if (!Target.WIN) Files.createSymbolicLink(d.game().resolve("mods/linked.jar"), seed);
            apply(t, sample(root, "cold5", "mods/last.jar"), a.game());
            assert list(t).containsAll(List.of(a,b,c));
            var archived = Offload.archived(t).getFirst();
            assert archived.id().equals(d.id());
            if (!Target.WIN) assert Files.isSymbolicLink(archived.game().resolve("mods/linked.jar"));
            Target busy = new Target(t.root(), t.profiles(), () -> true);
            try { Offload.restore(busy, archived, s -> {}); throw new AssertionError("Restored during play"); }
            catch (IOException expected) { assert expected.getMessage().contains("Close Minecraft"); }
            assert Offload.restore(t,archived,s -> {}).equals(d);
            // Once this version leaves the pack, the last original bytes stay in cold storage.
            var last = list(t).stream().filter(i -> i.title().endsWith("cold5")).findFirst().orElseThrow();
            Files.writeString(last.game().resolve("mods/legacy.jar"),"legacy");
            Files.writeString(d.game().resolve("mods/legacy.jar"),"legacy");
            var e = apply(t, sample(root, "cold6", "mods/latest.jar"), d.game());
            var older = Offload.archived(t).stream().filter(i -> i.id().equals(last.id())).findFirst().orElseThrow();
            assert Files.readString(older.game().resolve("mods/legacy.jar")).equals("legacy");
            assert list(t).containsAll(List.of(b,c,d,e));
            // No cleanup through an untrusted manifest or a custom official launcher entry.
            Files.writeString(d.dir().resolve(Delivery.INDEX), "{}");
            if (!t.prism()) Files.writeString(t.profiles(), Files.readString(t.profiles()).replace(e.title(), "My profile"));
            apply(t, sample(root, "cold7", "mods/next.jar"), null);
            apply(t, sample(root, "cold8", "mods/next.jar"), null);
            assert list(t).contains(d);
            if (!t.prism()) assert list(t).contains(e) && Files.readString(t.profiles()).contains("My profile");
        }
        System.out.println("PASS official + Prism offload, rollback, pins, failed update, corrupt restore and player data");
    }
}

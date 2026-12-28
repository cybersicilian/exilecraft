import com.cybersicilian.exile_core.client.perf.ModelFile;
import com.cybersicilian.exile_core.client.perf.ModelFiles;
import com.cybersicilian.exile_core.mixin.compat.modernfix.ResourceAccess;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.resources.*;

/** Verify overlay selection, collisions, exceptions and retained snapshot isolation. */
public final class CheckModelLookup {
    private static ResourceLocation id(String ns, String name) {
        return ResourceLocation.fromNamespaceAndPath(ns, "models/" + name + ".json");
    }

    private static String read(Resource resource) throws Exception {
        try (var in = resource.open()) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void states(FallbackResourceManager manager, Path root) throws Exception {
        var listing = manager.listResourceStacks("blockstates", k -> k.getPath().endsWith(".json"));
        var names = new HashSet<>(listing.keySet());
        var small = Set.copyOf(names);
        check(small.size() == 2 && ModelFiles.compactStates(small) == small);
        for (int i = 0; i < 4100; i++) names.add(ResourceLocation.parse("other:blockstates/sub/" + i + ".json"));
        var first = ResourceLocation.parse("n:blockstates/aan.json");
        var other = ResourceLocation.parse("n:blockstates/ac0.json");
        check(first.hashCode() == other.hashCode());
        var frozen = Set.copyOf(names);
        var packed = ModelFiles.compactStates(frozen);
        check(packed != frozen && Arrays.equals(packed.toArray(), frozen.toArray()));
        check(packed.parallelStream().allMatch(k -> packed.contains(k) && frozen.contains(k)));
        check(!packed.contains(ResourceLocation.parse("other:blockstates/aan.json")) && !packed.contains(id("n", "aan")));
        try { packed.remove(first); throw new AssertionError(); }
        catch (UnsupportedOperationException expected) {}
        for (var id : packed) {
            if (!id.getNamespace().equals("n")) continue;
            var stack = manager.getResourceStack(id);
            String suffix = id.equals(first) ? "" : "2";
            check(stack.size() == 2 && read(stack.getFirst()).equals("a" + suffix)
                    && read(stack.getLast()).equals("b" + suffix));
        }
        Files.delete(root.resolve(first.getPath()));
        var fresh = manager.getResourceStack(first);
        check(fresh.size() == 1 && read(fresh.getFirst()).equals("a"));
        names.add(id("n", "wrong_folder"));
        var mixed = Set.copyOf(names);
        check(ModelFiles.compactStates(mixed) == mixed);
    }

    public static void main(String[] args) throws Exception {
        boolean enabled = Boolean.parseBoolean(args[0]);
        Path dir = Files.createTempDirectory(Path.of("."), "packs");
        var manager = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "n");
        for (String label : List.of("a", "b")) {
            Path root = dir.resolve(label);
            manager.push(new PathPackResources(new PackLocationInfo(label, null, null, Optional.empty()), root));
            Path states = Files.createDirectories(root.resolve("assets/n/blockstates"));
            Files.writeString(states.resolve("aan.json"), label);
            Files.writeString(states.resolve("ac0.json"), label + "2");
            Path models = Files.createDirectories(root.resolve("assets/n/models"));
            Files.writeString(models.resolve("aan.json"), label);
            Files.writeString(models.resolve("ac0.json"), label + "2");
            Files.writeString(models.resolve("meta.json"), "metadata");
            Files.writeString(models.resolve("meta.json.mcmeta"), "{}");
        }
        states(manager, dir.resolve("b/assets/n"));
        var source = new HashMap<>(manager.listResources("models", k -> k.getPath().endsWith(".json")));
        var first = id("n", "aan");
        var other = id("n", "ac0");
        check(first.hashCode() == other.hashCode());
        var selected = source.get(first).source();
        check(selected.packId().equals("b"));
        var stream = ((ResourceAccess) source.get(first)).exile$modelStream();
        check((stream instanceof ModelFile) == enabled);
        Path base = dir.resolve("b/assets/n");
        for (int i = 0; i < 5000; i++) {
            var key = id("n", "sub/" + i);
            source.put(key, new Resource(selected, new ModelFile(base, key.getPath()), ResourceMetadata.EMPTY_SUPPLIER));
        }
        var special = List.of("block/a/b", "item/a/b", "block/", "item/", "block", "itemized/q", "", "blocks/foo");
        for (String name : special) {
            var key = id("n", name);
            source.put(key, new Resource(selected, new ModelFile(base, key.getPath()), ResourceMetadata.EMPTY_SUPPLIER));
        }
        var custom = new Resource(selected, () -> new ByteArrayInputStream(new byte[]{42}));
        var secondNs = id("other", "aan");
        source.put(secondNs, custom);
        var frozen = Map.copyOf(source);
        var table = ModelFiles.compact(frozen);
        check(table != frozen && table.size() == frozen.size());
        check(Arrays.equals(table.keySet().toArray(), frozen.keySet().toArray()));
        for (String name : special) {
            var key = id("n", name);
            var file = (ModelFile) ((ResourceAccess) table.get(key)).exile$modelStream();
            check(file.path().equals(key.getPath()) && file.root() == base);
        }
        check(!table.containsKey(id("n", "block/a")) && !table.containsKey(id("n", "other/a/b")));
        check(table.get(secondNs) == custom && table.get(id("n", "meta")) == frozen.get(id("n", "meta")));
        check(table.get(first).source() == selected && read(table.get(first)).equals("b"));
        check(read(table.get(other)).equals("b2") && table.get(id("unknown", "aan")) == null);
        check(!table.containsKey(id("n", "missing")) && !table.containsKey("wrong"));
        check(table.keySet().parallelStream().allMatch(k -> table.get(k).source() == selected));
        try { table.keySet().remove(first); throw new AssertionError(); }
        catch (UnsupportedOperationException expected) {}
        Files.writeString(base.resolve(first.getPath()), "changed");
        check(read(table.get(first)).equals("changed"));
        Files.delete(base.resolve(first.getPath()));
        try (var ignored = table.get(first).open()) { throw new AssertionError(); }
        catch (NoSuchFileException expected) {}
        var fresh = manager.listResources("models", k -> k.getPath().endsWith(".json"));
        check(read(fresh.get(first)).equals("a") && table.get(first).source() == selected);
        var small = Map.copyOf(fresh);
        check(ModelFiles.compact(small) == small);
        System.out.println("PASS state stacks, overlay, collisions, metadata, concurrency, reload and deletion. modelPaths=" + enabled);
    }
}

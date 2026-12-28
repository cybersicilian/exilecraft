import com.cybersicilian.exile_core.client.perf.ModelFiles;
import java.lang.management.ManagementFactory;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import punchy.client.render.ToolTuning;
import punchy.client.renderer.layer.VanillaFirstPersonItemLayer.ToolKind;

/** Java 21 replay. Input manifests contain IDs only. Hold registry keys throughout and rebuild rules at each comparison. */
public final class CheckPathHeap {
    private static final Map<ResourceLocation, Holder.Reference<Object>> registry = new HashMap<>();
    private static final List<ResourceLocation> generated = new ArrayList<>();
    private static Set<ResourceLocation> states;
    private static Method exact;

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static ResourceLocation reuse(ResourceLocation id, Holder.Reference<?> holder) throws Exception {
        return (ResourceLocation) exact.invoke(null, id, holder);
    }

    private static void setup() throws Exception {
        var type = Class.forName("com.cybersicilian.exile_core.mixin.compat.punchy.CompactTuningMixin");
        exact = type.getDeclaredMethod("exile$exactId", ResourceLocation.class, Holder.Reference.class);
        exact.setAccessible(true);
        var registryKey = ResourceKey.<Object>createRegistryKey(ResourceLocation.parse("bench:item"));
        for (String name : Files.readAllLines(Path.of("items.txt"))) {
            var id = ResourceLocation.parse(name);
            registry.put(id, Holder.Reference.createStandAlone(null, ResourceKey.create(registryKey, id)));
        }
        var key = registry.keySet().iterator().next();
        var alias = ResourceLocation.parse("bench:alias");
        check(reuse(alias, null) == alias && reuse(alias, registry.get(key)) == alias);
        check(reuse(ResourceLocation.parse(key.toString()), registry.get(key)) == key);
    }

    private static void loadRules(boolean share) throws Exception {
        ToolTuning.clearSpecifics();
        var pose = new ToolTuning.Profile(1, 2, 3, 4, 5, 6, 7);
        for (var key : registry.keySet()) {
            var id = ResourceLocation.parse(key.toString());
            check(id != key);
            if (share) id = reuse(id, registry.get(id));
            ToolTuning.applySpecific(id, ToolKind.BLOCK, null, pose, pose.mirror());
        }
        var field = ToolTuning.class.getDeclaredField("ITEM_SPECIFICS");
        field.setAccessible(true);
        var rules = (Map<?, ?>) field.get(null);
        check(rules.keySet().equals(registry.keySet()));
        for (var id : rules.keySet()) check((registry.get(id).key().location() == id) == share);
    }

    private static void loadStates() throws Exception {
        // Model sharing with Moonlight’s generated pack, even after the listing is replaced.
        generated.clear();
        var all = new HashSet<ResourceLocation>();
        Map<String, String> namespaces = new HashMap<>();
        for (String line : Files.readAllLines(Path.of("states.txt"))) {
            int colon = line.indexOf(':');
            String ns = namespaces.computeIfAbsent(line.substring(0, colon), k -> k);
            var id = ResourceLocation.fromNamespaceAndPath(ns, line.substring(colon + 1));
            if (ns.equals("everycomp")) generated.add(id);
            all.add(id);
        }
        states = Set.copyOf(all);
    }

    private static void pack() {
        var old = states;
        states = ModelFiles.compactStates(old);
        check(states != old && old.equals(states) && states.equals(old));
        check(Arrays.equals(old.toArray(), states.toArray()));
    }

    private static long used() throws Exception {
        var memory = ManagementFactory.getMemoryMXBean();
        for (int i = 0; i < 5; i++) {
            System.gc();
            Thread.sleep(175);
        }
        return memory.getHeapMemoryUsage().getUsed();
    }

    public static void main(String[] args) throws Exception {
        setup();
        loadRules(false);
        loadStates();
        pack();
        loadRules(true);
        for (int i = 0; i < 4; i++) {
            loadRules(false);
            loadStates();
            long a = used();
            if (i % 2 == 0) pack(); else loadRules(true);
            long b = used();
            if (i % 2 == 0) loadRules(true); else pack();
            long c = used();
            System.out.printf("trial=%d states=%d pinned=%d items=%d before=%d half=%d after=%d stateMiB=%.3f ruleMiB=%.3f totalMiB=%.3f%n",
                    i, states.size(), generated.size(), registry.size(), a, b, c,
                    (i % 2 == 0 ? a-b : b-c) / 1048576., (i % 2 == 0 ? b-c : a-b) / 1048576., (a-c) / 1048576.);
        }
    }
}

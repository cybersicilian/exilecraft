import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlFormat;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.zip.ZipFile;
import mod.azure.azurelib.common.animation.cache.AzBakedAnimationCache;
import mod.azure.azurelib.common.model.cache.AzBakedModelCache;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** One isolated AzureLib 3.2.10 replay per JVM. See docs/memory-budget.md for the logger fixture. */
public final class ReplayAzureCache {
    private static final List<ZipFile> OPEN = new ArrayList<>();
    private static final Map<ResourceLocation, Resource> ASSETS = new LinkedHashMap<>();
    private static Map<ResourceLocation, ?> animations, models;

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static void load(Path path) throws Exception {
        var zip = new ZipFile(path.toFile());
        var toml = zip.getEntry("META-INF/neoforge.mods.toml");
        if (toml == null) {
            zip.close();
            return;
        }
        String namespace;
        try (var in = zip.getInputStream(toml)) {
            namespace = TomlFormat.instance().createParser().parse(in).<List<Config>>get("mods").getFirst().get("modId");
        }
        var source = (PackResources) Proxy.newProxyInstance(ReplayAzureCache.class.getClassLoader(),
                new Class<?>[]{PackResources.class}, (proxy, method, args) -> {
                    if (method.getName().equals("packId")) return "mod/" + namespace;
                    throw new UnsupportedOperationException(method.getName());
                });
        boolean keep = false;
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            String file = entry.getName();
            if (!file.startsWith("assets/") || !file.endsWith(".json")) continue;
            var parts = file.split("/", 3);
            if (parts.length != 3 || !(parts[2].startsWith("geo/") || parts[2].startsWith("animations/"))) continue;
            var id = ResourceLocation.tryBuild(parts[1], parts[2]);
            if (id == null) continue;
            ASSETS.put(id, new Resource(source, () -> zip.getInputStream(entry)));
            keep = true;
        }
        if (keep) OPEN.add(zip);
        else zip.close();
    }

    @SuppressWarnings("unchecked") // ResourceManager.listResources declares Predicate<ResourceLocation>.
    private static ResourceManager manager() throws Exception {
        var filter = Class.forName("com.cybersicilian.exile_core.mixin.perf.CompactGeometryMixin")
                .getDeclaredMethod("exile$singleGeometryCache", Map.class);
        filter.setAccessible(true);
        return (ResourceManager) Proxy.newProxyInstance(ReplayAzureCache.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getResourceOrThrow")) return ASSETS.get(args[0]);
                    if (!method.getName().equals("listResources")) throw new UnsupportedOperationException(method.getName());
                    String prefix = args[0] + "/";
                    var predicate = (Predicate<ResourceLocation>) args[1];
                    var list = new LinkedHashMap<ResourceLocation, Resource>();
                    ASSETS.forEach((id, res) -> {
                        if (id.getPath().startsWith(prefix) && predicate.test(id)) list.put(id, res);
                    });
                    var kept = (Map<?, ?>) filter.invoke(null, list);
                    System.out.printf("%s %d -> %d%n", prefix, list.size(), kept.size());
                    return kept;
                });
    }

    public static void main(String[] args) throws Exception {
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) load(path);
        }
        var manager = manager();
        long start = used();
        animations = AzBakedAnimationCache.getInstance().loadAnimations(Runnable::run, manager).join();
        models = AzBakedModelCache.getInstance().loadModels(Runnable::run, manager).join();
        long delta = used() - start;
        for (var zip : OPEN) zip.close();
        for (var cache : List.of(animations, models)) {
            if (cache.keySet().stream().noneMatch(id -> id.getNamespace().equals("mobs_of_mythology")))
                throw new AssertionError("Missing AzureLib consumer");
        }
        System.out.printf("Retained %.2f MiB%n", delta / 1048576.);
    }
}

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipInputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;

/** Check the AzureLib filter against installed classes and simulated pack overrides before a pack change. */
public final class CheckGeometryBudget {
    private static final Set<String> consumers = new TreeSet<>();
    private static final Set<String> owners = new TreeSet<>();
    private static int archives;

    private static void inspect(ZipInputStream zip, String archive) throws IOException {
        archives++;
        for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
            String path = entry.getName();
            if (path.endsWith(".jar")) {
                try (var nested = new ZipInputStream(new java.io.ByteArrayInputStream(zip.readAllBytes()))) {
                    inspect(nested, archive + "/" + path);
                }
            } else if (path.endsWith(".class") && !path.startsWith("mod/azure/azurelib/")
                    && !path.equals("com/cybersicilian/exile_core/mixin/perf/CompactGeometryMixin.class")) {
                String bytes = new String(zip.readAllBytes(), StandardCharsets.ISO_8859_1);
                if (bytes.contains("mod/azure/azurelib/") || bytes.contains("mod.azure.azurelib.")) consumers.add(archive);
            } else if (path.startsWith("assets/") && path.endsWith(".json")) {
                var parts = path.split("/", 4);
                if (parts.length == 4 && (parts[2].equals("animations") || parts[2].equals("geo"))) owners.add(parts[1]);
            }
        }
    }

    private static Resource resource(String packId) {
        var source = (PackResources) Proxy.newProxyInstance(CheckGeometryBudget.class.getClassLoader(),
                new Class<?>[]{PackResources.class}, (proxy, method, args) -> {
                    if (method.getName().equals("packId")) return packId;
                    throw new UnsupportedOperationException(method.getName());
                });
        return new Resource(source, InputStream::nullInputStream);
    }

    public static void main(String[] args) throws Exception {
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            for (var path : paths.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                try (var zip = new ZipInputStream(Files.newInputStream(path))) {
                    inspect(zip, path.getFileName().toString());
                }
            }
        }
        if (!consumers.equals(Set.of("mobs_of_mythology-neoforge-1.21.1-3.1.0.jar")))
            throw new AssertionError("Re-audit AzureLib consumers " + consumers);
        var filter = Class.forName("com.cybersicilian.exile_core.mixin.perf.CompactGeometryMixin")
                .getDeclaredMethod("exile$singleGeometryCache", Map.class);
        filter.setAccessible(true);
        var resources = new LinkedHashMap<ResourceLocation, Resource>();
        owners.add("unknown");
        for (var namespace : owners) {
            resources.put(ResourceLocation.fromNamespaceAndPath(namespace, "geo/test.json"), resource("mod/" + namespace));
            resources.put(ResourceLocation.fromNamespaceAndPath(namespace, "animations/test.json"), resource("file/custom.zip"));
        }
        var original = Map.copyOf(resources);
        var kept = (Map<?, ?>) filter.invoke(null, resources);
        if (!original.equals(resources)) throw new AssertionError("Edited the source map");
        for (var entry : original.entrySet()) {
            var id = entry.getKey();
            if (id.getPath().startsWith("animations/") || Set.of("unknown", "azurelib", "mobs_of_mythology").contains(id.getNamespace())) {
                if (kept.get(id) != entry.getValue()) throw new AssertionError("Lost " + id);
            }
        }
        for (String name : Set.of("exile_frontier", "exile_core", "ars_nouveau", "mowziesmobs")) {
            var id = ResourceLocation.fromNamespaceAndPath(name, "geo/test.json");
            if (!original.containsKey(id) || kept.containsKey(id)) throw new AssertionError("Expected to skip " + id);
        }
        System.setProperty("exilecraft.keepAzureCopies", "true");
        if (filter.invoke(null, resources) != resources) throw new AssertionError("Opt-out ignored");
        System.out.printf("PASS %d archives, %d namespaces including unknown, %s%n", archives, owners.size(), consumers);
    }
}

import com.cybersicilian.exile_core.client.optional.PunchyGeometry;
import com.cybersicilian.exile_core.client.perf.InstalledAssets;
import com.google.gson.JsonObject;
import com.sun.management.ThreadMXBean;
import java.io.ByteArrayInputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.zip.ZipFile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import punchy.client.model.BedrockGeoModel;
import punchy.client.model.ResourcePackGeoRegistry;

/** Offline comparison against Punchy's real loader, including the public direct lookup API. */
public final class CheckPunchyGeometry {
    private static final ThreadMXBean BEAN = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static final Map<ResourceLocation, Resource> ASSETS = new LinkedHashMap<>();
    private static final List<ZipFile> OPEN = new ArrayList<>();
    private static Method parse;
    private static PunchyGeometry deferred;
    private static int reads, filtered;

    private static long used() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static long allocated() {
        return BEAN.getThreadAllocatedBytes(Thread.currentThread().threadId());
    }

    private static void index(Path file) throws Exception {
        var zip = new ZipFile(file.toFile());
        var ns = InstalledAssets.namespace(zip);
        String root = "assets/" + ns + "/";
        var pack = InstalledAssets.pack("mod/" + ns);
        var entries = zip.entries();
        boolean keep = false;
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            var name = entry.getName();
            if (!name.startsWith(root) || !name.endsWith(".geo.json")) continue;
            var id = ResourceLocation.tryBuild(ns, name.substring(root.length()));
            if (id == null || !id.getPath().startsWith("geo/")) continue;
            ASSETS.put(id, new Resource(pack, () -> {
                reads++;
                return zip.getInputStream(entry);
            }));
            keep = true;
        }
        if (keep) OPEN.add(zip);
        else zip.close();
    }

    private static BedrockGeoModel parse(JsonObject json) {
        try {
            return (BedrockGeoModel) parse.invoke(null, json);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static ResourceManager manager(boolean candidate, boolean mappings) {
        return (ResourceManager) Proxy.newProxyInstance(CheckPunchyGeometry.class.getClassLoader(),
                new Class<?>[]{ResourceManager.class}, (proxy, method, args) -> {
                    if (!method.getName().equals("listResources")) throw new AssertionError(method);
                    var filter = (Predicate<ResourceLocation>) args[1];
                    if (args[0].equals("punchy")) {
                        var id = ResourceLocation.parse("test:punchy/gear/rp_geo_map.json");
                        assert filter.test(id);
                        return mappings ? Map.of(id, ASSETS.values().iterator().next()) : Map.of();
                    }
                    assert args[0].equals("geo");
                    var all = new LinkedHashMap<ResourceLocation, Resource>();
                    ASSETS.forEach((id, res) -> { if (filter.test(id)) all.put(id, res); });
                    filtered = all.size();
                    if (!candidate) return all;
                    deferred = new PunchyGeometry();
                    return deferred.defer(all, (ResourceManager) proxy, CheckPunchyGeometry::parse);
                });
    }

    private static void controls() {
        var id = ResourceLocation.parse("example:geo/test.geo.json");
        var n = new AtomicInteger();
        var bad = new Resource(InstalledAssets.pack("mod/example"), () -> {
            n.incrementAndGet();
            return new ByteArrayInputStream(new byte[]{'{'});
        });
        var all = Map.of(id, bad);
        var manager = manager(false, false);
        var cache = new PunchyGeometry();
        assert cache.defer(all, manager(false, true), CheckPunchyGeometry::parse) == all;
        System.setProperty("exilecraft.eagerPunchyGeometry", "true");
        assert cache.defer(all, manager, CheckPunchyGeometry::parse) == all;
        System.clearProperty("exilecraft.eagerPunchyGeometry");
        System.setProperty("exilecraft.optimize.punchyGeometry", "false");
        assert cache.defer(all, manager, CheckPunchyGeometry::parse) == all;
        System.clearProperty("exilecraft.optimize.punchyGeometry");
        var custom = new Resource(InstalledAssets.pack("file/custom"), bad::open);
        assert cache.defer(Map.of(id, custom), manager, CheckPunchyGeometry::parse).get(id) == custom;
        assert cache.defer(all, manager, CheckPunchyGeometry::parse).isEmpty();
        assert cache.lookup(id) == null && cache.lookup(id) == null && n.get() == 1;
        assert new PunchyGeometry().lookup(id) == null;
    }

    private static void verify(Method load) throws Exception {
        load.invoke(null, manager(false, false));
        int count = 0;
        for (var id : ASSETS.keySet()) {
            var original = ResourcePackGeoRegistry.getGeoModel(id);
            var model = deferred.lookup(id);
            assert model == deferred.lookup(id);
            if (original == null) {
                assert model == null;
                continue;
            }
            assert model.getBones().keySet().equals(original.getBones().keySet());
            for (var bone : original.getBones().values()) {
                var other = model.getBones().get(bone.getName());
                assert java.util.Objects.equals(other.getParent(), bone.getParent());
                assert other.getPivot().equals(bone.getPivot()) && other.getRotation().equals(bone.getRotation());
                assert other.getLocalPivot().equals(bone.getLocalPivot());
                count++;
            }
        }
        assert reads == filtered * 2 && count == 19102;
        System.out.printf("PASS %d files, %d bones, custom packs, mappings, opt-out and cached misses%n", filtered, count);
    }

    public static void main(String[] args) throws Exception {
        if (!CheckPunchyGeometry.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        try (var paths = Files.list(Path.of(args[0], "mods"))) {
            for (var path : paths.sorted().filter(p -> p.toString().endsWith(".jar")).toList()) index(path);
        }
        parse = ResourcePackGeoRegistry.class.getDeclaredMethod("parseGeo", JsonObject.class);
        parse.setAccessible(true);
        var load = ResourcePackGeoRegistry.class.getDeclaredMethod("loadGeoModels", ResourceManager.class);
        load.setAccessible(true);
        controls();
        boolean candidate = !args[1].equals("baseline");
        var manager = manager(candidate, false);
        long start = used();
        long allocated = allocated();
        load.invoke(null, manager);
        long bytes = allocated() - allocated;
        long retained = used() - start;
        System.out.printf("%s files=%d opened=%d allocated=%.2f MiB retained=%.2f MiB%n",
                args[1], filtered, reads, bytes / 1048576., retained / 1048576.);
        assert filtered == 812 && reads == (candidate ? 0 : filtered);
        if (args[1].equals("verify")) verify(load);
        for (var zip : OPEN) zip.close();
    }
}

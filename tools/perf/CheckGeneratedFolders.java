import com.cybersicilian.exile_core.client.optional.GeneratedFolders;
import com.sun.management.ThreadMXBean;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import net.mehvahdjukaar.moonlight.api.misc.ResourceLocationSearchTrie;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

/** Paired .7 Moonlight listings and lookups. No Minecraft process, saves or GPU. */
public final class CheckGeneratedFolders extends ClassLoader {
    static final String NAME = "net.mehvahdjukaar.moonlight.api.resources.pack.FastSearchPathPackResources";
    static final PackType TYPE = PackType.CLIENT_RESOURCES;
    static final ThreadMXBean BEAN = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    static final String[] NAMESPACES = {"everycomp", "kaleidoscope_cookery"};
    static Object pinned;
    final Class<?> pack;

    CheckGeneratedFolders(IMixinTransformer transformer) throws Exception {
        try (var in = getSystemResourceAsStream(NAME.replace('.', '/') + ".class")) {
            byte[] bytes = in.readAllBytes();
            if (transformer != null) bytes = transformer.transformClassBytes(NAME, NAME, bytes);
            pack = defineClass(NAME, bytes, 0, bytes.length);
        }
    }

    PackResources load(Path path) throws Exception {
        return (PackResources) pack.getConstructors()[0].newInstance(null, path, TYPE);
    }

    ResourceLocationSearchTrie index(PackResources resources) throws Exception {
        var field = pack.getDeclaredField("searchTrie");
        field.setAccessible(true);
        return (ResourceLocationSearchTrie) field.get(resources);
    }

    static long heap() {
        for (int i = 0; i < 4; i++) {
            System.gc();
        }
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    static Map<ResourceLocation, IoSupplier<InputStream>> listing(PackResources pack) {
        var files = new LinkedHashMap<ResourceLocation, IoSupplier<InputStream>>();
        for (String ns : NAMESPACES) pack.listResources(TYPE, ns, "", files::put);
        return files;
    }

    static long lookup(PackResources pack, List<ResourceLocation> sample) {
        long tid = Thread.currentThread().threadId();
        long before = BEAN.getThreadAllocatedBytes(tid);
        for (var id : sample) {
            if (pack.getResource(TYPE, id) == null) throw new AssertionError(id);
        }
        return BEAN.getThreadAllocatedBytes(tid) - before;
    }

    void compare(CheckGeneratedFolders fast, Path root) throws Exception {
        var left = load(root);
        var right = fast.load(root);
        var old = index(left);
        var fresh = fast.index(right);
        assert fresh instanceof GeneratedFolders;
        assert left.getNamespaces(TYPE).equals(right.getNamespaces(TYPE));
        var folders = new TreeSet<String>(List.of("", "/", "everycomp/bogus", "everycomp/models/bloc"));
        var a = listing(left);
        var b = listing(right);
        assert a.size() > 100000 && List.copyOf(a.keySet()).equals(List.copyOf(b.keySet()));
        long bytes = 0;
        for (var file : a.entrySet()) {
            var id = file.getKey();
            String folder = ResourceLocationSearchTrie.getResPath(id);
            while (folders.add(folder) && folder.contains("/")) folder = folder.substring(0, folder.lastIndexOf('/'));
            try (var one = file.getValue().get(); var two = b.get(id).get()) {
                byte[] expected = one.readAllBytes();
                if (!Arrays.equals(expected, two.readAllBytes())) throw new AssertionError(id);
                bytes += expected.length;
            }
        }
        for (var folder : folders) {
            var expected = List.copyOf(old.search(folder));
            assert expected.equals(List.copyOf(fresh.search(folder))) : folder;
            if (!folder.isEmpty()) assert expected.equals(List.copyOf(fresh.search(folder + "/"))) : folder;
        }
        var sample = new ArrayList<ResourceLocation>();
        int i = 0;
        for (var id : a.keySet()) if (i++ % 97 == 0) sample.add(id);
        assert right.getResource(TYPE, ResourceLocation.parse("everycomp:models/item/no_such_file.json")) == null;
        assert right.getResource(PackType.SERVER_DATA, sample.getFirst()) == null;
        lookup(left, sample.subList(0, 10));
        lookup(right, sample.subList(0, 10));
        System.out.printf("%d files %d bytes %d folders, %d lookups allocated MiB %.2f -> %.2f%n",
                a.size(), bytes, folders.size(), sample.size(), lookup(left, sample)/1048576., lookup(right, sample)/1048576.);
    }

    void retained(Path path, String label) throws Exception {
        pinned = null;
        long before = heap();
        var resources = load(path);
        pinned = resources;
        long index = heap() - before;
        long cpu = BEAN.getCurrentThreadCpuTime();
        pinned = List.of(resources, listing(resources));
        long listingCpu = BEAN.getCurrentThreadCpuTime() - cpu;
        System.out.printf("%s index %.2f MiB, with listing %.2f MiB, listing %.1f ms CPU%n",
                label, index / 1048576., (heap()-before)/1048576., listingCpu / 1e6);
    }

    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("folders.json");
        var stock = new CheckGeneratedFolders(null);
        var changed = new CheckGeneratedFolders(transformer);
        var path = Path.of(args[0], "dynamic-resource-pack-cache", "everycomp-dynamic_resources");
        var tiny = new ResourceLocationSearchTrie();
        assert GeneratedFolders.freeze(tiny) == tiny;
        if (args.length == 1) {
            System.setProperty("exilecraft.optimize.generatedNames", "true");
            stock.compare(changed, path);
            stock.retained(path, "original");
            return;
        }
        boolean packed = Boolean.parseBoolean(args[1]);
        System.setProperty("exilecraft.optimize.generatedNames", Boolean.toString(packed));
        changed.retained(path, "warmup");
        changed.retained(path, packed ? "packed names" : "shared folders");
    }
}

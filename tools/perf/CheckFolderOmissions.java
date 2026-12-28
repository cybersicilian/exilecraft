import com.cybersicilian.exile_core.client.optional.GeneratedFolders;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import net.mehvahdjukaar.moonlight.api.misc.ResourceLocationSearchTrie;
import net.minecraft.resources.ResourceLocation;

/** Measure the folder index alone with a family of generated names omitted. No game or pack writes. */
public final class CheckFolderOmissions {
    private static final Set<String> MACAW = Set.of("mcb", "mcd", "mcf", "mcfur", "mcl", "mcp", "mcr", "mct", "mcw", "mws");
    private static final List<String> NAMES = new ArrayList<>();
    private static ResourceLocationSearchTrie pinned;

    private static long used() {
        ManagementFactory.getMemoryMXBean();
        for (int i = 0; i < 3; i++) System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static ResourceLocationSearchTrie replay(Set<String> excluded) {
        var original = new ResourceLocationSearchTrie();
        for (String name : NAMES) {
            String[] parts = name.split("/", 4);
            int index = parts[0].equals("blockstates") ? 1 : 2;
            if (parts.length > index && excluded.contains(parts[index])) continue;
            // Derive a fresh path like Moonlight. Do not pin the measured string via NAMES.
            String path = new String(name.toCharArray());
            var id = ResourceLocation.tryBuild("everycomp", path);
            if (id != null) original.insert(id);
        }
        return GeneratedFolders.freeze(original);
    }

    private static long measure(String label, Set<String> excluded) {

        pinned = replay(excluded);
        long bytes = used();
        assert pinned instanceof GeneratedFolders;
        System.out.printf("%s %d IDs process heap %.2f MiB%n", label, pinned.search("everycomp").size(), bytes / 1048576.);
        return bytes;
    }

    public static void main(String[] args) throws Exception {
        var root = Path.of(args[0], "dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp");
        try (var paths = Files.find(root, Integer.MAX_VALUE, (file, attrs) -> attrs.isRegularFile())) {
            paths.map(root::relativize).map(p -> p.toString().replace('\\', '/')).forEach(NAMES::add);
        }
        assert NAMES.size() > 100000;
        var excluded = switch (args[1]) {
            case "all" -> Set.<String>of();
            case "handcrafted" -> Set.of("hc");
            case "macaw" -> MACAW;
            default -> throw new IllegalArgumentException(args[1]);
        };
        Collections.sort(NAMES);
        long base = used();
        long total = measure(args[1], excluded);
        System.out.printf("additional heap %.2f MiB%n", (total-base) / 1048576.);
    }
}

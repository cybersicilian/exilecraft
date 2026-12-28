package lab.exile;

import com.google.common.cache.Cache;
import it.unimi.dsi.fastutil.Pair;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.Lock;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.client.resources.model.BlockStateModelLoader.LoadedJson;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Optional offline Tester helper for #3709. Never put this in a shipped mod or a timed run. */
public final class FurnitureProbe {
    private FurnitureProbe() {}

    private static final Pattern DRY = Pattern.compile("(^|,)waterlogged=false(?=,|$)");
    private static final Pattern COLOR = Pattern.compile("(?:^|,)color=([^,]+)");
    private static final Set<String> PALETTE = Set.of("none", "black", "white", "red", "blue");

    static final class Counts {
        int keys, excluded, pairs, different, unsupported, equal, overlap, sameModel, sameList, sameVariant, sameId;

        void inspect(Map<String, ?> variants) {
            keys += variants.size();
            for (var entry : variants.entrySet()) {
                String key = entry.getKey();
                var color = COLOR.matcher(key);
                boolean cut = color.find() && !PALETTE.contains(color.group(1));
                if (cut) excluded++;
                var dry = DRY.matcher(key);
                if (!dry.find()) continue;
                Object other = variants.get(dry.replaceFirst("$1waterlogged=true"));
                if (other == null) continue;
                pairs++;
                if (!(entry.getValue() instanceof MultiVariant a) || !(other instanceof MultiVariant b)
                        || !plain(a) || !plain(b)) {
                    unsupported++;
                    continue;
                }
                // Vanilla equality includes ordered IDs, rotations, UV lock and weights.
                if (!a.equals(b)) {
                    different++;
                    continue;
                }
                equal++;
                if (cut) overlap++;
                if (a == b) sameModel++;
                if (a.getVariants() == b.getVariants()) sameList++;
                Variant left = a.getVariants().getFirst(), right = b.getVariants().getFirst();
                if (left == right) sameVariant++;
                if (left.getModelLocation() == right.getModelLocation()) sameId++;
            }
        }

        private static boolean plain(MultiVariant model) {
            return model.getClass() == MultiVariant.class && model.getVariants().size() == 1
                    && model.getVariants().getFirst().getClass() == Variant.class;
        }

        @Override public String toString() {
            return "keys=" + keys + " pairs=" + pairs + " unsupported=" + unsupported
                    + " different=" + different + " equal=" + equal + " sameModel=" + sameModel
                    + " sameList=" + sameList + " sameVariant=" + sameVariant + " sameId=" + sameId
                    + " paletteExcluded=" + excluded + " overlap=" + overlap;
        }
    }

    /** One fresh file outside measured windows. Never truncate an earlier sample. */
    public static void census(Path path) throws IOException {
        try (var out = Files.newBufferedWriter(path, StandardOpenOption.CREATE_NEW)) {
            out.write("block\tstates\n");
            for (var block : BuiltInRegistries.BLOCK) {
                out.write(BuiltInRegistries.BLOCK.getKey(block) + "\t"
                        + block.getStateDefinition().getPossibleStates().size() + "\n");
            }
        }
    }

    static boolean furniture(ResourceLocation id) {
        return id.getNamespace().equals("everycomp") && id.getPath().startsWith("hc/");
    }

    // ModernFix 5.28.0. Reject missing or ambiguous members, including unexpected mixin renames.
    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        var matches = java.util.Arrays.stream(owner.getClass().getDeclaredFields())
                .filter(f -> f.getName().equals(name) || f.getName().endsWith("$" + name)).toList();
        if (matches.size() != 1) throw new NoSuchFieldException(name);
        var field = matches.getFirst();
        field.setAccessible(true);
        return java.util.Objects.requireNonNull(field.get(owner), name);
    }

    /** Call on the client thread after reload completion. Only inspect existing entries.
     * No getModel, no LRU get, no forced load. A failure or a busy lock is a missing sample. */
    public static String snapshot(Object bakery) {
        try {
            var lock = (Lock) field(bakery, "modelBakeryLock");
            if (!lock.tryLock()) return "unavailable=busy";
            try {
                var loader = field(bakery, "dynamicLoader");
                var definitions = (Cache<?, ?>) field(loader, "cachedBlockModelDefs");
                var raw = (Map<?, ?>) field(bakery, "mfix$rawTopLevelModels");
                var baked = (Map<?, ?>) field(bakery, "bakedTopLevelModels");
                return inspect(definitions.asMap(), raw, baked);
            } finally {
                lock.unlock();
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            return "unavailable=" + error;
        }
    }

    private static String inspect(Map<?, ?> definitions, Map<?, ?> raw, Map<?, ?> baked) {
        var byPack = new java.util.TreeMap<String, Counts>();
        int multipart = 0, files = 0;
        for (var row : definitions.entrySet()) {
            var key = (Pair<?, ?>) row.getKey();
            if (!furniture((ResourceLocation) key.right())) continue;
            var definition = (BlockModelDefinition) row.getValue();
            if (definition.isMultiPart()) {
                multipart++;
                continue;
            }
            files++;
            var source = ((LoadedJson) key.left()).source();
            byPack.computeIfAbsent(source, ignored -> new Counts()).inspect(definition.getVariants());
        }
        var top = new Counts();
        group(raw).values().forEach(top::inspect);
        int pairs = 0, same = 0;
        for (var block : group(baked).values()) {
            for (var entry : block.entrySet()) {
                var dry = DRY.matcher(entry.getKey());
                if (!dry.find()) continue;
                Object wet = block.get(dry.replaceFirst("$1waterlogged=true"));
                if (wet != null) {
                    pairs++;
                    if (wet == entry.getValue()) same++;
                }
            }
        }
        return "definitions=" + definitions.size() + " hcFiles=" + files + " multipart=" + multipart
                + " byPack=" + byPack + " rawSize=" + raw.size() + " hcRaw=[" + top + "]"
                + " bakedSize=" + baked.size() + " hcBakedPairs=" + pairs + " sameBaked=" + same;
    }

    private static Map<ResourceLocation, Map<String, Object>> group(Map<?, ?> source) {
        // Pair within a block in a private copy. LRUMap.get would change the eviction order.
        var blocks = new HashMap<ResourceLocation, Map<String, Object>>();
        for (var entry : source.entrySet()) {
            var key = (ModelResourceLocation) entry.getKey();
            if (furniture(key.id())) blocks.computeIfAbsent(key.id(), ignored -> new HashMap<>())
                    .put(key.variant(), entry.getValue());
        }
        return blocks;
    }
}

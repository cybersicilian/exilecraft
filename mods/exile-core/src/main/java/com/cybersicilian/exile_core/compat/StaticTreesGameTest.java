package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.HugeFungusConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * No static trees anywhere (README rule 1: Dynamic Trees owns trees; Ian, 30 Nov 2026: "dynamic trees EVERYWHERE").
 * After every biome modifier has run, no biome of the overworld, the Nether or a dimension whose woods are Exile Core's
 * species ({@link #DIMENSIONS}) may still place a tree feature (a {@link TreeConfiguration} or a huge fungus, nested in
 * selectors and random patches too), in whatever decoration step, unless the placed feature is in {@code #dynamictrees:feature_canceller_exclusions}, the pack's kept static trees. The rules are
 * {@code trees/exile_core/world_gen/feature_cancellers.json} and the {@code remove_static_trees} biome modifiers; this
 * proves they held for every biome the pack ships. Registered by {@link ExileCompat} only when Dynamic Trees is loaded.
 * {@code tools/pack-audit/static_trees.py} is the offline twin, and also sees mod tree types without a
 * {@link TreeConfiguration}, template pools and the recorded exceptions.
 */
@PrefixGameTestTemplate(false)
public final class StaticTreesGameTest {
    private static final TagKey<PlacedFeature> KEPT = TagKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "feature_canceller_exclusions"));
    /** The other dimensions whose biomes grow Exile Core's species (#812) or Dynamic Trees' (the sky isles), by biome namespace. */
    private static final Set<String> DIMENSIONS =
            Set.of("twilightforest", "aether", "undergarden", "deeperdarker", "exile_wilderness", "alexscaves", "the_sift", "fossilslegacy");
    /** Its Nether biomes keep trees of basalt (DESIGN-CALLS.md, the #812 audit). */
    private static final String INCENDIUM = "incendium";

    // #71. Only the two landmark sizes exceed DT's trunk width and use Wilderness felling.
    private static final Set<String> LANDMARKS = Set.of("exile_wilderness:redwood_great", "exile_wilderness:redwood_elder");

    private StaticTreesGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 20)
    public static void plantedTreesKeepTheirDimension(GameTestHelper h) {
        var queue = new HashMap<GlobalPos, int[]>();
        BlockPos pos = new BlockPos(17, 69, -32);
        var cursor = pos.mutable();
        StructureTrees.enqueue(queue, Level.OVERWORLD, cursor);
        StructureTrees.enqueue(queue, Level.NETHER, cursor);
        StructureTrees.enqueue(queue, Level.OVERWORLD, cursor);
        cursor.move(1, 0, 0);
        int[] surface = queue.remove(GlobalPos.of(Level.OVERWORLD, pos));
        int[] nether = queue.get(GlobalPos.of(Level.NETHER, pos));
        if (queue.size() != 1 || surface == null || nether == null || surface == nether)
            h.fail("Same coordinates in two dimensions must tick and expire independently");
        else h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 20)
    public static void noBiomePlacesAStaticTree(GameTestHelper h) {
        Registry<Biome> biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<String> found = new ArrayList<>();
        biomes.holders().filter(StaticTreesGameTest::audited).forEach(b -> {
            for (HolderSet<PlacedFeature> step : b.value().getGenerationSettings().features())
                for (Holder<PlacedFeature> f : step) {
                    String type = staticTreeType(f);
                    if (type != null)
                        found.add(b.getRegisteredName() + " places " + f.getRegisteredName() + " (" + type + ")");
                }
        });
        if (found.isEmpty()) h.succeed();
        else h.fail(found.size() + " static trees: " + String.join("; ", found));
    }

    /** Garnished's custom feature does not necessarily expose a vanilla huge-fungus configuration (#1375). */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 20)
    public static void soulSandValleyDoesNotPlaceStaticSepia(GameTestHelper h) {
        Registry<Biome> biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var valleyKey = ResourceKey.create(Registries.BIOME, ResourceLocation.withDefaultNamespace("soul_sand_valley"));
        var valley = biomes.getHolder(valleyKey);
        if (valley.isEmpty() || !audited(valley.get())) {
            h.fail("Soul sand valley is missing or excluded from the static tree audit");
            return;
        }
        var sepia = ResourceKey.create(Registries.PLACED_FEATURE,
                ResourceLocation.fromNamespaceAndPath("garnished", "sepia_fungus_tree_placed"));
        for (HolderSet<PlacedFeature> step : valley.get().value().getGenerationSettings().features())
            for (Holder<PlacedFeature> feature : step)
                if (feature.is(sepia)) {
                    h.fail("Soul sand valley still places Garnished's static sepia fungus");
                    return;
                }
        h.succeed();
    }

    /** Overworld biomes (both tags), the Nether's but {@link #INCENDIUM}'s, and {@link #DIMENSIONS}'. */
    private static boolean audited(Holder.Reference<Biome> b) {
        String mod = b.key().location().getNamespace();
        if (DIMENSIONS.contains(mod)) return true;
        return b.is(BiomeTags.IS_OVERWORLD) || b.is(Tags.Biomes.IS_OVERWORLD)
                || b.is(BiomeTags.IS_NETHER) && !mod.equals(INCENDIUM);
    }

    /** The feature type of the first static tree a placed feature places, or null (none, or a kept one). */
    private static String staticTreeType(Holder<PlacedFeature> f) {
        if (f.is(KEPT)) return null;
        return shown(f.value()).filter(c -> {
                    if (c.config() instanceof TreeConfiguration || c.config() instanceof HugeFungusConfiguration) return true;
                    var type = BuiltInRegistries.FEATURE.getKey(c.feature());
                    if (type == null) return false;
                    if (type.toString().equals("exile_wilderness:redwood"))
                        return !LANDMARKS.contains(f.getRegisteredName())
                                || !f.getRegisteredName().equals(f.value().feature().getRegisteredName());
                    return type.toString().equals("the_sift:cave_willow")
                            || type.getNamespace().equals("alexscaves") && type.getPath().contains("_tree");
                })
                .map(c -> String.valueOf(BuiltInRegistries.FEATURE.getKey(c.feature())))
                .findFirst().orElse(null);
    }

    /** The features a placed feature comes to, looking into random patches, which {@code getFeatures} does not. */
    private static Stream<ConfiguredFeature<?, ?>> shown(PlacedFeature f) {
        return f.getFeatures().flatMap(c -> c.config() instanceof RandomPatchConfiguration p
                ? shown(p.feature().value()) : Stream.of(c));
    }
}

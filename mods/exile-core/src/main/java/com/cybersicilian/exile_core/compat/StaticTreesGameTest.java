package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * No static trees anywhere (README rule 1: Dynamic Trees owns trees; Ian, 30 Nov 2026: "dynamic trees EVERYWHERE").
 * After every biome modifier has run, no biome of the overworld or of a dimension whose woods are Exile Core's species
 * ({@link #DIMENSIONS}) may still place a tree feature (a {@link TreeConfiguration}, nested in selectors too) unless the
 * placed feature is in {@code #dynamictrees:feature_canceller_exclusions}, the pack's kept static trees. The rules are
 * {@code trees/exile_core/world_gen/feature_cancellers.json} and the {@code remove_static_trees} biome modifiers; this
 * proves they held for every biome the pack ships. Registered by {@link ExileCompat} only when Dynamic Trees is loaded.
 * {@code tools/pack-audit/static_trees.py} is the offline twin, and also sees mod tree types without a
 * {@link TreeConfiguration}.
 */
@PrefixGameTestTemplate(false)
public final class StaticTreesGameTest {
    private static final TagKey<PlacedFeature> KEPT = TagKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "feature_canceller_exclusions"));
    /** The other dimensions whose biomes grow Exile Core's species (#812), by biome namespace. */
    private static final Set<String> DIMENSIONS = Set.of("twilightforest", "aether", "undergarden", "deeperdarker");

    private StaticTreesGameTest() {}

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

    /** Overworld biomes (both tags, less Terralith's floating alpha islands, which no populator reaches) and {@link #DIMENSIONS}'. */
    private static boolean audited(Holder.Reference<Biome> b) {
        ResourceLocation id = b.key().location();
        if (DIMENSIONS.contains(id.getNamespace())) return true;
        if (id.getNamespace().equals("terralith") && id.getPath().startsWith("alpha_islands")) return false;
        return b.is(BiomeTags.IS_OVERWORLD) || b.is(Tags.Biomes.IS_OVERWORLD);
    }

    /** The feature type of the first static tree a placed feature places, or null (none, or a kept one). */
    private static String staticTreeType(Holder<PlacedFeature> f) {
        if (f.is(KEPT)) return null;
        return f.value().getFeatures().filter(c -> c.config() instanceof TreeConfiguration)
                .map(c -> String.valueOf(BuiltInRegistries.FEATURE.getKey(c.feature())))
                .findFirst().orElse(null);
    }
}

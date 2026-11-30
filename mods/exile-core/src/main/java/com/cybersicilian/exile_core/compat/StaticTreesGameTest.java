package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
 * No static trees in the overworld (README rule 1: Dynamic Trees owns trees). After every biome modifier has run,
 * no overworld biome may still place a tree feature (a {@link TreeConfiguration}, nested in selectors too) unless the
 * placed feature is in {@code #dynamictrees:feature_canceller_exclusions}, the pack's kept static trees. The rule the
 * cancellers apply is {@code trees/exile_core/world_gen/feature_cancellers.json}; this proves it held for every biome
 * the pack ships. Feature types outside {@code minecraft} that still wait on a species are listed in {@link #TRACKED}
 * with their issue. Registered by {@link ExileCompat} only when Dynamic Trees is loaded.
 * {@code tools/pack-audit/static_trees.py} is the offline twin of this check.
 */
@PrefixGameTestTemplate(false)
public final class StaticTreesGameTest {
    private static final TagKey<PlacedFeature> KEPT = TagKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, "feature_canceller_exclusions"));
    /** Feature-type namespaces whose static trees wait on a Dynamic Trees species, with the issue that brings it. */
    private static final Map<String, String> TRACKED = Map.of("autumnity", "#1023");

    private StaticTreesGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "exile_trees", timeoutTicks = 20)
    public static void noOverworldBiomePlacesAStaticTree(GameTestHelper h) {
        Registry<Biome> biomes = h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<String> found = new ArrayList<>();
        biomes.holders().filter(StaticTreesGameTest::overworld).forEach(b -> {
            for (HolderSet<PlacedFeature> step : b.value().getGenerationSettings().features())
                for (Holder<PlacedFeature> f : step) {
                    String type = staticTreeType(f);
                    if (type != null && !TRACKED.containsKey(type.substring(0, type.indexOf(':'))))
                        found.add(b.getRegisteredName() + " places " + f.getRegisteredName() + " (" + type + ")");
                }
        });
        if (found.isEmpty()) h.succeed();
        else h.fail(found.size() + " static trees in the overworld: " + String.join("; ", found));
    }

    /** Overworld biomes the cancellers select: both overworld tags, less Terralith's alpha islands and the Twilight Forest. */
    private static boolean overworld(Holder.Reference<Biome> b) {
        ResourceLocation id = b.key().location();
        if (id.getNamespace().equals("twilightforest")) return false;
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

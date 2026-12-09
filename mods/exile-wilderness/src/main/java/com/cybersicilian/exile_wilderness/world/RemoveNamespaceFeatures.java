package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Removes every placed feature of some mods from every biome, in every step (#2494): a mod whose blocks the pack keeps
 * but whose worldgen it replaces (HarvestCraft 2's gardens and fruit trees) is switched off by namespace, without
 * listing each feature. JSON: {@code {"type": "exile_wilderness:remove_namespace_features", "namespaces": ["mod"]}}.
 */
public record RemoveNamespaceFeatures(List<String> namespaces) implements BiomeModifier {
    public static final MapCodec<RemoveNamespaceFeatures> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.listOf().fieldOf("namespaces").forGetter(RemoveNamespaceFeatures::namespaces))
            .apply(i, RemoveNamespaceFeatures::new));

    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, ExileWilderness.MODID);
    public static final DeferredHolder<MapCodec<? extends BiomeModifier>, MapCodec<RemoveNamespaceFeatures>> TYPE =
            SERIALIZERS.register("remove_namespace_features", () -> CODEC);

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.REMOVE) return;
        for (GenerationStep.Decoration step : GenerationStep.Decoration.values()) {
            builder.getGenerationSettings().getFeatures(step).removeIf(this::ours);
        }
    }

    private boolean ours(Holder<PlacedFeature> feature) {
        return feature.unwrapKey().map(key -> namespaces.contains(key.location().getNamespace())).orElse(false);
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return TYPE.get();
    }
}

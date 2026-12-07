package com.cybersicilian.exile_core.vehicle;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.common.Tags;

/**
 * The wood a vehicle is built of where it stands: the wood of the trees that grow there, first match wins, oak where
 * none does. Town yards (Exile Commons) and wayside carts ({@link WaysideVehicleFeature}) both ask here.
 */
public final class Groves {
    private record Grove(Predicate<Holder<Biome>> where, WoodType wood) {
        static Grove tag(TagKey<Biome> tag, WoodType wood) {
            return new Grove(b -> b.is(tag), wood);
        }

        static Grove biome(ResourceKey<Biome> key, WoodType wood) {
            return new Grove(b -> b.is(key), wood);
        }
    }

    private static final List<Grove> GROVES = List.of(
            Grove.biome(Biomes.MANGROVE_SWAMP, WoodType.MANGROVE),
            Grove.biome(Biomes.CHERRY_GROVE, WoodType.CHERRY),
            Grove.biome(Biomes.BAMBOO_JUNGLE, WoodType.BAMBOO),
            Grove.tag(Tags.Biomes.IS_JUNGLE, WoodType.JUNGLE),
            Grove.tag(Tags.Biomes.IS_SAVANNA, WoodType.ACACIA),
            Grove.tag(Tags.Biomes.IS_DRY_OVERWORLD, WoodType.ACACIA),
            Grove.tag(Tags.Biomes.IS_SPOOKY, WoodType.DARK_OAK),
            Grove.tag(Tags.Biomes.IS_BIRCH_FOREST, WoodType.BIRCH),
            Grove.tag(Tags.Biomes.IS_CONIFEROUS_TREE, WoodType.SPRUCE),
            Grove.tag(Tags.Biomes.IS_COLD_OVERWORLD, WoodType.SPRUCE));

    private Groves() {}

    public static WoodType wood(Holder<Biome> biome) {
        return GROVES.stream().filter(g -> g.where().test(biome)).map(Grove::wood).findFirst().orElse(WoodType.OAK);
    }
}

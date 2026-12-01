package io.github.stainlessstasis.satiscraftory.registry.world;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.valueproviders.ClampedNormalInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

public class SCResourceNodes {
    // 1.21.1 port: 26.1 TrapezoidInt.of(1, 4, 2) has no 1.21.1 form; ClampedNormalInt keeps the 2-3 bias.
    // TODO: custom neo registry
    public static final ResourceNodeType IRON = new ResourceNodeType(
            "iron", Items.RAW_IRON, Blocks.IRON_ORE,
            UniformInt.of(3, 5), ClampedNormalInt.of(2.5f, 1f, 1, 4), UniformInt.of(20, 30),
            500
    );
    public static final ResourceNodeType COPPER = new ResourceNodeType(
            "copper", Items.RAW_COPPER, Blocks.COPPER_ORE,
            UniformInt.of(3, 5), ClampedNormalInt.of(2.5f, 1f, 1, 4), UniformInt.of(20, 30),
            500
    );

    public static final List<ResourceNodeType> TYPES = List.of(IRON, COPPER);

    public static ResourceNodeType byName(String name) {
        return TYPES.stream().filter(resourceNodeType -> resourceNodeType.getName().equals(name)).findFirst().orElse(null);
    }

    public static ResourceNodeType byBlock(Block block) {
        return TYPES.stream().filter(resourceNodeType -> resourceNodeType.getNodeBlock().get() == block).findFirst().orElse(null);
    }

    public static ResourceNodeType byNodeId(ResourceLocation nodeId) {
        return TYPES.stream().filter(resourceNodeType -> resourceNodeType.getNodeId().equals(nodeId)).findFirst().orElse(null);
    }

    /** Drill particles: the ore block the miner's scan found most of (#1271); an old node id keeps its ore's. */
    public static ParticleOptions particleFor(ResourceLocation resourceNodeId) {
        ResourceNodeType type = TYPES.stream()
                .filter(resourceNodeType -> resourceNodeType.getNodeId().equals(resourceNodeId))
                .findFirst()
                .orElse(null);

        Block block = type != null ? type.getResourceBlock() : BuiltInRegistries.BLOCK.get(resourceNodeId);
        if (block == Blocks.AIR) block = Blocks.STONE;
        return new BlockParticleOption(ParticleTypes.BLOCK, block.defaultBlockState());
    }
}
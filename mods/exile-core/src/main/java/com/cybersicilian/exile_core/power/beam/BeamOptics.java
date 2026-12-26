package com.cybersicilian.exile_core.power.beam;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/** Optical contracts shared by powered beams and lumens. Resolve Oritech by tags without loading its classes. */
public final class BeamOptics {
    public static final TagKey<Block> MIRRORS = tag("laser_mirrors");
    public static final TagKey<Block> WINDOWS = tag("laser_passthrough");

    private BeamOptics() {}

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("oritech", name));
    }

    /** The switched face when powered, otherwise FACING. A missing face must stop a beam. */
    public static @Nullable Direction face(BlockState s) {
        if (s.getBlock().getStateDefinition().getProperty("switched") instanceof DirectionProperty switched
                && s.getOptionalValue(BlockStateProperties.POWERED).orElse(false)) {
            return s.getValue(switched);
        }
        return s.getOptionalValue(BlockStateProperties.FACING).orElse(null);
    }
}

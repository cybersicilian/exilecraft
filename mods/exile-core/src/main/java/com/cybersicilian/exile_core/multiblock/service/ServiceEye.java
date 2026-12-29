package com.cybersicilian.exile_core.multiblock.service;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/** One direction rule for the service port, perimeter scan, HUD and casing.
 * Create's Smart Observer stores the horizontal heading even when pointed
 * at the floor or ceiling. Only a wall target faces the adjacent machine.
 * Resolve by id on first use in a level so Core still runs without Create.
 */
public final class ServiceEye {
    private ServiceEye() {}

    private static final Block SMART = BuiltInRegistries.BLOCK
            .getOptional(ResourceLocation.parse("create:content_observer")).orElse(Blocks.OBSERVER);
    private static final Property<?> TARGET = SMART.getStateDefinition().getProperty("target");

    static Block ingredient() { return SMART; }

    public static boolean isEye(BlockState state) {
        return state.is(Blocks.OBSERVER) || state.is(SMART);
    }

    /** Direction toward the watched machine. A non-horizontal eye has no service arm. */
    public static Direction target(BlockState state) {
        if (state.is(Blocks.OBSERVER)) {
            var face = state.getValue(ObserverBlock.FACING);
            return face.getAxis().isHorizontal() ? face : null;
        }
        if (!state.is(SMART) || TARGET == null || !AttachFace.WALL.equals(state.getValue(TARGET))
                || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return null;
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }
}

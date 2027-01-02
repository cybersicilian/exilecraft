package com.cybersicilian.exile_core.multiblock.service;

import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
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

    private static final Optional<Block> SMART = BuiltInRegistries.BLOCK
            .getOptional(ResourceLocation.parse("create:content_observer"));
    private static final Property<?> TARGET = SMART.map(block -> block.getStateDefinition().getProperty("target")).orElse(null);

    public static Optional<Block> ingredient() { return SMART; }

    public static boolean isEye(BlockState state) {
        return SMART.isPresent() && state.is(SMART.get());
    }

    /** A guided wall placement must look back into the anchor, including on a rotated blueprint. */
    public static BlockState point(BlockState state,Direction toward) {
        if (toward==null || !toward.getAxis().isHorizontal()) return state;
        if (!isEye(state) || TARGET==null || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return state;
        return wall(state.setValue(BlockStateProperties.HORIZONTAL_FACING,toward),TARGET);
    }

    private static <T extends Comparable<T>> BlockState wall(BlockState state,Property<T> property) {
        return property.getValue("wall").map(value->state.setValue(property,value)).orElse(state);
    }

    /** Direction toward the watched machine. A non-horizontal eye has no service arm. */
    public static Direction target(BlockState state) {
        if (!isEye(state) || TARGET == null || !AttachFace.WALL.equals(state.getValue(TARGET))
                || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return null;
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }
}

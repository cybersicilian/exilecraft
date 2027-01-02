package com.cybersicilian.exile_core.compat.create.tank;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Separate BE types let Create itself decide which blocks join. */
public final class TierTankBlock extends FluidTankBlock {
    public enum Glazing implements StringRepresentable {
        NATIVE, LEFT, FULL, RIGHT, HALF_LEFT, HALF_RIGHT;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        Glazing reflected() {
            return switch (this) {
                case LEFT -> RIGHT;
                case RIGHT -> LEFT;
                case HALF_LEFT -> HALF_RIGHT;
                case HALF_RIGHT -> HALF_LEFT;
                default -> this;
            };
        }
    }

    public static final EnumProperty<Glazing> GLAZING = EnumProperty.create("glazing", Glazing.class);
    private final TankTiers grade;

    TierTankBlock(TankTiers grade) {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).noOcclusion(), false);
        this.grade = grade;
        registerDefaultState(defaultBlockState().setValue(GLAZING, Glazing.NATIVE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) {
        super.createBlockStateDefinition(states);
        states.add(GLAZING);
    }

    /** The band runs from left to right for an observer outside each wall.
     * Two half panes keep an odd span centered across an even number of blocks. */
    static Glazing glazing(int width, int x, int z) {
        int end = width - 1;
        if (width < 4 || x < 0 || z < 0 || x > end || z > end) return Glazing.NATIVE;
        int column = z == end ? x : z == 0 ? end - x : x == 0 ? z : x == end ? end - z : 0;
        if (column == 0 || column == end) return Glazing.NATIVE;
        boolean half = width >= 6 && width % 2 == 0;
        if (column == 1) return half ? Glazing.HALF_LEFT : Glazing.LEFT;
        if (column == end - 1) return half ? Glazing.HALF_RIGHT : Glazing.RIGHT;
        return Glazing.FULL;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        var result = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? result : result.setValue(GLAZING, result.getValue(GLAZING).reflected());
    }

    public TankTiers grade() { return grade; }

    @Override
    public BlockEntityType<TierTankEntity> getBlockEntityType() { return grade.type(); }
}

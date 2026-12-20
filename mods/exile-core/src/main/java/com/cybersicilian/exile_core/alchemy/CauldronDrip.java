package com.cybersicilian.exile_core.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Dripstone fills the cauldron (#1488, design call 12 "let the cave drip"): pointed dripstone hanging under a block with
 * water above it drips a third of plain water at a time into the pack's cauldron below, as vanilla's did. Vanilla only
 * looks for an {@code AbstractCauldronBlock}, and the pack's only cauldron is {@link AlchemistCauldronBlock}, so the
 * search below the tip ({@code DripstoneCauldronMixin}) and the scheduled drip ({@link AlchemistCauldronBlock#tick})
 * come here. Lava fills an empty vessel in one drop. Mud drying to clay over dripstone is vanilla's own and untouched.
 */
public final class CauldronDrip {
    /** Vanilla's column a drop falls through ({@code REQUIRED_SPACE_TO_DRIP_THROUGH_NON_SOLID_BLOCK}). */
    private static final VoxelShape DROP_COLUMN = Block.box(6, 0, 6, 10, 16, 10);
    /** As vanilla's search: the blocks under the tip a drop can fall through to the cauldron. */
    private static final int REACH = 11;

    private CauldronDrip() {}

    /** The pack cauldron a drop of {@code fluid} from the tip at {@code tip} lands in, or null (vanilla's search, for our block). */
    @Nullable
    public static BlockPos below(Level level, BlockPos tip, Fluid fluid) {
        if (fluid != Fluids.WATER && fluid != Fluids.LAVA) return null;
        BlockPos.MutableBlockPos at = tip.mutable();
        for (int i = 1; i < REACH; i++) {
            at.move(0, -1, 0);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof AlchemistCauldronBlock) return at.immutable();
            if (level.isOutsideBuildHeight(at.getY()) || !dripsThrough(level, at, state)) return null;
        }
        return null;
    }

    /** The drop lands (the cauldron's scheduled tick): a third of plain water, if a watered stalactite is still over it. */
    public static void land(ServerLevel level, BlockPos pos) {
        BlockPos tip = PointedDripstoneBlock.findStalactiteTipAboveCauldron(level, pos);
        if (tip == null) return;
        Fluid fluid = PointedDripstoneBlock.getCauldronFillFluidType(level, tip);
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be)) return;
        if (fluid == Fluids.LAVA) {
            if (!be.fillLava()) return;
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(level.getBlockState(pos)));
            level.levelEvent(1046, pos, 0);
            return;
        }
        if (fluid != Fluids.WATER) return;
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        if (water == null) return;
        if (!be.pourWater(water, null)) return;
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(level.getBlockState(pos)));
        level.levelEvent(1047, pos, 0);   // vanilla's drip-into-cauldron sound
    }

    private static boolean dripsThrough(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) return true;
        if (state.isSolidRender(level, pos) || !state.getFluidState().isEmpty()) return false;
        return !Shapes.joinIsNotEmpty(DROP_COLUMN, state.getCollisionShape(level, pos), BooleanOp.AND);
    }
}

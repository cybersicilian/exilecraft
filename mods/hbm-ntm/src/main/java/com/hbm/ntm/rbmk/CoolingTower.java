package com.hbm.ntm.rbmk;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The cooling tower (upstream {@code MachineTowerLarge}'s job, reshaped for Create's boiler; plan § 2.1, "Power"):
 * closes the water loop. A Create boiler on the boiler columns boils its feed away; the reactor keeps the boiled share
 * as condensate (nine-tenths of Create's draw), and a cooling tower within {@value PanelBlock#REACH} blocks of the
 * console gives it back as water to any pipe or pump that draws on it. Only a tenth of the feed is made up fresh.
 */
public final class CoolingTower {
    private CoolingTower() {}

    public static final class TowerBlock extends BaseEntityBlock {
        public static final MapCodec<TowerBlock> CODEC = simpleCodec(TowerBlock::new);

        public TowerBlock(Properties props) { super(props); }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override
        protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new TowerEntity(pos, state); }
    }

    /** The tower's block entity: a drain-only water tank that reads the nearest reactor's condensate. */
    public static final class TowerEntity extends BlockEntity implements IFluidHandler {
        public TowerEntity(BlockPos pos, BlockState state) { super(RbmkRegistry.TOWER_BE.get(), pos, state); }

        private int available() {
            return level instanceof ServerLevel sl
                    ? RbmkReactors.near(sl, worldPosition, PanelBlock.REACH).map(r -> r.drainCondensate(Integer.MAX_VALUE, true)).orElse(0)
                    : 0;
        }

        @Override
        public int getTanks() { return 1; }

        @Override
        public FluidStack getFluidInTank(int tank) {
            int n = available();
            return n <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, n);
        }

        @Override
        public int getTankCapacity(int tank) { return RbmkReactor.CONDENSATE_MAX; }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) { return false; }

        @Override
        public int fill(FluidStack resource, FluidAction action) { return 0; }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return resource.getFluid() == Fluids.WATER ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int max, FluidAction action) {
            if (!(level instanceof ServerLevel sl) || max <= 0) return FluidStack.EMPTY;
            var reactor = RbmkReactors.near(sl, worldPosition, PanelBlock.REACH);
            if (reactor.isEmpty()) return FluidStack.EMPTY;
            int got = reactor.get().drainCondensate(max, action.simulate());
            if (got > 0 && action.execute())
                reactor.get().activity().cooled(worldPosition, got, sl.getGameTime());
            return got <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, got);
        }
    }
}

package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The factory building's controller: set into the front wall of a building built to
 * {@code data/exile_core/exile/multiblocks/factory_hall.json} (or any definition naming it). Bare-handed use says
 * whether the building is complete, as every controller does; with no portal mod installed it also takes you in.
 */
public final class FactoryControllerBlock extends MultiblockControllerBlock {
    public static final MapCodec<FactoryControllerBlock> CODEC = simpleCodec(FactoryControllerBlock::new);

    public FactoryControllerBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected BlockEntityType<? extends MultiblockControllerBlockEntity> controllerType() { return FactoryRegistry.CONTROLLER_BE.get(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FactoryControllerBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        InteractionResult r = super.useWithoutItem(state, level, pos, player, hit);
        // A shell without portal rendering still needs its one-click entry. Sneak to inspect in either mode.
        boolean doorway = SeeThroughPortals.get().isEmpty();
        if (!doorway || player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp && player.getMainHandItem().isEmpty()) MachinePanels.open(sp, pos);
            if (player.isShiftKeyDown()) return r;
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof FactoryControllerBlockEntity formed && formed.isFormed())
            com.cybersicilian.exile_core.event.HandActs.factoryEntered(player, pos);   // Engineering, once per factory (#2145)
        if (doorway && player instanceof ServerPlayer sp && level instanceof ServerLevel sl
                && level.getBlockEntity(pos) instanceof FactoryControllerBlockEntity be && be.isFormed() && be.plotNumber() >= 0) {
            ServerLevel factory = sl.getServer().getLevel(FactoryRegistry.FACTORY_DIM);
            if (factory != null) FactoryPlots.get(sl.getServer()).plot(be.plotNumber()).ifPresent(p -> FactoryDoorway.enter(sp, factory, p));
        }
        return r;
    }
}

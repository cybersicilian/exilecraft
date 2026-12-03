package com.cybersicilian.exile_command.role;

import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * What commanders planned from the post (docs/plans/command-post-rts.md, the plan table): the block each spot is to
 * hold. The town's menders raise it from the stores, after the repairs ({@link DamageLedger}); nothing is set free, and
 * a plan whose block the stores lack waits for it. Saved with the dimension and shared by every commander, so a plan
 * outlasts the view that made it. A spot someone fills by hand, or builds over, is struck off by the mender who comes
 * to it.
 */
public final class PlanBook extends GapBook {
    private static final String NAME = "exile_command_plans";
    public static final int CAP = 2048;

    private PlanBook() {
        super(CAP);
    }

    public static PlanBook get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(PlanBook::new, PlanBook::load, null), NAME);
    }

    /**
     * Whether a block can be planned: a plain block a walker bumps into, with an item to build it from. Not a block
     * entity (a chest or a turret is placed by hand), not two halves (a door), not what menders leave alone.
     */
    public static boolean plannable(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.hasBlockEntity() && s.blocksMotion()
                && !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getBlock().asItem() != Items.AIR
                && !s.is(DamageLedger.NOT_MENDED);
    }

    /**
     * Plans {@code state} at each of {@code spots} that is open now (air, grass, snow: anything replaceable) and not
     * already waiting on a repair or a plan. Returns how many it planned. A full book takes no more: an old plan is
     * never dropped to make room for a new one.
     */
    public int plan(ServerLevel level, Collection<BlockPos> spots, BlockState state) {
        if (!plannable(state)) return 0;
        DamageLedger repairs = DamageLedger.get(level);
        int n = 0;
        for (BlockPos p : spots) {
            if (size() >= CAP) break;
            if (!level.isLoaded(p) || !level.getBlockState(p).canBeReplaced() || repairs.at(p).isPresent()) continue;
            if (put(new Gap(p.immutable(), state, level.getGameTime()))) n++;
        }
        return n;
    }

    /** Strikes off the plans at {@code spots}; returns how many there were. */
    public int unplan(Collection<BlockPos> spots) {
        int n = 0;
        for (BlockPos p : spots) {
            if (at(p).isPresent()) {
                clear(p);
                n++;
            }
        }
        return n;
    }

    private static PlanBook load(CompoundTag tag, HolderLookup.Provider registries) {
        return read(new PlanBook(), tag, registries);
    }
}

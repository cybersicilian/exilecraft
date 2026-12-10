package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.food.campfire.BowDrillItem;
import com.cybersicilian.exile_core.work.Worker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The pottery fires a bow drill lights by its draw, as it lights a campfire (#2551): a packed pit kiln, a cold kiln
 * hatch, and a charcoal pile through its top log. Flint and steel, a torch or a fire charge still light them at once;
 * the drill's blocks hand it on ({@link #drill}) so its own use runs the draw and the roll.
 */
public final class KilnHearths {
    private KilnHearths() {}

    /** True for a bow drill: the kiln blocks skip their own igniter use for it, so the draw runs. */
    public static boolean drill(ItemStack stack) { return stack.getItem() instanceof BowDrillItem; }

    /** The one call, from {@link PotteryRegistry#init}. */
    static void register() {
        BowDrillItem.hearth(new BowDrillItem.Hearth() {   // a pit kiln packed full of fuel
            @Override public boolean aimed(Level level, BlockPos pos, BlockState state, Direction face) {
                return state.getBlock() instanceof PitKilnBlock && state.getValue(PitKilnBlock.STAGE) == PitKilnBlock.FUELLED
                        && !state.getValue(PitKilnBlock.LIT);
            }
            @Override public boolean light(ServerPlayer player, BlockPos pos) {
                if (player.level().getBlockEntity(pos) instanceof PitKilnBlockEntity kiln) kiln.light(Worker.of(player));
                return true;
            }
        });
        BowDrillItem.hearth(new BowDrillItem.Hearth() {   // a built kiln's hatch, cold (it says what it lacks)
            @Override public boolean aimed(Level level, BlockPos pos, BlockState state, Direction face) {
                return state.getBlock() instanceof KilnHatchBlock && !state.getValue(KilnHatchBlock.LIT);
            }
            @Override public boolean light(ServerPlayer player, BlockPos pos) {
                if (player.level().getBlockEntity(pos) instanceof KilnHatchBlockEntity kiln) kiln.light(Worker.of(player));
                return true;
            }
        });
        BowDrillItem.hearth(new BowDrillItem.Hearth() {   // a charcoal pile, through the top of its top log
            @Override public boolean aimed(Level level, BlockPos pos, BlockState state, Direction face) {
                return face == Direction.UP && state.is(PotteryRegistry.CHARCOAL_LOGS) && level.getBlockState(pos.above()).canBeReplaced();
            }
            @Override public boolean light(ServerPlayer player, BlockPos pos) {
                // an unsealed pile (or a lone log) hands the spark back, and the drill sets fire on it as flint would
                return CharcoalPitBlockEntity.tryLight(player.level(), pos, player);
            }
        });
    }
}

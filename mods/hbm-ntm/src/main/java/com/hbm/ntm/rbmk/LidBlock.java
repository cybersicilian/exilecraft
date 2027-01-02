package com.hbm.ntm.rbmk;

import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.Rod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The lid over an RBMK column (upstream's column lids, {@code RBMKBase.DIR_NORMAL_LID}): the hatch you refuel through.
 * Use it with a fuel rod to lower the rod into the column below, or with lithium or bismuth to load an outgasser; use
 * it with an empty hand to lift out a rod (only once its hull is under {@value Rod#HAND_SAFE} °C) or what an outgasser
 * made. Lifting the lid off leaves the column open: under flux it leaks into the land. A meltdown blows lids off.
 */
public final class LidBlock extends Block {
    /** Engineering XP for loading or unloading a column. */
    static final double REFUEL_XP = 4;

    public LidBlock(Properties props) { super(props); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos.below()) instanceof ColumnBlockEntity column))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean rodItem = stack.getItem() instanceof FuelRodItem;
        boolean outgasItem = !Outgassing.result(stack).isEmpty();
        if (!rodItem && !outgasItem) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        ItemStack offered = stack.copy();
        boolean took;
        if (rodItem) {
            took = column.insertRod(stack);
            if (took) stack.shrink(1);
        } else took = column.insertOutgas(stack);
        if (!took) {
            ReactorCrew.Refusal why = column.type().rodSlots() > 0 || column.type() == ColumnType.OUTGASSER
                    ? ReactorCrew.Refusal.FULL : ReactorCrew.Refusal.WRONG_ITEM;
            ReactorCrew.get().refused(sp, pos, why);
            return ItemInteractionResult.CONSUME;
        }
        RbmkReactors.owner(sp.serverLevel(), column).ifPresent(r ->
                r.activity().moved(ReactorActivity.Kind.HAND_IN, level.getGameTime(), 12,
                        pos, column.getBlockPos(), null, -1, offered, offered.getCount() - stack.getCount()));
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.7f);
        ReactorCrew.get().trained(sp, REFUEL_XP);
        return ItemInteractionResult.CONSUME;
    }

    /** Read the addressed column on the server, without moving fuel or awarding training. */
    private static void inspect(ServerPlayer player, ColumnBlockEntity column) {
        var s = column.state;
        var rod = column.peekRod();
        var readout = net.minecraft.network.chat.Component.translatable("hbm.column.heat",
                column.getBlockState().getBlock().getName(), Math.round(s.heat));
        if (rod != null) {
            readout.append(net.minecraft.network.chat.Component.translatable("hbm.column.rod",
                    Math.round(rod.core), Math.round(rod.hull), Math.round(100 * rod.enrichment()))
                    .withStyle(rod.handSafe() ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
        } else switch (column.type()) {
            case CONTROL, CONTROL_AUTO -> readout.append(net.minecraft.network.chat.Component.translatable(
                    "hbm.column.control", Math.round(100 * s.level), Math.round(100 * s.target)));
            case BOILER -> readout.append(net.minecraft.network.chat.Component.translatable(
                    s.boilerWet ? "hbm.column.wet" : "hbm.column.dry", Math.round(s.boiled)));
            case OUTGASSER -> readout.append(net.minecraft.network.chat.Component.translatable(
                    "hbm.column.outgas", s.outgasDone));
            default -> readout.append(net.minecraft.network.chat.Component.translatable(
                    "hbm.column.flux", Math.round(s.lastFlux)));
        }
        player.displayClientMessage(readout, true);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos.below()) instanceof ColumnBlockEntity column)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown()) {
            inspect(sp, column);
            return InteractionResult.CONSUME;
        }
        ItemStack out;
        if (column.type() == ColumnType.OUTGASSER) out = column.takeOutgas();
        else {
            Rod rod = column.peekRod();
            if (rod != null && !rod.handSafe()) {
                ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.HOT);
                return InteractionResult.CONSUME;
            }
            out = column.takeRod();
        }
        if (out.isEmpty()) {
            ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.EMPTY);
            return InteractionResult.CONSUME;
        }
        ItemStack taken = out.copy();
        if (!player.getInventory().add(out)) player.drop(out, false);
        RbmkReactors.owner(sp.serverLevel(), column).ifPresent(r ->
                r.activity().moved(ReactorActivity.Kind.HAND_OUT, level.getGameTime(), 12,
                        column.getBlockPos(), pos, null, -1, taken, taken.getCount()));
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8f, 0.7f);
        ReactorCrew.get().trained(sp, REFUEL_XP);
        return InteractionResult.CONSUME;
    }
}

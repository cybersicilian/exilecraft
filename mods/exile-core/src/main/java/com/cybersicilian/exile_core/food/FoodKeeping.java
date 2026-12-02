package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Storage rooms age food at their rates in every container (#84; rules: {@link com.cybersicilian.exile.rules.Spoilage}).
 * Any block that holds items (a chest, barrel, cabinet, crate, modded storage: whatever offers an item handler) marks
 * the food in it as stored at its room's rate ({@link RoomClimate.Reading#storage}: hot 150%, warm 100%, root cellar
 * 50%, ice box 25%, cold room 10%), times its own factor when it is a {@link FoodKeeper} (a crock or storage jar). The
 * mark lives on the stamp ({@link FoodStamp#storedDay}), so food keeps ageing at that rate while its chunk is unloaded.
 *
 * <p>Marks are made when a player closes a container (the blocks within {@link #CLOSE_REACH}) and by a sweep of the
 * blocks within {@link #SWEEP_REACH} of each player every {@link #SWEEP_SECONDS} seconds, which also re-marks food whose
 * room changed. Food leaving storage settles back to a plain batch day: in a player's inventory pass
 * ({@link FoodStacks#maintain}), as a dropped item, in the ender chest. A warm room needs no mark.
 *
 * <p>Known gap: a stack carried off in an item that holds items (a backpack) keeps its mark until it is placed or
 * emptied into the inventory.
 */
public final class FoodKeeping {
    public static final int SWEEP_SECONDS = 60;
    public static final int SWEEP_REACH = 40;
    public static final int CLOSE_REACH = 8;

    /** A block whose own container slows (or speeds) ageing on top of its room: a crock, a storage jar. */
    public interface FoodKeeper {
        double keepFactor();
    }

    /** How fast food ages in {@code be}: its room's storage rate over a day's average sun, times its own factor. */
    public static double rate(Level level, BlockPos pos, BlockEntity be) {
        double room = RoomClimates.nearby(level, pos, false, RoomClimate.AVERAGE_SUN).storage().rate();
        return be instanceof FoodKeeper k ? room * k.keepFactor() : room;
    }

    /** Marks (or re-marks) one stack as kept at {@code rate} from {@code today}; true when its stamp changed. */
    public static boolean keep(ItemStack stack, long today, double rate) {
        FoodStamp s = stack.isEmpty() ? null : stack.get(ExileFood.STAMP.get());
        if (s == null || s.shelf().neverSpoils()) return false;
        FoodStamp kept = s.keptAt(today, rate);
        if (kept.equals(s)) return false;
        stack.set(ExileFood.STAMP.get(), kept);
        return true;
    }

    /** Settles one stack that has left storage; true when its stamp changed. */
    public static boolean settle(ItemStack stack, long today) { return keep(stack, today, 1.0); }

    /** Marks the food in one block's containers at the block's rate. Returns the stacks changed. */
    public static int keepIn(ServerLevel level, BlockEntity be, long today) {
        BlockPos pos = be.getBlockPos();
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, be.getBlockState(), be, null);
        if (items == null) return 0;
        double rate = -1;
        int changed = 0;
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (stack.isEmpty() || !stack.has(ExileFood.STAMP.get())) continue;
            if (rate < 0) rate = rate(level, pos, be);
            FoodStamp before = stack.get(ExileFood.STAMP.get());
            if (!keep(stack, today, rate)) continue;
            changed++;
            // a handler that hands out copies: put the marked copy back
            if (items instanceof IItemHandlerModifiable m && before.equals(items.getStackInSlot(i).get(ExileFood.STAMP.get()))) {
                m.setStackInSlot(i, stack);
            }
        }
        if (changed > 0) be.setChanged();
        return changed;
    }

    /** Marks the food in every loaded block within {@code reach} blocks of {@code at}. Returns the stacks changed. */
    public static int keepAround(ServerLevel level, BlockPos at, int reach) {
        long today = FoodStacks.today(level);
        long reachSq = (long) reach * reach;
        int changed = 0;
        for (int x = (at.getX() - reach) >> 4; x <= (at.getX() + reach) >> 4; x++) {
            for (int z = (at.getZ() - reach) >> 4; z <= (at.getZ() + reach) >> 4; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : java.util.List.copyOf(chunk.getBlockEntities().values())) {
                    if (!be.isRemoved() && be.getBlockPos().distSqr(at) <= reachSq) changed += keepIn(level, be, today);
                }
            }
        }
        return changed;
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if ((player.tickCount + player.getId()) % (20 * SWEEP_SECONDS) != 0) return;
        keepAround(player.serverLevel(), player.blockPosition(), SWEEP_REACH);
    }

    @SubscribeEvent
    public void onClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getContainer() instanceof ChestMenu menu && menu.getContainer() instanceof PlayerEnderChestContainer ender) {
            long today = FoodStacks.today(player.level());
            for (int i = 0; i < ender.getContainerSize(); i++) settle(ender.getItem(i), today);
            return;
        }
        keepAround(player.serverLevel(), player.blockPosition(), CLOSE_REACH);
    }

    @SubscribeEvent
    public void onDropped(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity item)) return;
        ItemStack stack = item.getItem();
        if (settle(stack, FoodStacks.today(event.getLevel()))) item.setItem(stack.copy());
    }
}

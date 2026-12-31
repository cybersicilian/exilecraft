package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.storage.PackChestBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** An item type has at most one destination in a home. A replacement chest must be named in its own right. */
public final class ChestSeats {
    private static final String MARK = "exile_core_tidy_seat";
    private ChestSeats() {}

    private static String id(ItemStack sample) {
        return BuiltInRegistries.ITEM.getKey(sample.getItem()).toString();
    }

    /** Called only after the picker has rechecked the chest, its lock and the held sample. */
    public static boolean toggle(ServerPlayer player, BlockEntity chest, ItemStack sample) {
        var data = HouseData.get(player.server);
        var home = data.of(Characters.id(player));
        var at = chest.getBlockPos();
        if (home == null || !isChest(chest) || sample.isEmpty() || !Houses.inHome(player, at) || !Houses.inHome(player, player.blockPosition())
                || chest.getLevel() != player.level() || chest.isRemoved()) return false;
        var key = id(sample);
        boolean undo = at.equals(destination(home, player.serverLevel(), key));
        var seats = home.seats;
        seats.keySet().removeIf(k -> seats.get(k).equals(at));
        if (undo) chest.getPersistentData().remove(MARK);
        else {
            seats.put(key, at.immutable());
            chest.getPersistentData().putString(MARK, home.owner + "/" + key);
        }
        chest.setChanged();
        data.setDirty();
        return true;
    }

    /** Keep a place reserved when unloaded. A removed chest or a lost room releases it. */
    private static BlockPos destination(HouseData.House home, ServerLevel level, String key) {
        var at = home.seats.get(key);
        if (at == null || !level.dimension().location().toString().equals(home.dimension)
                || home.rooms.stream().noneMatch(room -> room.holds(at))) return null;
        if (!level.hasChunkAt(at)) return at;
        var chest = level.getBlockEntity(at);
        if (chest == null || !isChest(chest) || !(home.owner + "/" + key).equals(chest.getPersistentData().getString(MARK))) return null;
        return at;
    }

    public static BlockPos destination(ServerPlayer p, ItemStack sample) {
        var home = HouseData.get(p.server).of(Characters.id(p));
        return home == null || sample.isEmpty() ? null : destination(home, p.serverLevel(), id(sample));
    }

    public static boolean isChest(BlockEntity be) {
        return be instanceof ChestBlockEntity || be.getBlockState().getBlock() instanceof PackChestBlock;
    }

    /** Destination for a physical chest, including hoppers and other indirect routes. */
    public static BlockPos reserved(Container container, ItemStack stack) {
        if (stack.isEmpty() || !(container instanceof BlockEntity chest) || !isChest(chest)
                || !(chest.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return null;
        var pos = chest.getBlockPos();
        var dimension = level.dimension().location().toString();
        for (var home : HouseData.get(level.getServer()).candidates(dimension, pos)) {
            if (home.seats.isEmpty() || home.rooms.stream().noneMatch(room -> room.holds(pos))) continue;
            var at = destination(home, level, id(stack));
            if (at != null) return at;
        }
        return null;
    }

    /** Slot, hopper and sort checks all use the same destination. Leave other storage rules in force. */
    public static boolean refuses(Container container, ItemStack stack) {
        var at = reserved(container, stack);
        return at != null && !at.equals(((BlockEntity) container).getBlockPos());
    }
}

package com.cybersicilian.exile_core.process.hub;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * One load the courier is carrying (docs/process-command-centers.md): what kind of errand it is (the hub's own word),
 * the item, from where to where, and its ticks, whole and left. Saved in the hub's data, so a carry under way survives
 * a reload; {@link #step} draws it along its arc with {@link Courier}. Used by the kiln yard (#2673) and the cellar (#2672).
 */
public record Carry(String kind, ItemStack item, BlockPos from, BlockPos to, int total, int left) {
    /** A new carry at walking pace ({@link Courier#ticks}). */
    public static Carry start(String kind, ItemStack item, BlockPos from, BlockPos to) {
        int ticks = Courier.ticks(from, to);
        return new Carry(kind, item, from, to, ticks, ticks);
    }

    /** The carry under {@code key} in {@code tag}, if one is under way. */
    public static Optional<Carry> read(CompoundTag tag, String key, HolderLookup.Provider registries) {
        if (!tag.contains(key)) return Optional.empty();
        CompoundTag c = tag.getCompound(key);
        return Optional.of(new Carry(c.getString("kind"), ItemStack.parseOptional(registries, c.getCompound("item")),
                BlockPos.of(c.getLong("from")), BlockPos.of(c.getLong("to")), Math.max(1, c.getInt("total")), c.getInt("left")));
    }

    /** Puts it under {@code key} in {@code tag}. */
    public void write(CompoundTag tag, String key, HolderLookup.Provider registries) {
        CompoundTag c = new CompoundTag();
        c.putString("kind", kind);
        c.put("item", item.saveOptional(registries));
        c.putLong("from", from.asLong());
        c.putLong("to", to.asLong());
        c.putInt("total", total);
        c.putInt("left", left);
        tag.put(key, c);
    }

    /**
     * One tick: the carry a tick on, drawn along its arc, or empty when it is set down this tick (the set-down sound
     * and puff are played; the hub then delivers the item).
     */
    public Optional<Carry> step(ServerLevel level) {
        if (left - 1 <= 0) {
            Courier.arrive(level, to);
            return Optional.empty();
        }
        Carry next = new Carry(kind, item, from, to, total, left - 1);
        Courier.step(level, from, to, item, 1 - next.left / (double) total, level.getGameTime());
        return Optional.of(next);
    }
}

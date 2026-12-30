package com.cybersicilian.exile_command.role.work;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A goal is transient. Its tools and goods must survive a chunk unload, including the original hand hidden by a
 * one-item display. A loaded body returns the goods at its feet once. The old goal cannot also make a delivery.
 */
public final class WorkLoad {
    private static final String KEY = "exile_command.work_load";
    static final String TOWN = "exile_command.cargo_town";

    public static boolean belongsTo(ItemEntity item, UUID town) {
        var data = item.getPersistentData();
        return data.hasUUID(TOWN) && town.equals(data.getUUID(TOWN)) && town.equals(item.getTarget());
    }

    /** Vanilla merges identical stacks by pickup target, without considering persistent mod data.
     * Restore that boundary for earlier saves, without renewing age or touching unmarked drops. */
    public static void restoreReservation(ItemEntity item) {
        var data = item.getPersistentData();
        if (item.getTarget() == null && data.hasUUID(TOWN)) item.setTarget(data.getUUID(TOWN));
    }

    private WorkLoad() {}

    static void record(PathfinderMob mob, @Nullable ItemStack before, List<ItemStack> cargo, boolean tool, @Nullable UUID town) {
        CompoundTag tag = new CompoundTag();
        var registry = mob.level().registryAccess();
        if (before != null) {
            tag.putBoolean("restore", true);
            if (!before.isEmpty()) tag.put("before", before.save(registry));
        }
        if (town != null) tag.putUUID("town", town);
        if (tool) tag.putBoolean("tool", true);
        ListTag held = new ListTag();
        for (var stack : cargo) if (!stack.isEmpty()) held.add(stack.save(registry));
        tag.put("cargo", held);
        mob.getPersistentData().put(KEY, tag);
    }

    static void clear(PathfinderMob mob) {
        mob.getPersistentData().remove(KEY);
    }

    static void putDown(PathfinderMob mob, ItemStack stack, @Nullable UUID town) {
        if (stack.isEmpty()) return;
        var e = mob.spawnAtLocation(stack);
        if (e != null && town != null) {
            e.getPersistentData().putUUID(TOWN, town);
            e.setTarget(town);
            // A shift ends 16,000 ticks before the next one. A 6,000-tick drop vanishes before relief arrives.
            // Keep a finite lifetime and leave ordinary pickups and player-dropped goods alone.
            e.lifespan = Math.max(e.lifespan, 30_000);
        }
    }

    public static boolean recorded(PathfinderMob mob) {
        return mob.getPersistentData().contains(KEY, Tag.TAG_COMPOUND);
    }

    /** Read the saved pack without touching the worker or the single item they display. */
    public static List<ItemStack> cargo(PathfinderMob mob) {
        if (!recorded(mob)) return List.of();
        var items = new java.util.ArrayList<ItemStack>();
        for (Tag raw : mob.getPersistentData().getCompound(KEY).getList("cargo", Tag.TAG_COMPOUND)) {
            var stack = ItemStack.parseOptional(mob.level().registryAccess(), (CompoundTag) raw);
            if (!stack.isEmpty()) items.add(stack);
        }
        return List.copyOf(items);
    }

    /** Only after the entity joined the level. Never create item entities inside chunk deserialization. */
    public static void recover(PathfinderMob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !recorded(mob)) return;
        CompoundTag tag = mob.getPersistentData().getCompound(KEY);
        clear(mob);
        var registry = level.registryAccess();
        UUID town = tag.hasUUID("town") ? tag.getUUID("town") : null;
        ItemStack tool = tag.getBoolean("tool") ? mob.getMainHandItem() : ItemStack.EMPTY;
        if (tag.getBoolean("restore")) mob.setItemSlot(EquipmentSlot.MAINHAND,
                ItemStack.parseOptional(registry, tag.getCompound("before")));
        putDown(mob, tool, town);
        for (Tag stack : tag.getList("cargo", Tag.TAG_COMPOUND))
            putDown(mob, ItemStack.parseOptional(registry, (CompoundTag) stack), town);
    }
}

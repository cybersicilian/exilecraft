package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * What a home holds, read when its owner's home is rescanned (a change settles, or the owner logs in; never per tick):
 * Hoarding pays when one item's stock in the home's stockpiles reaches a doubling the owner has never had (64, 128,
 * 256, ...), and Curating pays for each kind of thing put on display in an item frame there for the first time. The
 * records live in the owner's persistent data ({@link NicheActs#memo}).
 */
public final class HomeCollections {
    static final long HOARD_FROM = 64;
    static final int MAX_CURATED = 512, MAX_NEW_PER_SCAN = 5;
    static final String BEST = "hoard_best", CURATED = "curated";

    private HomeCollections() {}

    /** Called by {@link Houses} after a rescan of {@code owner}'s found home. */
    static void review(ServerPlayer owner, ServerLevel level, HouseData.House h) {
        if (h.bounds.length < 6) return;
        BlockPos min = new BlockPos(h.bounds[0], h.bounds[1], h.bounds[2]);
        BlockPos max = new BlockPos(h.bounds[3], h.bounds[4], h.bounds[5]);
        hoard(owner, ExileServices.stockpiles().contents(level, min, max));
        curate(owner, level, new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1));
    }

    /** Hoarding: the biggest single stock, as a doubling step past 64; pays a step never reached before. */
    public static void hoard(ServerPlayer owner, Map<ResourceLocation, Long> contents) {
        long most = contents.values().stream().mapToLong(Long::longValue).max().orElse(0);
        if (most < HOARD_FROM) return;
        int step = 63 - Long.numberOfLeadingZeros(most / HOARD_FROM);   // 64 -> 0, 128 -> 1, 256 -> 2, ...
        CompoundTag memo = NicheActs.memo(owner);
        int best = memo.contains(BEST) ? memo.getInt(BEST) : -1;
        if (step <= best) return;
        memo.putInt(BEST, step);
        NicheActs.credit(owner, NicheActs.HOARD, null, step);
    }

    /** Curating: each item kind on display in a frame inside the home, the first time it appears there. */
    public static void curate(ServerPlayer owner, ServerLevel level, AABB home) {
        CompoundTag memo = NicheActs.memo(owner);
        ListTag seen = memo.getList(CURATED, Tag.TAG_STRING);
        int fresh = 0;
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, home)) {
            ItemStack shown = frame.getItem();
            if (shown.isEmpty() || fresh >= MAX_NEW_PER_SCAN || seen.size() >= MAX_CURATED) continue;
            String id = BuiltInRegistries.ITEM.getKey(shown.getItem()).toString();
            if (seen.contains(StringTag.valueOf(id))) continue;
            seen.add(StringTag.valueOf(id));
            fresh++;
            NicheActs.credit(owner, NicheActs.CURATE, BuiltInRegistries.ITEM.getKey(shown.getItem()), 0);
        }
        memo.put(CURATED, seen);
    }
}

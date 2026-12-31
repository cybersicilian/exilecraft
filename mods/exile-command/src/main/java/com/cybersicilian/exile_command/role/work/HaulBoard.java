package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreTurrets;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What a town's haulers look over, read once a second for all of them: the crates and fed turrets round their stores,
 * what each station is short of that the stores have, and what the stores hold. Every hauler used to read the lot for
 * itself once a second, so the cost grew with haulers times crates times stores (Ian, 2026-12-17: towns of fifty).
 * A hauler that moves goods strikes the board, so the next one looks at things as they stand.
 */
final class HaulBoard {
    /** Ticks a board stands, and how far from the stores it reads (a hamlet's ground). */
    static final int KEEP = 20, REACH = 96;

    private record Key(ResourceKey<Level> dimension, BlockPos drop) {
    }

    private static final Map<Key, HaulBoard> BOARDS = new HashMap<>();

    private final ServerLevel level;
    private final BlockPos drop;
    private final long tick;
    private List<CoreWork.Crate> crates;
    private List<CoreTurrets.Feed> feeds;
    private Map<ResourceLocation, Long> stock;
    private final Map<BlockPos, List<CoreWork.Want>> wants = new HashMap<>();
    private final Map<BlockPos, Optional<CoreWork.Want>> refills = new HashMap<>();
    private final Map<BlockPos, Boolean> rounds = new HashMap<>();

    private HaulBoard(ServerLevel level, BlockPos drop, long tick) {
        this.level = level;
        this.drop = drop;
        this.tick = tick;
    }

    /** The board of the stores round {@code drop}, as read within the last second. */
    static HaulBoard of(ServerLevel level, BlockPos drop) {
        long now = level.getGameTime();
        Key key = new Key(level.dimension(), drop.immutable());
        HaulBoard b = BOARDS.get(key);
        if (b != null && b.level == level && now >= b.tick && now - b.tick < KEEP) return b;
        BOARDS.values().removeIf(o -> o.level != level || now - o.tick >= KEEP || now < o.tick);
        b = new HaulBoard(level, key.drop(), now);
        BOARDS.put(key, b);
        return b;
    }

    /** Goods moved: the next look at the stores round {@code drop} reads them afresh. */
    static void strike(ServerLevel level, BlockPos drop) {
        BOARDS.remove(new Key(level.dimension(), drop));
    }

    /** The crates within {@code range} of {@code at} (a box), nearest first. */
    List<CoreWork.Crate> crates(BlockPos at, int range) {
        if (crates == null) crates = CoreWork.crates(level, drop, REACH);
        List<CoreWork.Crate> near = new ArrayList<>();
        for (CoreWork.Crate c : crates) if (inBox(c.pos(), at, range)) near.add(c);
        near.sort(java.util.Comparator.comparingDouble(c -> c.pos().distSqr(at)));
        return near;
    }

    /** The fed turrets' crates short of rounds within {@code range} of {@code at}, nearest turret first. */
    List<CoreTurrets.Feed> feeds(BlockPos at, int range) {
        if (feeds == null) feeds = CoreTurrets.feeds(level, drop, REACH);
        if (feeds.isEmpty()) return feeds;
        List<CoreTurrets.Feed> near = new ArrayList<>();
        for (CoreTurrets.Feed f : feeds) if (inBox(f.turret(), at, range)) near.add(f);
        near.sort(java.util.Comparator.comparingDouble(f -> f.turret().distSqr(at)));
        return near;
    }

    /** What the station of the in crate at {@code crate} is short of and the stores have, as {@link CoreWork#wants}. */
    List<CoreWork.Want> wants(BlockPos crate) {
        return wants.computeIfAbsent(crate, c -> CoreWork.wants(level, c).stream()
                .filter(w -> CoreStores.locate(level, drop, Hauler.STORES, w.takes()).isPresent()).toList());
    }

    /** Whether the stores hold a round the turret of {@code f} takes. */
    boolean rounds(CoreTurrets.Feed f) {
        return rounds.computeIfAbsent(f.turret(), t -> CoreStores.locate(level, drop, Hauler.STORES, f.wants()).isPresent());
    }

    /** Cache negative results too, so only one hauler has to preview each crate per board. */
    Optional<CoreWork.Want> refill(CoreWork.Crate crate) {
        return refills.computeIfAbsent(crate.pos(), p -> CoreWork.refill(level, drop, Hauler.STORES, crate, this::holds));
    }

    /** Whether the stores hold any of {@code sample}'s item. */
    boolean holds(ItemStack sample) {
        if (stock == null) stock = CoreStores.contents(level, drop, Hauler.STORES);
        return stock.getOrDefault(BuiltInRegistries.ITEM.getKey(sample.getItem()), 0L) > 0;
    }

    private static boolean inBox(BlockPos p, BlockPos at, int range) {
        return Math.abs(p.getX() - at.getX()) <= range && Math.abs(p.getY() - at.getY()) <= range && Math.abs(p.getZ() - at.getZ()) <= range;
    }
}

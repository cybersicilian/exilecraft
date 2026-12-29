package com.cybersicilian.exile_core.compat.twilight;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.portals.PortalGates;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Face;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Footprint;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Link;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import com.cybersicilian.exile_core.cue.Cue;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Twilight Forest pool as a see-through portal. When Twilight Forest lights a pool ({@code
 * mixin/TwilightPortalLitMixin}), this asks Twilight Forest's own teleporter where the far pool goes (making it if
 * needed, as a first crossing would), then turns both pools into windows: the shimmering portal blocks give way to an
 * open hole two blocks deep under a floor portal at the old water line, turned over ({@link Turn#FLIP}). Looking in
 * shows the far side's sky through its pool; drop in and you come up out of the far pool, and {@code /exile hop}
 * lands you on its grass rim. The far pool is reshaped to the near one's outline (mirrored north-south), so any pool
 * Twilight Forest accepts works. Twilight Forest's per-player lock (portalUnlockedByAdvancement) is kept as a
 * {@link PortalGates} gate. Twilight Forest is reached by reflection and block ids, so Core needs no compile
 * dependency on it; anything missing leaves Twilight Forest's own portal in place.
 */
public final class TwilightPools {
    public static final String TAG = "exile_core:twilight_pool";
    static final ResourceLocation PORTAL_BLOCK = ResourceLocation.fromNamespaceAndPath("twilightforest", "twilight_portal");
    static final ResourceKey<Level> TWILIGHT = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("twilightforest", "twilight_forest"));
    /** The portal block's top: its shape is 13/16 of a block, like still water. */
    static final double WATER_LINE = 13 / 16.0;
    private static final int MAX_POOL = 64;
    private static final int HOLE_DEPTH = 2;

    private TwilightPools() {
    }

    /** Called once when Twilight Forest is present, independent of bridge load order. */
    public static void init() {
        PortalGates.gate(TAG, player -> worthy(player, true), player -> worthy(player, false));
    }

    /** Twilight Forest has just lit the pool holding {@code pos}. */
    public static void onLit(ServerLevel level, BlockPos pos, ItemEntity catalyst, @Nullable Player thrower) {
        SeeThroughPortals portals = SeeThroughPortals.get().orElse(null);
        if (portals == null) return;
        try {
            convert(portals, level, pos, catalyst);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ExileCore.LOGGER.warn("Twilight pool at {} stays a Twilight Forest portal: {}", pos, e.toString());
        }
    }

    private static void convert(SeeThroughPortals portals, ServerLevel level, BlockPos pos, Entity catalyst)
            throws ReflectiveOperationException {
        Set<BlockPos> near = pool(level, pos);
        if (near.isEmpty()) return;
        ResourceKey<Level> toKey = level.dimension().equals(TWILIGHT) ? Level.OVERWORLD : TWILIGHT;
        ServerLevel to = level.getServer().getLevel(toKey);
        if (to == null) return;
        double scale = DimensionType.getTeleportationScale(level.dimensionType(), to.dimensionType());
        BlockPos aim = to.getWorldBorder().clampToBounds(pos.getX() * scale, pos.getY(), pos.getZ() * scale);
        DimensionTransition arrival = Reflect.createTransition(catalyst, to, aim);
        if (arrival == null) return;
        BlockPos farSeed = nearestPortal(to, BlockPos.containing(arrival.pos()));
        if (farSeed == null) return;
        Set<BlockPos> farPool = pool(to, farSeed);

        Footprint nearBox = Footprint.of(near);
        Footprint farBox = Footprint.of(farPool);
        double fracX = nearBox.centerX() - Math.floor(nearBox.centerX());
        double fracZ = nearBox.centerZ() - Math.floor(nearBox.centerZ());
        double farX = Math.round(farBox.centerX() - fracX) + fracX;
        double farZ = Math.round(farBox.centerZ() - fracZ) + fracZ;
        int farY = farSeed.getY();
        Set<BlockPos> far = mirror(near, nearBox.centerX(), nearBox.centerZ(), farX, farY, farZ);

        dig(level, near, false);
        for (BlockPos old : farPool) {
            if (!far.contains(old)) to.setBlock(old, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        }
        dig(to, far, true);

        portals.open(new Link(level, Face.floorCells(near, pos.getY() + WATER_LINE), toKey,
                new Vec3(farX, farY + WATER_LINE, farZ), Turn.FLIP, true, false, TAG, List.of("exile hop")));
    }

    /**
     * {@code (dx, dz)} from the near centre lands at {@code (dx, -dz)} from the far one (the flip). Cell {@code x}
     * spans {@code [x, x+1]}, so its mirror in z spans {@code [far - (z+1-near), far - (z-near)]}.
     */
    static Set<BlockPos> mirror(Set<BlockPos> cells, double nearX, double nearZ, double farX, int farY, double farZ) {
        Set<BlockPos> out = new HashSet<>();
        for (BlockPos c : cells) {
            out.add(new BlockPos((int) Math.round(c.getX() + farX - nearX), farY,
                    (int) Math.round(farZ + nearZ - c.getZ() - 1)));
        }
        return out;
    }

    /** Opens the pool cells into a hole; on the far side also clears headroom and rims it with grass. */
    private static void dig(ServerLevel level, Set<BlockPos> cells, boolean shapeFar) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos c : cells) {
            level.setBlock(c, air, Block.UPDATE_ALL);
            for (int d = 1; d <= HOLE_DEPTH; d++) {
                BlockPos below = c.below(d);
                if (!breakable(level, below)) break;
                level.setBlock(below, air, Block.UPDATE_ALL);
                for (Direction side : Direction.Plane.HORIZONTAL) sealFluid(level, below.relative(side), cells);
            }
            if (shapeFar) {
                for (int up = 1; up <= 3; up++) {
                    if (breakable(level, c.above(up))) level.setBlock(c.above(up), air, Block.UPDATE_ALL);
                }
            }
        }
        if (!shapeFar) return;
        for (BlockPos c : cells) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos rim = c.relative(side);
                if (!cells.contains(rim) && level.getBlockState(rim).canBeReplaced()) {
                    level.setBlock(rim, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private static void sealFluid(ServerLevel level, BlockPos p, Set<BlockPos> cells) {
        if (cells.contains(p.atY(cells.iterator().next().getY()))) return;
        if (!level.getFluidState(p).isEmpty()) level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static boolean breakable(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return !s.is(BlockTags.FEATURES_CANNOT_REPLACE) && s.getDestroySpeed(level, p) >= 0
                && level.getBlockEntity(p) == null;
    }

    /** The lit pool: portal blocks joined edge to edge at one height. */
    static Set<BlockPos> pool(ServerLevel level, BlockPos seed) {
        Block portal = BuiltInRegistries.BLOCK.get(PORTAL_BLOCK);
        Set<BlockPos> found = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(seed.immutable());
        while (!open.isEmpty() && found.size() < MAX_POOL) {
            BlockPos p = open.poll();
            if (found.contains(p) || !level.getBlockState(p).is(portal)) continue;
            found.add(p);
            for (Direction side : Direction.Plane.HORIZONTAL) open.add(p.relative(side));
        }
        return found;
    }

    @Nullable
    private static BlockPos nearestPortal(ServerLevel level, BlockPos around) {
        Block portal = BuiltInRegistries.BLOCK.get(PORTAL_BLOCK);
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(around.offset(-4, -4, -4), around.offset(4, 4, 4))) {
            if (level.getBlockState(p).is(portal) && p.distSqr(around) < bestDist) {
                bestDist = p.distSqr(around);
                best = p.immutable();
            }
        }
        return best;
    }

    /** Twilight Forest's lock: the advancement its config names (the Foundry Keeper's, in this pack). */
    private static boolean worthy(ServerPlayer player, boolean explain) {
        ResourceLocation lock = Reflect.lockFor(player);
        if (lock == null) return !Reflect.lockMissing;
        AdvancementHolder needed = player.server.getAdvancements().get(lock);
        if (needed == null) return false;
        if (player.getAdvancements().getOrStartProgress(needed).isDone()) return true;
        if (!explain) return false;
        long now = player.serverLevel().getGameTime();
        Long last = REFUSED.put(player.getUUID(), now);
        if (last == null || now - last >= REFUSE_EVERY) {
            // not yet worthy: the knock, and a ghost of the lock advancement's icon (the boss's trophy)
            Cue.want(player, Cue.hands(player), needed.value().display().map(d -> d.getIcon()).orElse(ItemStack.EMPTY));
        }
        return false;
    }

    /** When each refused player was last told, so standing in the pool knocks once every two seconds, not every tick. */
    private static final Map<UUID, Long> REFUSED = new ConcurrentHashMap<>();
    private static final long REFUSE_EVERY = 40;

    /** Twilight Forest's public statics, found once by name. */
    private static final class Reflect {
        private static Method transition;
        private static Method lock;
        private static boolean lockMissing;

        @Nullable
        static DimensionTransition createTransition(Entity entity, ServerLevel to, BlockPos aim)
                throws ReflectiveOperationException {
            if (transition == null) {
                transition = Class.forName("twilightforest.world.TFTeleporter").getMethod("createTransition",
                        Entity.class, ServerLevel.class, BlockPos.class, boolean.class);
            }
            return (DimensionTransition) transition.invoke(null, entity, to, aim, false);
        }

        @Nullable
        static ResourceLocation lockFor(Player player) {
            if (lockMissing) return null;
            try {
                if (lock == null) {
                    lock = Class.forName("twilightforest.config.TFConfig")
                            .getMethod("getPortalLockingAdvancement", Player.class);
                }
                return (ResourceLocation) lock.invoke(null, player);
            } catch (ReflectiveOperationException | RuntimeException e) {
                lockMissing = true;
                ExileCore.LOGGER.warn("Twilight pool lock unavailable, gated pools stay closed: {}", e.toString());
                return null;
            }
        }
    }
}

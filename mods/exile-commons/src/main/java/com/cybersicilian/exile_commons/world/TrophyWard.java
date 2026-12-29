package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.hunt.Ward;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The hunt trophy's verb, the ward (#299): a trophy (Exile Core's {@link HuntTrophies}: a head or hunt banner that
 * carries its species) mounted inside a settlement keeps that species from spawning naturally within the town's
 * bounds. Raids are untouched: their raiders are sent, not spawned by the world.
 *
 * <p>Each {@link Settlement} keeps its {@link Ward}; this keeps an immutable index from species to the towns that
 * ward it, rebuilt only when a trophy goes up or comes down. The spawn check is one lookup in that index, safe from
 * world-generation threads, and nothing ticks.
 *
 * <p>The founding rule (#367): trophies already hanging when a town is founded around them ward it from that day.
 * Founding looks once at the block entities of the town's loaded chunks ({@link #mountHanging}); heads and banners
 * are block entities, so it never reads the town's blocks one by one. Nothing ticks.
 *
 * <p>Stands (#367): a trophy held by a pedestal, statue or mannequin ({@code #exile_core:hunt/trophy_stands}) is
 * mounted where the stand is. Stands take their item by a right click or through their own menu, so using one looks
 * at it again the tick after, and again when its menu closes ({@link #recheck}).
 */
public final class TrophyWard {
    /** A town that wards a species: enough to test a spawn position against its bounds. */
    record Warded(String dimension, BlockPos center) {
        boolean contains(String dim, BlockPos pos) {
            return dimension.equals(dim) && TownGround.inColumn(center.getX(), center.getZ(), pos.getX(), pos.getZ());
        }
    }

    private static volatile Map<String, List<Warded>> index = Map.of();
    // Server thread. Store ids only, so a forgotten town can never be mutated through the index.
    private static Map<String, Map<BlockPos, List<UUID>>> mounts = Map.of();

    private TrophyWard() {}

    public static void init() {
        NeoForge.EVENT_BUS.register(TrophyWard.class);
        ExileServices.installTrophyWards(TrophyWard::revealsNear);
    }

    // --- the spawn check ---

    /** True when a natural spawn of {@code type} at {@code pos} falls inside a town that wards it. */
    public static boolean blocks(EntityType<?> type, String dimension, BlockPos pos) {
        List<Warded> towns = index.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        if (towns == null) return false;
        for (Warded w : towns) if (w.contains(dimension, pos)) return true;
        return false;
    }

    @SubscribeEvent
    public static void onSpawnPlacement(MobSpawnEvent.SpawnPlacementCheck e) {
        MobSpawnType why = e.getSpawnType();
        if (why != MobSpawnType.NATURAL && why != MobSpawnType.CHUNK_GENERATION) return;
        if (index.isEmpty()) return;
        String dim = e.getLevel().getLevel().dimension().location().toString();
        if (blocks(e.getEntityType(), dim, e.getPos())) e.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
    }

    // --- mounting and taking down ---

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof ServerLevel level) mount(level, e.getPos(), e.getEntity() instanceof ServerPlayer p ? p : null);
    }

    /**
     * Mounts the trophy just placed at {@code pos} in the town around it, if it is a trophy, and tells the player who
     * hung it. Returns the town that now wards its species, or empty (not a trophy, or not in a town).
     */
    public static Optional<SettlementData.Town> mount(ServerLevel level, BlockPos pos, @Nullable ServerPlayer by) {
        Optional<ResourceLocation> species = HuntTrophies.mountedAt(level, pos);
        if (species.isEmpty()) return Optional.empty();
        boolean wards = HuntTrophies.wardsAt(level, pos); // a pelt rug only exhibits (#1236)
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> town = data.townAt(level, pos);
        town.ifPresent(t -> {
            if (wards) t.settlement.ward.mount(species.get().toString(), pos(pos));
            // One room scan, on hanging only: a trophy hung in a museum is also a donation (#756).
            if (RoomsAt.typeNear(level, pos).orElse(null) == RoomType.MUSEUM) t.settlement.exhibit(species.get().toString());
            changed(data);
        });
        if (by != null && wards) {
            if (town.isPresent()) Cue.done(level, pos);
            else Cue.no(by, pos, Why.PLACE); // The trophy is mounted, but wards no town here.
        }
        return town;
    }

    /**
     * A town has just been founded: every trophy already hanging in its loaded chunks wards it. Returns how many
     * mounted. Only hanging counts as a museum donation, so none of these does.
     */
    public static int mountHanging(ServerLevel level, SettlementData.Town town) {
        int r = TownGround.RADIUS, n = 0;
        BlockPos c = town.center;
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockPos p : List.copyOf(level.getChunk(cx, cz).getBlockEntities().keySet())) {
                    if (!TownGround.inColumn(c.getX(), c.getZ(), p.getX(), p.getZ())) continue;
                    Optional<ResourceLocation> species = HuntTrophies.mountedAt(level, p);
                    if (species.isEmpty() || !HuntTrophies.wardsAt(level, p)) continue;
                    town.settlement.ward.mount(species.get().toString(), pos(p));
                    n++;
                }
            }
        }
        if (n > 0) changed(SettlementData.get(level.getServer()));
        return n;
    }

    // --- stands ---

    /** The stand a player last used, looked at again when the menu it opened closes. */
    private record Used(ServerLevel level, BlockPos pos) {}

    private static final Map<UUID, Used> usedStands = new ConcurrentHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseStand(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer player)) return;
        BlockState state = level.getBlockState(e.getPos());
        if (!state.is(HuntTrophies.STANDS)) return;
        BlockPos pos = lowerHalf(state, e.getPos());
        usedStands.put(player.getUUID(), new Used(level, pos));
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> recheck(level, pos, player)));
    }

    @SubscribeEvent
    public static void onMenuClosed(PlayerContainerEvent.Close e) {
        Used used = usedStands.remove(e.getEntity().getUUID());
        if (used != null && e.getEntity() instanceof ServerPlayer p) recheck(used.level(), used.pos(), p);
    }

    /**
     * Looks again at the stand (or any trophy block) at {@code pos}: mounts the trophy it now holds, or takes down the
     * one it no longer does. Nothing happens when it still holds what was mounted.
     */
    public static void recheck(ServerLevel level, BlockPos pos, @Nullable ServerPlayer by) {
        Optional<ResourceLocation> species = HuntTrophies.mountedAt(level, pos);
        SettlementData data = SettlementData.get(level.getServer());
        Optional<String> was = data.townAt(level, pos).flatMap(t -> t.settlement.ward.at(pos(pos)));
        if (species.map(ResourceLocation::toString).equals(was)) return;
        if (was.isPresent()) takeDown(level, List.of(pos));
        if (species.isPresent()) mount(level, pos, by);
    }

    /** A two-block stand (a mannequin) keeps its items in its lower half. */
    private static BlockPos lowerHalf(BlockState state, BlockPos pos) {
        return state.getValues().containsValue(DoubleBlockHalf.UPPER) ? pos.below() : pos;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos lower = lowerHalf(e.getState(), e.getPos());
        takeDown(level, lower.equals(e.getPos()) ? List.of(e.getPos()) : List.of(e.getPos(), lower));
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel level && !index.isEmpty()) takeDown(level, e.getAffectedBlocks());
    }

    static void takeDown(ServerLevel level, List<BlockPos> positions) {
        if (positions.isEmpty() || mounts.isEmpty()) return;
        var here = mounts.get(level.dimension().location().toString());
        if (here == null) return;
        SettlementData data = null;
        boolean any = false;
        for (BlockPos p : positions) {
            var ids = here.get(p);
            if (ids == null) continue;
            if (data == null) data = SettlementData.get(level.getServer());
            for (UUID id : ids) {
                var town = data.town(id).orElse(null);
                if (town != null) any |= town.settlement.ward.unmount(pos(p)).isPresent();
            }
        }
        if (any) changed(data);
    }

    // --- the bestiary's question ---

    /**
     * True when a trophy of {@code species} hangs within {@link Ward#REVEAL_RADIUS} blocks of the player. A mount
     * whose block is loaded but no longer that trophy (pushed by a piston, replaced by a command) is taken down here.
     */
    public static boolean revealsNear(ServerPlayer player, ResourceLocation species) {
        String s = species.toString();
        if (!index.containsKey(s)) return false;
        ServerLevel level = player.serverLevel();
        String dim = level.dimension().location().toString();
        SettlementData data = SettlementData.get(level.getServer());
        Pos at = pos(player.blockPosition());
        for (SettlementData.Town t : data.towns()) {
            Ward ward = t.settlement.ward;
            if (!t.dimension.equals(dim) || !ward.near(s, at, Ward.REVEAL_RADIUS)) continue;
            for (Pos m : ward.mounts(s)) {
                if (!ward.near(s, at, Ward.REVEAL_RADIUS)) break;
                BlockPos bp = new BlockPos(m.x(), m.y(), m.z());
                if (bp.distSqr(player.blockPosition()) > (double) Ward.REVEAL_RADIUS * Ward.REVEAL_RADIUS) continue;
                if (!level.isLoaded(bp) || HuntTrophies.mountedAt(level, bp).map(species::equals).orElse(false)) return true;
                ward.unmount(m);
                changed(data);
            }
        }
        return false;
    }

    // --- the index ---

    /** Marks the settlements dirty and rebuilds the species index. */
    static void changed(SettlementData data) {
        data.setDirty();
        rebuild(data);
    }

    static void rebuild(SettlementData data) {
        Map<String, List<Warded>> next = new HashMap<>();
        Map<String, Map<BlockPos, List<UUID>>> byPosition = new HashMap<>();
        for (SettlementData.Town t : data.towns()) {
            if (t.settlement.ward.isEmpty()) continue;
            var here = byPosition.computeIfAbsent(t.dimension, k -> new HashMap<>());
            for (Pos p : t.settlement.ward.all().keySet())
                here.computeIfAbsent(new BlockPos(p.x(), p.y(), p.z()), k -> new ArrayList<>()).add(t.settlement.id);
            Warded w = new Warded(t.dimension, t.center);
            for (String species : t.settlement.ward.species()) next.computeIfAbsent(species, k -> new ArrayList<>()).add(w);
        }
        next.replaceAll((k, v) -> List.copyOf(v));
        mounts = byPosition;
        index = Map.copyOf(next);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent e) {
        rebuild(SettlementData.get(e.getServer()));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent e) {
        index = Map.of();
        mounts = Map.of();
        usedStands.clear();
    }

    /** For tests and commands: rebuild from the server's settlements now. */
    public static void refresh(MinecraftServer server) {
        rebuild(SettlementData.get(server));
    }

    private static Pos pos(BlockPos p) {
        return new Pos(p.getX(), p.getY(), p.getZ());
    }
}

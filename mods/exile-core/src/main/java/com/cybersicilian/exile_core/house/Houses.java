package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTyper;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Homes (Design tab: the home half of the XP multiplier). A player's home is the house around the bed they set their
 * spawn at: that bed's room and every enclosed room joined to it by doors ({@link HouseScan}). Each room is scored by
 * the one room rule ({@link HomeScore}), named by the pack's one {@link RoomTyper} (Commons' rules, the judge on a
 * close call), and the house scores by its best room of each kind.
 *
 * <p>No menus and no notices (Ian, 29 Nov 2026: on-screen exposition is ugly). Claiming is the vanilla act of setting
 * your spawn at a bed. The house answers in the world: a bell and a warm trace along its floor when it becomes your
 * home, a candle snuffed out when the room is draughty (not enclosed), and after you change it a chime and a few warm
 * motes where you built when it got better, a wisp of smoke when it got worse. The Ledger's Home spread draws the plan.
 *
 * <p>Houses rescan themselves a few seconds after a block changes in or around them, again once the room has
 * settled long enough for the judge (RoomJudge waits a minute), and every ten minutes while the owner is online.
 */
public final class Houses {
    /** Quiet time after the last block change before a rescan. */
    static final long RESCAN_AFTER_MS = 3_000;
    /** A settled room may go to the judge (Commons' RoomJudge.DEBOUNCE_MS is 60 s); look again just after. */
    static final long SETTLE_AFTER_MS = 65_000;
    static final long PENDING_RECHECK_MS = 15_000;
    static final int PENDING_CHECKS = 4;
    static final long PERIODIC_MS = 10 * 60_000;
    /** Score changes smaller than this pass without a sound. */
    static final double NOTICE_DELTA = 0.5;
    static final int MAX_TRACE = 320;

    private static final Map<UUID, Long> LAST_SCAN = new HashMap<>();

    private Houses() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Houses::onSetSpawn);
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> changed(e.getLevel(), e.getPos()));
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> changed(e.getLevel(), e.getPos()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) tick(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                HouseData.House h = HouseData.get(p.server).of(Characters.id(p));
                setScore(p, h == null ? 0 : h.score);
                if (h != null) h.rescanAtMs = System.currentTimeMillis();
            }
        });
    }

    /**
     * The owner's home score: the house's score with the owner's Construction furniture-value bonus
     * ({@code construction.furniture_value}, up to +20% at 99), so a builder's furniture counts for more.
     */
    static void setScore(ServerPlayer owner, double score) {
        ExileXp.of(owner).setHouseScore(score * (1.0 + ExileSkills.bonus(owner, "construction.furniture_value")));
    }

    // ---- Scanning ----------------------------------------------------------------------------------------------

    /**
     * One look at a house: the rooms found from {@code start}, each with its summary, and the scored records. Exile
     * Commons can call this for town buildings (#27).
     */
    public record Scanned(HouseScan.House house, List<RoomSummary> summaries, List<HouseData.Room> rooms, double score,
                          int[] frontDoors) {
        public static final Scanned NONE = new Scanned(new HouseScan.House(List.of(), List.of()), List.of(), List.of(), 0, new int[0]);
    }

    public static Scanned scan(ServerLevel level, BlockPos start, long lastChangeMs) {
        HouseScan.House house = HouseScan.scan(new LevelBlockGrid(level), new Pos(start.getX(), start.getY(), start.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!house.valid()) return Scanned.NONE;
        int[] b = house.bounds();
        String dim = level.dimension().location().toString();
        RoomTyper typer = ExileServices.roomTyper();
        List<RoomSummary> summaries = new ArrayList<>();
        List<HouseData.Room> rooms = new ArrayList<>();
        List<HomeScore.HouseRoom> scored = new ArrayList<>();
        for (RoomScan.Room room : house.rooms()) {
            RoomSummary summary = RoomSummaries.of(level, room);
            int[] rb = HouseScan.bounds(room);
            RoomTyper.Typed typed;
            try {
                typed = typer.type(summary, lastChangeMs, dim, rb);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.warn("Room typer failed; using furniture hints", ex);
                typed = RoomTyper.HINTS.type(summary, lastChangeMs, dim, rb);
            }
            if (typed == null) typed = RoomTyper.Typed.UNKNOWN;
            boolean bed = room.furniture().stream().anyMatch(p -> p.spec().category().equals("bed"));
            double score = HomeScore.houseRoomScore(room, 0);
            Pos s = room.interior().iterator().next();
            rooms.add(new HouseData.Room(new BlockPos(s.x(), s.y(), s.z()), typed.type(), typed.source(), score,
                    HomeScore.problems(room), bed, rb, HouseScan.plan(room, b[0], b[2])));
            summaries.add(summary);
            scored.add(new HomeScore.HouseRoom(typed.type(), score, bed));
        }
        int[] front = house.frontDoors().stream().mapToInt(p -> ((p.x() - b[0]) << 16) | ((p.z() - b[2]) & 0xffff))
                .distinct().toArray();
        return new Scanned(house, List.copyOf(summaries), List.copyOf(rooms), HomeScore.houseScore(scored), front);
    }

    // ---- Claiming ----------------------------------------------------------------------------------------------

    private static void onSetSpawn(PlayerSetSpawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || e.isForced() || e.getNewSpawn() == null) return;
        ServerLevel level = player.server.getLevel(e.getSpawnLevel());
        BlockPos bed = e.getNewSpawn();
        if (level == null || !level.getBlockState(bed).is(BlockTags.BEDS)) return;
        claim(player, level, bed.immutable());
    }

    /** Makes the house around {@code bed} the player's home (or tells them, in the world, why it isn't one). */
    public static void claim(ServerPlayer player, ServerLevel level, BlockPos bed) {
        HouseData data = HouseData.get(player.server);
        HouseData.House old = data.of(Characters.id(player));
        boolean same = old != null && bed.equals(old.bed) && level.dimension().location().toString().equals(old.dimension);
        if (same && old.found()) return; // sleeping in your own bed again: nothing to say
        Scanned s = scan(level, bed, System.currentTimeMillis());
        HouseData.House h = data.claim(Characters.id(player));
        h.dimension = level.dimension().location().toString();
        h.bed = bed;
        apply(h, s);
        h.settleAtMs = System.currentTimeMillis() + SETTLE_AFTER_MS;
        data.setDirty();
        LAST_SCAN.put(Characters.id(player), System.currentTimeMillis());
        setScore(player, h.score);
        Ledger.syncHud(player, false);
        if (s.house().valid()) {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7f, 0.9f);
            trace(player, level, s);
        } else {
            draught(player, level, bed);
        }
    }

    private static void apply(HouseData.House h, Scanned s) {
        h.rooms = s.rooms();
        h.score = s.score();
        h.bounds = s.house().valid() ? s.house().bounds() : new int[0];
        h.frontDoors = s.frontDoors();
    }

    // ---- Rescans -----------------------------------------------------------------------------------------------

    private static void changed(LevelAccessor accessor, BlockPos pos) {
        if (!(accessor instanceof ServerLevel level)) return;
        HouseData data = HouseData.get(level.getServer());
        String dim = level.dimension().location().toString();
        long now = System.currentTimeMillis();
        for (HouseData.House h : data.all()) {
            if (!h.near(dim, pos, 2)) continue;
            h.lastChangeMs = now;
            h.rescanAtMs = now + RESCAN_AFTER_MS;
            h.settleAtMs = now + SETTLE_AFTER_MS;
            h.pendingChecks = 0;
            h.changedAt = pos.immutable();
        }
    }

    private static void tick(MinecraftServer server) {
        HouseData data = HouseData.get(server);
        long now = System.currentTimeMillis();
        for (HouseData.House h : List.copyOf(data.all())) {
            ServerPlayer owner = Characters.awake(server, h.owner);
            boolean change = h.rescanAtMs > 0 && now >= h.rescanAtMs;
            boolean settle = h.settleAtMs > 0 && now >= h.settleAtMs;
            boolean periodic = owner != null && now - LAST_SCAN.getOrDefault(h.owner, 0L) >= PERIODIC_MS;
            if (!change && !settle && !periodic) continue;
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(h.dimension)));
            if (level == null || !level.isLoaded(h.bed)) continue; // stays due until the chunk is loaded
            if (change) h.rescanAtMs = 0;
            if (settle) h.settleAtMs = 0;
            rescan(data, h, level, owner, change);
        }
    }

    private static void rescan(HouseData data, HouseData.House h, ServerLevel level, ServerPlayer owner, boolean byChange) {
        long now = System.currentTimeMillis();
        LAST_SCAN.put(h.owner, now);
        if (!level.getBlockState(h.bed).is(BlockTags.BEDS)) {
            data.forget(h.owner); // the bed is gone, and with it the home
            if (owner != null) {
                ExileXp.of(owner).setHouseScore(0);
                Ledger.syncHud(owner, false);
            }
            return;
        }
        double before = h.score;
        boolean wasFound = h.found();
        Scanned s = scan(level, h.bed, h.lastChangeMs);
        apply(h, s);
        data.setDirty();
        if (h.rooms.stream().anyMatch(r -> r.source().equals("pending")) && h.pendingChecks < PENDING_CHECKS) {
            h.pendingChecks++;
            h.settleAtMs = Math.max(h.settleAtMs, now + PENDING_RECHECK_MS);
        }
        if (owner == null) return;
        setScore(owner, h.score);
        for (HouseData.Room r : h.rooms) {   // a typed room, every scan (state, not an event: never count it)
            if (!r.source().equals("pending")) ExileHints.fire(owner, "exile_core:room", r.type());
        }
        Ledger.syncHud(owner, false);
        if (h.found()) HomeCollections.review(owner, level, h);   // Hoarding, Curating
        if (!byChange || h.changedAt == null) return;
        BlockPos at = h.changedAt;
        h.changedAt = null;
        if (wasFound && !h.found()) {
            draught(owner, level, at);
        } else if (!wasFound && h.found()) {
            owner.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6f, 0.9f);
            trace(owner, level, s);
        } else if (h.score - before >= NOTICE_DELTA) {
            int tier = HomeScore.tier(h.rooms.stream().mapToDouble(HouseData.Room::score).max().orElse(0));
            owner.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.45f, 0.8f + 0.1f * tier);
            motes(owner, level, at, ParticleTypes.WAX_ON, 6);
        } else if (before - h.score >= NOTICE_DELTA) {
            owner.playNotifySound(SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.8f);
            motes(owner, level, at, ParticleTypes.SMOKE, 5);
        }
    }

    /** A player disputes what one of their rooms is: one more judge call, when the typer allows it. */
    public static boolean contest(ServerPlayer player, int roomIndex) {
        HouseData data = HouseData.get(player.server);
        HouseData.House h = data.of(Characters.id(player));
        if (h == null || roomIndex < 0 || roomIndex >= h.rooms.size()) return false;
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(h.dimension)));
        if (level == null) return false;
        HouseData.Room r = h.rooms.get(roomIndex);
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(level), new Pos(r.start().getX(), r.start().getY(), r.start().getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!room.enclosed()) return false;
        boolean asked = ExileServices.roomTyper().contest(RoomSummaries.of(level, room), h.dimension, HouseScan.bounds(room));
        if (asked) {
            h.pendingChecks = 0;
            h.settleAtMs = System.currentTimeMillis() + PENDING_RECHECK_MS;
            List<HouseData.Room> rooms = new ArrayList<>(h.rooms);
            rooms.set(roomIndex, new HouseData.Room(r.start(), r.type(), "pending", r.score(), r.problems(), r.bed(), r.bounds(), r.plan()));
            h.rooms = List.copyOf(rooms);
            data.setDirty();
        }
        return asked;
    }

    // ---- Feedback in the world ---------------------------------------------------------------------------------

    /** A warm trace along the floor's edge of every room, seen only by the owner. */
    static void trace(ServerPlayer player, ServerLevel level, Scanned s) {
        Map<Long, Integer> floor = new HashMap<>();
        for (RoomScan.Room room : s.house().rooms()) {
            for (Pos p : room.interior()) floor.merge(col(p.x(), p.z()), p.y(), Math::min);
        }
        Set<Long> cols = new HashSet<>(floor.keySet());
        int n = 0;
        for (Map.Entry<Long, Integer> e : floor.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey();
            boolean edge = !cols.contains(col(x + 1, z)) || !cols.contains(col(x - 1, z))
                    || !cols.contains(col(x, z + 1)) || !cols.contains(col(x, z - 1));
            if (!edge) continue;
            level.sendParticles(player, ParticleTypes.WAX_ON, false, x + 0.5, e.getValue() + 0.1, z + 0.5, 1, 0.15, 0.02, 0.15, 0.0);
            if (++n >= MAX_TRACE) break;
        }
    }

    /** Not enclosed: a draught snuffs a candle at the bed. */
    static void draught(ServerPlayer player, ServerLevel level, BlockPos at) {
        player.playNotifySound(SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 0.7f);
        motes(player, level, at, ParticleTypes.CLOUD, 4);
    }

    private static void motes(ServerPlayer player, ServerLevel level, BlockPos at, ParticleOptions type, int count) {
        level.sendParticles(player, type, false, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, count, 0.25, 0.25, 0.25, 0.01);
    }

    private static long col(int x, int z) { return ((long) x << 32) | (z & 0xffffffffL); }
}

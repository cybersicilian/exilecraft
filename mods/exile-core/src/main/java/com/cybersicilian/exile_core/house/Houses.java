package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile.rules.Aesthetics;
import com.cybersicilian.exile.rules.BedRights;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.RoomTyper;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.skills.ConstructionPerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.cybersicilian.exile_core.event.NicheActs;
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
 * Only a change's rescan walks the house afresh; the others reuse the last walk while none of its chunks has changed
 * ({@link ChunkStamps}, #3419), and read its rooms again (their animals, the season, what the judge said, the lease).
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
        OthersBeds.init();
        BedBuilders.init();   // who built a house, for Property (#3016)
        NeoForge.EVENT_BUS.addListener(Houses::onSetSpawn);
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> changed(e.getLevel(), e.getPos()));
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> changed(e.getLevel(), e.getPos()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) tick(e.getServer());
            if (e.getServer().getTickCount() % 200 == 100) Leases.lapseAll(e.getServer());   // a lapsed bunk's spawn (#2765)
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                Leases.lapse(p);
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
        int displays = com.cybersicilian.exile_core.event.NicheActs.memo(owner).getInt("displayKinds");
        double exhibitBonus = Math.min(score, displays) * ExileSkills.bonus(owner, "curating.home_score_displays");
        ExileXp.of(owner).setHouseScore(score * (1.0 + ExileSkills.bonus(owner, "construction.furniture_value")) + exhibitBonus);
    }

    // ---- Scanning ----------------------------------------------------------------------------------------------

    /**
     * One look at a house: the rooms found from {@code start}, each with its summary, and the scored records. Exile
     * Commons can call this for town buildings (#27).
     */
    public record Scanned(HouseScan.House house, List<RoomSummary> summaries, List<HouseData.Room> rooms,
                          List<RoomScore> scores, double score, int[] frontDoors) {
        public static final Scanned NONE = new Scanned(new HouseScan.House(List.of(), List.of()), List.of(), List.of(), List.of(), 0, new int[0]);

        /** A tenant's part of it: the bed's room (the first) and the rooms everyone shares, not the other bedrooms. */
        Scanned lodging() {
            List<Integer> in = java.util.stream.IntStream.range(0, rooms.size())
                    .filter(i -> i == 0 || !rooms.get(i).type().equals("bedroom")).boxed().toList();
            List<HouseData.Room> kept = in.stream().map(rooms::get).toList();
            return new Scanned(house, in.stream().map(summaries::get).toList(), kept, in.stream().map(scores::get).toList(),
                    HomeScore.houseScore(kept.stream().map(r -> new HomeScore.HouseRoom(r.type(), r.score(), r.bed())).toList()), frontDoors);
        }
    }

    /** A room's lack in vacuum: enclosed, but not behind an airlock (the clean room's SEALED test, #1075). */
    public static final String UNSEALED = "unsealed";

    public static Scanned scan(ServerLevel level, BlockPos start, long lastChangeMs) { return scan(level, start, lastChangeMs, null); }

    /** As {@link #scan(ServerLevel, BlockPos, long)}, reading the rooms of an earlier walk ({@code walked}) when given. */
    static Scanned scan(ServerLevel level, BlockPos start, long lastChangeMs, HouseScan.House walked) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        HouseScan.House house = walked != null ? walked : HouseScan.scan(grid, new Pos(start.getX(), start.getY(), start.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!house.valid()) return Scanned.NONE;
        int[] b = house.bounds();
        String dim = level.dimension().location().toString();
        boolean airless = com.cybersicilian.exile_core.world.GrowRooms.vacuum(level);
        RoomTyper typer = ExileServices.roomTyper();
        List<RoomSummary> summaries = new ArrayList<>();
        List<HouseData.Room> rooms = new ArrayList<>();
        List<RoomScore> scores = new ArrayList<>();
        List<HomeScore.HouseRoom> scored = new ArrayList<>();
        for (RoomScan.Room room : house.rooms()) {
            DampRooms.observe(level, room);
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
            RoomScore counted = RoomScore.of(room, 0);
            List<String> problems = HomeScore.problems(room);
            if (airless && problems.isEmpty() && !com.cybersicilian.exile.rules.CleanRoom.sealed(summary,
                    com.cybersicilian.exile_core.world.CleanRooms.INSTANCE.spec())) {
                problems = new ArrayList<>(problems);
                problems.add(UNSEALED);   // in vacuum a room is lived in only behind an airlock (#1075)
            }
            double score = problems.isEmpty() ? counted.total() : 0;
            Pos s = room.interior().iterator().next();
            rooms.add(new HouseData.Room(new BlockPos(s.x(), s.y(), s.z()), typed.type(), typed.source(), score,
                    problems, bed, rb, HouseScan.plan(room, b[0], b[2]), RoomReading.of(level, room, counted, b[0], b[2]),
                    RoomLevels.of(grid, room, b[0], b[2]), RoomCutaway.of(level, room, rb)));
            summaries.add(summary);
            scores.add(counted);
            scored.add(new HomeScore.HouseRoom(typed.type(), score, bed));
        }
        int[] front = house.frontDoors().stream().mapToInt(p -> ((p.x() - b[0]) << 16) | ((p.z() - b[2]) & 0xffff))
                .distinct().toArray();
        return new Scanned(house, List.copyOf(summaries), List.copyOf(rooms), List.copyOf(scores), HomeScore.houseScore(scored), front);
    }

    // ---- Claiming ----------------------------------------------------------------------------------------------

    private static void onSetSpawn(PlayerSetSpawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || e.isForced() || e.getNewSpawn() == null) return;
        ServerLevel level = player.server.getLevel(e.getSpawnLevel());
        BlockPos bed = e.getNewSpawn();
        if (level == null || !level.getBlockState(bed).is(BlockTags.BEDS)) return;
        claim(player, level, bed.immutable());
    }

    /**
     * Makes the house around {@code bed} the player's home (or tells them, in the world, why it isn't one). Someone
     * else's bed or building ({@link OthersBeds}) makes no home, and leaves the one they have alone.
     */
    public static void claim(ServerPlayer player, ServerLevel level, BlockPos bed) {
        if (level.getBlockState(bed).is(NicheActs.BEDROLLS)) return;
        HouseData data = HouseData.get(player.server);
        HouseData.House old = data.of(Characters.id(player));
        boolean same = old != null && bed.equals(old.bed) && level.dimension().location().toString().equals(old.dimension);
        if (same && old.found()) return; // sleeping in your own bed again: nothing to say
        long stamp = ChunkStamps.version(level);
        Scanned s = scan(level, bed, System.currentTimeMillis());
        boolean lodging = Leases.lodges(level, Characters.id(player), bed, s.house());
        if (!lodging && (OthersBeds.theirs(level, bed, s.house(), player)
                || OthersBeds.slept(level, bed, s.house(), BedRights.firstRoom(s.house())))) {
            Cue.no(player, bed, Why.OWNED);   // a guest here; any home of theirs stays
            return;
        }
        if (lodging) s = s.lodging();
        HouseData.House h = data.claim(Characters.id(player));
        if (!same) h.seats.clear();
        h.dimension = level.dimension().location().toString();
        h.bed = bed;
        h.lodging = lodging;
        apply(data, h, s, ConstructionPerks.of(h.owner, player));
        walked(h, s, stamp);
        h.settleAtMs = System.currentTimeMillis() + SETTLE_AFTER_MS;
        data.setDirty();
        LAST_SCAN.put(Characters.id(player), System.currentTimeMillis());
        var state = com.cybersicilian.exile_core.event.NicheActs.memo(player);
        state.remove("displayKinds");
        state.remove("hoardGoods");
        setScore(player, h.score);
        Ledger.syncHud(player, false);
        if (s.house().valid()) {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7f, 0.9f);
            trace(player, level, lodging ? s.house().rooms().subList(0, 1) : s.house().rooms());
        } else {
            draught(player, level, bed);
        }
    }

    /**
     * Takes a scan for the home's, its looks as the Realtor assessed them: a room nobody has assessed has none. The
     * owner's Construction perks ({@link ConstructionPerks}: Leaded Lights, Skylights, Heirloom) score their rooms.
     */
    private static void apply(HouseData data, HouseData.House h, Scanned s, ConstructionPerks.Builder builder) {
        List<HouseData.Room> rooms = new ArrayList<>();
        List<HomeScore.HouseRoom> scored = new ArrayList<>();
        for (int i = 0; i < s.rooms().size(); i++) {
            HouseData.Room r = s.rooms().get(i);
            RoomScore counted = ConstructionPerks.lit(s.scores().get(i), s.summaries().get(i), builder);
            Assessment a = h.assessment(r.bounds());
            RoomScore score = counted.assessed(a == null ? 0 : Aesthetics.worth(a.verdict().grade(), a.looks(), counted.looks()));
            boolean changed = a != null && !a.fingerprint().equals(s.summaries().get(i).fingerprint());
            double total = score.total() + ConstructionPerks.heirloom(score, builder);
            HouseData.Room read = r.read(r.problems().isEmpty() ? total : 0, r.reading().judged(score, a, changed));
            rooms.add(read);
            scored.add(new HomeScore.HouseRoom(read.type(), read.score(), read.bed()));
        }
        h.rooms = List.copyOf(rooms);
        h.score = HomeScore.houseScore(scored);
        data.bounds(h, s.house().valid() ? s.house().bounds() : new int[0]);
        h.frontDoors = s.frontDoors();
    }

    // ---- Rescans -----------------------------------------------------------------------------------------------

    private static void changed(LevelAccessor accessor, BlockPos pos) {
        if (!(accessor instanceof ServerLevel level)) return;
        HouseData data = HouseData.get(level.getServer());
        String dim = level.dimension().location().toString();
        long now = System.currentTimeMillis();
        for (HouseData.House h : data.candidates(dim, pos)) {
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
            lose(data, h, owner); // the bed is gone, and with it the home
            return;
        }
        double before = h.score;
        boolean wasFound = h.found();
        long stamp = ChunkStamps.version(level);
        boolean clean = !byChange && h.walked != null && ChunkStamps.unchanged(level, h.walkedChunks, h.walkedStamp);
        Scanned s = scan(level, h.bed, h.lastChangeMs, clean ? h.walked : null);
        if (!clean) walked(h, s, stamp);
        boolean lodging = Leases.lodges(level, h.owner, h.bed, s.house());
        if (!lodging && OthersBeds.theirs(level, h.bed, s.house(), owner)) {
            lose(data, h, owner); // the lease ran out, or it was claimed before this was checked, or joined since to someone's house
            return;
        }
        if (lodging) s = s.lodging();
        h.lodging = lodging;
        apply(data, h, s, ConstructionPerks.of(h.owner, owner));
        data.setDirty();
        if (h.rooms.stream().anyMatch(r -> r.source().equals("pending")) && h.pendingChecks < PENDING_CHECKS) {
            h.pendingChecks++;
            h.settleAtMs = Math.max(h.settleAtMs, now + PENDING_RECHECK_MS);
        }
        if (owner == null) return;
        if (h.found()) HomeCollections.review(owner, level, h);
        setScore(owner, h.score);
        for (HouseData.Room r : h.rooms) {   // a typed room, every scan (state, not an event: never count it)
            if (!r.source().equals("pending")) ExileHints.fire(owner, "exile_core:room", r.type());
        }
        // a home, by its dimension: above_the_sky/moon_home matches rocketnautics:moon (#3228, #1075)
        if (h.found()) ExileHints.fire(owner, "exile_core:home", h.dimension);
        Ledger.syncHud(owner, false);
        if (!byChange || h.changedAt == null) return;
        BlockPos at = h.changedAt;
        h.changedAt = null;
        if (wasFound && !h.found()) {
            draught(owner, level, at);
        } else if (!wasFound && h.found()) {
            owner.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.6f, 0.9f);
            trace(owner, level, lodging ? s.house().rooms().subList(0, 1) : s.house().rooms());
        } else if (h.score - before >= NOTICE_DELTA) {
            int tier = HomeScore.tier(h.rooms.stream().mapToDouble(HouseData.Room::score).max().orElse(0));
            owner.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.45f, 0.8f + 0.1f * tier);
            motes(owner, level, at, ParticleTypes.WAX_ON, 6);
        } else if (before - h.score >= NOTICE_DELTA) {
            owner.playNotifySound(SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.8f);
            motes(owner, level, at, ParticleTypes.SMOKE, 5);
        }
    }

    /** Keeps a fresh walk of the house for the rescans that follow while its chunks stay clean; none for no house. */
    private static void walked(HouseData.House h, Scanned s, long stamp) {
        boolean valid = s.house().valid();
        h.walked = valid ? s.house() : null;
        h.walkedStamp = stamp;
        h.walkedChunks = valid ? ChunkStamps.chunksOf(s.house().bounds(), 2) : null;
    }

    private static void lose(HouseData data, HouseData.House h, ServerPlayer owner) {
        data.forget(h.owner);
        if (owner == null) return;
        ExileXp.of(owner).setHouseScore(0);
        Ledger.syncHud(owner, false);
    }

    /** Whether the bed is the one some player's home is claimed by, or rented (townsfolk leave it alone). */
    public static boolean isHomeBed(ServerLevel level, BlockPos bed) {
        if (level.getBlockState(bed).is(NicheActs.BEDROLLS)) return false;
        if (Leases.rented(level, bed)) return true;
        String dim = level.dimension().location().toString();
        return HouseData.get(level.getServer()).all().stream()
                .anyMatch(h -> dim.equals(h.dimension) && h.bed != null && h.bed.distManhattan(bed) <= 1);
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
            rooms.set(roomIndex, r.pending());
            h.rooms = List.copyOf(rooms);
            data.setDirty();
        }
        return asked;
    }

    // ---- The Realtor (docs/houses.md) --------------------------------------------------------------------------

    /** A room of someone's home as it stands now, for whoever is assessing it. */
    public record Viewing(HouseData.Room room, RoomSummary summary, RoomScore score, String dimension, int[] bounds) {}

    /** How many of the player's rooms a Realtor has yet to see as they are now; -1 without a home. */
    public static int unseen(ServerPlayer owner) {
        HouseData.House h = HouseData.get(owner.server).of(Characters.id(owner));
        return h == null || !h.found() ? -1 : (int) h.rooms.stream().filter(HouseData.Room::unseen).count();
    }

    /** The actual home dimension. Resolving it never requests a chunk. */
    public static ServerLevel homeLevel(ServerPlayer owner) {
        var home = HouseData.get(owner.server).of(Characters.id(owner));
        var id = home == null || home.dimension == null ? null : ResourceLocation.tryParse(home.dimension);
        return id == null ? null : owner.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** Whether the player's home is in the dimension they stand in. */
    public static boolean homeHere(ServerPlayer owner) {
        HouseData.House h = HouseData.get(owner.server).of(Characters.id(owner));
        return h != null && h.dimension.equals(owner.level().dimension().location().toString());
    }

    /**
     * The bed the player's home is claimed by, when that home is in {@code dimension}. For those whose bed is not their
     * spawn (Shallow Grave sets none), so what points or sends things home still finds it.
     */
    public static Optional<BlockPos> homeBed(ServerPlayer owner, ResourceKey<net.minecraft.world.level.Level> dimension) {
        HouseData.House h = HouseData.get(owner.server).of(Characters.id(owner));
        return h != null && h.bed != null && h.dimension.equals(dimension.location().toString()) ? Optional.of(h.bed) : Optional.empty();
    }

    /** The player's bed in {@code dimension}: the spawn they set there, else their home's bed there, else null. */
    public static BlockPos bed(ServerPlayer p, ResourceKey<net.minecraft.world.level.Level> dimension) {
        if (p.getRespawnPosition() != null && p.getRespawnDimension() == dimension) return p.getRespawnPosition();
        return homeBed(p, dimension).orElse(null);
    }

    /** All awake owners here, including overlapping homes. Resolve character identity at use time. */
    public static List<ServerPlayer> ownersAt(ServerLevel level, BlockPos at) {
        var data = HouseData.get(level.getServer());
        var owners = new ArrayList<ServerPlayer>();
        for (var house : data.candidates(level.dimension().location().toString(), at)) {
            if (!house.contains(level.dimension().location().toString(), at)) continue;
            ServerPlayer owner = Characters.awake(level.getServer(), house.owner);
            if (owner != null && owner.level() == level && homeHere(owner)) owners.add(owner);
        }
        return owners;
    }

    /** Whether this block is inside a room of the player's own home, in the dimension they stand in. */
    public static boolean inHome(ServerPlayer owner, BlockPos at) {
        HouseData.House h = HouseData.get(owner.server).of(Characters.id(owner));
        return h != null && h.contains(owner.level().dimension().location().toString(), at);
    }

    /** The room of their own home the player stands in, if a Realtor has yet to see it as it is now. */
    public static Optional<Viewing> viewing(ServerPlayer owner) {
        HouseData.House h = HouseData.get(owner.server).of(Characters.id(owner));
        if (h == null || !homeHere(owner)) return Optional.empty();
        BlockPos at = owner.blockPosition();
        HouseData.Room r = h.rooms.stream().filter(x -> x.unseen() && x.holds(at)).findFirst().orElse(null);
        if (r == null) return Optional.empty();
        ServerLevel level = owner.serverLevel();
        RoomScan.Room room = RoomScan.scan(new LevelBlockGrid(level), new Pos(r.start().getX(), r.start().getY(), r.start().getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        if (!room.enclosed()) return Optional.empty();
        return Optional.of(new Viewing(r, RoomSummaries.of(level, room), RoomScore.of(room, 0), h.dimension, HouseScan.bounds(room)));
    }

    /** Records what a Realtor made of a room of this character's home, and scores the home again. */
    public static void assess(MinecraftServer server, UUID character, Viewing v, Aesthetics.Verdict verdict) {
        HouseData data = HouseData.get(server);
        HouseData.House h = data.of(character);
        if (h == null || !h.dimension.equals(v.dimension())) return;
        h.assess(new Assessment(v.bounds(), verdict, v.score().looks(), v.summary().fingerprint()));
        data.setDirty();
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(h.dimension)));
        if (level != null && level.isLoaded(h.bed)) rescan(data, h, level, Characters.awake(server, character), false);
    }

    // ---- Feedback in the world ---------------------------------------------------------------------------------

    /** A warm trace along the floor's edge of every room, seen only by the owner. */
    static void trace(ServerPlayer player, ServerLevel level, List<RoomScan.Room> rooms) {
        Map<Long, Integer> floor = new HashMap<>();
        for (RoomScan.Room room : rooms) {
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

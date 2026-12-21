package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.GrowRoom.Place;
import com.cybersicilian.exile.rules.GrowRoom.Spec;
import com.cybersicilian.exile.rules.GrowRoom.Test;
import com.cybersicilian.exile.rules.GrowRoom.Verdict;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The grow room (#2382, docs/food-late.md) in a real level: where the sky fails a crop on farmland (a sunless place,
 * sky light under {@link Spec#minSkyLight}, or out of its season), it grows only in a room {@link GrowRoom} passes LIT:
 * closed, with lit grow lights ({@link RoomClimates#GROW_LIGHTS}) for its floor. Plants of the dark
 * ({@link #SUNLESS_CROPS}) are exempt. Data: {@code data/<ns>/exile/grow_room/*.json} (the last file read wins).
 * <ul>
 *   <li>{@link #holds}: asked from {@code FieldWater.onPre}; scans only where the sky fails the crop, as frost does.</li>
 *   <li>{@link #greenhouse}: Serene Seasons' greenhouse test ({@code SeasonalCropGrowthHandlerMixin}); an
 *   out-of-season crop in a lit room grows as in season.</li>
 *   <li>{@link #cleanAir}: the clean greenhouse (Act 7, #2385), a room that passes SEALED and FILTERED; asked by
 *   {@code PollutionEvents.onCropGrow} (no smog slow-down) and {@code food.GrownWhere} (no toxin stamp).</li>
 *   <li>{@link #lampLit}: the room carbon dioxide feeds (#3120): a crop that grows in a lit room where the air holds
 *   carbon dioxide may grow a second step and takes some of it out of the air ({@code PollutionEvents.onCropGrown}).</li>
 * </ul>
 * Verdicts are cached per 4x4x4 cell for {@link RoomClimates#REFRESH_TICKS}, so a field scans its room a few times a
 * minute. A failing crop shows the players near it a ghost of what the room lacks ({@code shows}), as the clean room
 * does; the first farmland tilled where the sky fails stands a process card ({@code exile_core:grow_room}).
 */
public final class GrowRooms extends SimpleJsonResourceReloadListener {
    public static final GrowRooms INSTANCE = new GrowRooms();
    /** Plants of the dark, which grow anywhere: mushrooms, nether wart, the deep worlds' own crops. */
    public static final TagKey<Block> SUNLESS_CROPS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crops/sunless"));
    /** The hint trigger fired when farmland is tilled where the sky fails a crop; its subject says why. */
    public static final String TILLED = "exile_core:grow_room";
    private static final double CUE_RANGE = 8.0;
    private static final Set<Test> LIT = Set.copyOf(EnumSet.of(Test.LIT));

    private record Key(ResourceKey<Level> dim, long cell, Set<Test> needs) {}
    /** A verdict and whether the room was closed at all: only a closed room that fails shows its ghost for clean air. */
    private record Cached(long at, Verdict verdict, boolean enclosed) {}

    private volatile Spec spec = Spec.DEFAULT;
    private volatile GrowRoom.Carbon carbon = GrowRoom.Carbon.DEFAULT;
    private volatile Set<ResourceLocation> sunless = Set.of(
            ResourceLocation.fromNamespaceAndPath("deeperdarker", "otherside"), ResourceLocation.withDefaultNamespace("the_end"));
    /** Airless places (#1075): a crop grows only in a sealed room, and a home scores only when sealed. */
    private volatile Set<ResourceLocation> vacuum = Set.of(
            ResourceLocation.fromNamespaceAndPath("rocketnautics", "moon"), ResourceLocation.fromNamespaceAndPath("rocketnautics", "deep_space"));
    private volatile Map<Test, Item> shows = Map.of(Test.LIT, Items.GLOWSTONE);
    private final Map<Key, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, Cached> e) { return size() > 512; }
    };

    private GrowRooms() { super(new Gson(), "exile/grow_room"); }

    /**
     * A formed house that judges itself from its own parts (the formed greenhouse, #2381), asked before the room scan:
     * its verdict where one stands over {@code pos}, else empty and the scan decides.
     */
    @FunctionalInterface
    public interface Formed { Optional<Verdict> judge(ServerLevel level, BlockPos pos, Set<Test> needs); }

    private static volatile Formed formed = (level, pos, needs) -> Optional.empty();

    /** Called once by the formed greenhouse ({@code Greenhouses}), so this package needs no line for it. */
    public static void installFormed(Formed judge) { formed = judge; }

    /** Called from {@code FieldWater.init}: the data and the process card on tilling. */
    static void init() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(INSTANCE));
        NeoForge.EVENT_BUS.addListener(GrowRooms::onTill);
    }

    public Spec spec() { return spec; }

    /** How carbon dioxide feeds a lit room's crops (#3120; the data's {@code carbon_dioxide} block). */
    public GrowRoom.Carbon carbon() { return carbon; }

    /**
     * Is the crop at {@code crop} in a closed, lamp-lit room (one that passes LIT), whether or not the sky fails it
     * there? The room carbon dioxide feeds (#3120): asked by {@code PollutionEvents.onCropGrown} only where the air
     * holds carbon dioxide, so clean country scans nothing. Plants of the dark are not fed.
     */
    public static boolean lampLit(ServerLevel level, BlockPos crop, BlockState state) {
        return !state.is(SUNLESS_CROPS) && INSTANCE.cached(level, crop, LIT).verdict.passes();
    }

    /** Is {@code level} a sunless place (the data's {@code sunless} list)? */
    public static boolean sunless(Level level) { return INSTANCE.sunless.contains(level.dimension().location()); }

    /** Is {@code level} airless (the data's {@code vacuum} list, #1075)? */
    public static boolean vacuum(Level level) { return INSTANCE.vacuum.contains(level.dimension().location()); }

    /** Where the crop at {@code pos} stands, as the sky sees it (in season: Serene Seasons gates that on its own). */
    public static Place place(Level level, BlockPos pos) {
        return new Place(sunless(level), level.getBrightness(LightLayer.SKY, pos), false, vacuum(level));
    }

    /**
     * Does the room hold back the crop at {@code crop} (on farmland)? Only where the sky fails it (plants of the dark
     * never) or the air does (a vacuum: every crop, unless sealed, #1075). When it does and the verdict is fresh, the players near see the ghost of what the room lacks.
     */
    public static boolean holds(ServerLevel level, BlockPos crop, BlockState state) {
        Place here = place(level, crop);
        if (state.is(SUNLESS_CROPS) && !here.vacuum()) return false;   // plants of the dark still need air
        Set<Test> needs = GrowRoom.needs(here, INSTANCE.spec);
        if (state.is(SUNLESS_CROPS)) needs.remove(Test.LIT);
        if (needs.isEmpty()) return false;
        Cached c = INSTANCE.cached(level, crop, needs);
        if (c.verdict.passes()) return false;
        if (c.at == level.getGameTime()) INSTANCE.cueFailure(level, crop, c.verdict.failed().orElseThrow());
        return true;
    }

    /**
     * Is the crop at {@code crop} in a grow room that keeps it in season: a room that passes LIT? The lamp rung of the
     * one greenhouse ladder: crops ask {@code Greenhouses.shelters}, which asks this after the formed greenhouse.
     * Always on the client (the server decides).
     */
    public static boolean greenhouse(Level level, BlockPos crop) {
        if (!(level instanceof ServerLevel server)) return true;
        if (level.getBlockState(crop).is(SUNLESS_CROPS)) return true;
        return INSTANCE.cached(server, crop, LIT).verdict.passes();
    }

    /**
     * Is the crop at {@code crop} in a clean greenhouse: a room that passes SEALED and FILTERED ({@link GrowRoom#CLEAN_AIR})?
     * Asked only where the air is polluted, so clean country scans nothing. When a closed room fails and the verdict is
     * fresh, the players near see the ghost of what it lacks (an iron door, an encased fan); an open field shows none.
     */
    public static boolean cleanAir(ServerLevel level, BlockPos crop) {
        Cached c = INSTANCE.cached(level, crop, GrowRoom.CLEAN_AIR);
        if (c.verdict.passes()) return true;
        if (c.enclosed && c.at == level.getGameTime()) INSTANCE.cueFailure(level, crop, c.verdict.failed().orElseThrow());
        return false;
    }

    /** The grow room verdict for the room around {@code pos}, fresh, for the tests {@code needs} (commands, tests). */
    public static Verdict judge(Level level, BlockPos pos, Set<Test> needs) {
        if (level instanceof ServerLevel server) {
            Optional<Verdict> own = formed.judge(server, pos, needs);
            if (own.isPresent()) return own.get();
        }
        return GrowRoom.judge(RoomSummaries.around(level, pos), needs, INSTANCE.spec, CleanRooms.INSTANCE.spec());
    }

    /**
     * A grow light counts when lit: its {@code lit} state (a redstone lamp), else an {@code active} switch (powered
     * lamps), else always (glowstone, froglights, sea lanterns).
     */
    public static boolean lit(BlockState s) {
        if (s.hasProperty(BlockStateProperties.LIT)) return s.getValue(BlockStateProperties.LIT);
        for (Property<?> p : s.getProperties()) {
            if (p instanceof BooleanProperty b && p.getName().equals("active")) return s.getValue(b);
        }
        return true;
    }

    private synchronized Cached cached(ServerLevel level, BlockPos pos, Set<Test> needs) {
        Key key = new Key(level.dimension(), BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2), needs);
        long now = level.getGameTime();
        Cached c = cache.get(key);
        if (c == null || now - c.at >= RoomClimates.REFRESH_TICKS || now < c.at) {
            Optional<Verdict> own = formed.judge(level, pos, needs);
            if (own.isPresent()) {
                c = new Cached(now, own.get(), true);
                cache.put(key, c);
                return c;
            }
            // This cache only serves pass/fail and the first missing test. An open field
            // fails light or sealing before filtration, without inspecting its furniture.
            var scan = RoomSummaries.roomAround(level, pos, RoomScan.DEFAULT_MAX_VOLUME);
            boolean needsRoom = needs.contains(Test.LIT) || needs.contains(Test.SEALED);
            RoomSummary room = scan == null || (!scan.enclosed() && needsRoom) ? null : RoomSummaries.of(level, scan);
            Verdict v = GrowRoom.judge(room, needs, spec, CleanRooms.INSTANCE.spec());
            c = new Cached(now, v, room != null && room.climate().enclosed());
            cache.put(key, c);
        }
        return c;
    }

    private void cueFailure(ServerLevel level, BlockPos pos, Test failed) {
        ItemStack ghost = new ItemStack(shows.getOrDefault(failed, Items.BARRIER));
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(pos.getCenter()) <= CUE_RANGE * CUE_RANGE) Cue.want(p, pos, ghost);
        }
    }

    /** Farmland tilled where the sky fails a crop: the process card ("Crops here need a lit room") stands by it. */
    private static void onTill(BlockEvent.BlockToolModificationEvent e) {
        if (e.isSimulated() || e.getItemAbility() != ItemAbilities.HOE_TILL) return;
        if (!(e.getPlayer() instanceof ServerPlayer player) || !(e.getLevel() instanceof ServerLevel level)) return;
        // The event fires before the block answers, so read vanilla's tillables (or a listener's farmland) here.
        BlockState was = e.getState(), now = e.getFinalState();
        boolean tills = was.is(Blocks.GRASS_BLOCK) || was.is(Blocks.DIRT) || was.is(Blocks.DIRT_PATH)
                || (now != null && now.is(Blocks.FARMLAND));
        if (!tills || !level.getBlockState(e.getPos().above()).isAir()) return;
        Place here = place(level, e.getPos().above());
        if (!GrowRoom.skyFails(here, INSTANCE.spec)) return;
        ExileHints.fire(player, TILLED, here.sunless() ? "sunless" : "dark",
                HintTip.Where.of(Blocks.FARMLAND.defaultBlockState(), e.getPos()));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        synchronized (this) { cache.clear(); }
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                spec = new Spec(GsonHelper.getAsInt(o, "floor_per_lamp", Spec.DEFAULT.floorPerLamp()),
                        GsonHelper.getAsInt(o, "min_sky_light", Spec.DEFAULT.minSkyLight()));
                Set<ResourceLocation> dims = new HashSet<>();
                GsonHelper.getAsJsonArray(o, "sunless").forEach(d -> dims.add(ResourceLocation.parse(d.getAsString())));
                sunless = Set.copyOf(dims);
                Set<ResourceLocation> airless = new HashSet<>();
                GsonHelper.getAsJsonArray(o, "vacuum", new com.google.gson.JsonArray())
                        .forEach(d -> airless.add(ResourceLocation.parse(d.getAsString())));
                vacuum = Set.copyOf(airless);
                JsonObject co2 = GsonHelper.getAsJsonObject(o, "carbon_dioxide", new JsonObject());
                carbon = new GrowRoom.Carbon(GsonHelper.getAsDouble(co2, "full_at", GrowRoom.Carbon.DEFAULT.fullAt()),
                        GsonHelper.getAsDouble(co2, "bonus", GrowRoom.Carbon.DEFAULT.bonus()),
                        GsonHelper.getAsDouble(co2, "uptake", GrowRoom.Carbon.DEFAULT.uptake()));
                Map<Test, Item> s = new EnumMap<>(Test.class);
                JsonObject sh = GsonHelper.getAsJsonObject(o, "shows", new JsonObject());
                for (Test t : Test.values()) {
                    if (sh.has(t.id())) s.put(t, BuiltInRegistries.ITEM.get(ResourceLocation.parse(sh.get(t.id()).getAsString())));
                }
                shows = s;
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad grow room file {}: {}", file, ex.getMessage());
            }
        });
    }
}

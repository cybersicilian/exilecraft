package com.cybersicilian.exile_legends.heat;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The heat hook. Event-driven only: {@link BlockEvent.NeighborNotifyEvent} fires whenever a block changes, and the
 * handler returns after one state check unless the changed block is fire or lava (a fire spreading, lava flowing) or
 * a hearth lighting (a campfire or furnace turning lit, heat on its four side walls). Then it reads the material table
 * for those neighbors, and, in a closed room above freezing (Core's room scan and climate, #436), for ice and snow
 * within {@link #THAW_RADIUS}.
 * At most {@link #BUDGET} heat events are handled per level per tick, so a lava lake flowing costs a fixed amount.
 */
public final class HeatEvents {
    static final int BUDGET = 16;
    /** Of those, how many may also look around for ice and snow to thaw (a 7x7x7 box each). */
    static final int THAW_BUDGET = 4;
    static final int THAW_RADIUS = 3;

    private HeatEvents() {}

    private static volatile HeatTable table = HeatTable.EMPTY;
    private static final Map<Block, HeatTable.Material> CACHE = new ConcurrentHashMap<>();
    private static final HeatTable.Material NONE = new HeatTable.Material("", HeatTable.NEVER, HeatTable.NEVER);
    /**
     * The block-to-material lookup. The stub reads materials.json; the materials-as-data work (#52) replaces it with
     * the one material table by calling {@link #install}.
     */
    private static volatile Function<BlockState, HeatTable.Material> lookup = HeatEvents::fromStubTable;

    private static long budgetTick = Long.MIN_VALUE;
    private static int budgetUsed;

    /** Replaces the stub table's lookup (for #52). Return null for blocks heat does not touch. */
    public static void install(Function<BlockState, HeatTable.Material> materials) {
        lookup = materials == null ? HeatEvents::fromStubTable : materials;
    }

    public static HeatTable table() { return table; }

    static void clearCache() { CACHE.clear(); }

    private static HeatTable.Material fromStubTable(BlockState state) {
        HeatTable.Material m = CACHE.computeIfAbsent(state.getBlock(), b -> {
            HeatTable.Material found = table.first(match -> matches(state, match));
            return found == null ? NONE : found;
        });
        return m == NONE ? null : m;
    }

    private static boolean matches(BlockState state, String match) {
        if (match.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(match.substring(1));
            return tag != null && state.is(TagKey.create(Registries.BLOCK, tag));
        }
        ResourceLocation id = ResourceLocation.tryParse(match);
        return id != null && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);
    }

    static void neighborNotify(BlockEvent.NeighborNotifyEvent event) {
        BlockState changed = event.getState();
        HeatRules.Source source = changed.is(BlockTags.FIRE) ? HeatRules.Source.FIRE
                : changed.getFluidState().is(FluidTags.LAVA) ? HeatRules.Source.LAVA
                : hearth(changed) ? HeatRules.Source.HEARTH : null;
        if (source == null || !HeatConfig.enabled() || !(event.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now != budgetTick) {
            budgetTick = now;
            budgetUsed = 0;
        }
        if (budgetUsed++ >= BUDGET) return;
        BlockPos at = event.getPos();
        HeatTable t = table;
        Boolean warmRoom = null;
        for (Direction d : Direction.values()) {
            // a hearth heats its side walls: the hay under a signal fire and the flue over a stove stay as they are
            if (source == HeatRules.Source.HEARTH && d.getAxis() == Direction.Axis.Y) continue;
            BlockPos n = at.relative(d);
            BlockState s = level.getBlockState(n);
            if (s.isAir()) continue;
            HeatTable.Material m = lookup.apply(s);
            if (m == null) continue;
            if (m.thaws() && warmRoom == null) warmRoom = warmRoom(level, at);
            boolean warm = m.thaws() && warmRoom && !level.canSeeSky(n.above());
            apply(level, n, s, HeatRules.react(m, source, t, warm), d.getOpposite(), source);
        }
        // Thawing is for heated rooms: a hearth or a lava channel indoors, not a forest fire or a lava lake.
        // The room scan is the dear part (a cave beside flowing lava is a new spot every event), so look for ice or snow
        // in the box first: lava with nothing frozen near it costs block reads only.
        if (budgetUsed <= THAW_BUDGET && frozenNear(level, at) && (warmRoom != null ? warmRoom : warmRoom(level, at))) {
            thawAround(level, at, source, t);
        }
    }

    /** Whether any ice or snow lies within {@link #THAW_RADIUS} of {@code at}. */
    private static boolean frozenNear(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r = THAW_RADIUS;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    BlockState s = level.getBlockState(m.setWithOffset(at, x, y, z));
                    if (s.is(BlockTags.ICE) || s.is(BlockTags.SNOW)) return true;
                }
            }
        }
        return false;
    }

    /** A campfire or furnace that is lit: the change that fires the event is it lighting. */
    private static boolean hearth(BlockState s) {
        return (s.is(BlockTags.CAMPFIRES) || s.getBlock() instanceof AbstractFurnaceBlock)
                && s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT);
    }

    /**
     * True when the heat is in a closed room (Core's room scan: {@link RoomClimates#inRoom}) whose climate is above
     * freezing, the fire itself counted: one hearth thaws a hut, but a cold room packed with ice stays frozen. Under open
     * sky it is never a room, so a forest fire costs no scan.
     */
    private static boolean warmRoom(ServerLevel level, BlockPos at) {
        if (level.canSeeSky(at.above())) return false;
        RoomClimate.Reading room = RoomClimates.inRoom(level, at);
        return room != null && room.warmth() != RoomClimate.Warmth.FREEZING;
    }

    private static void apply(ServerLevel level, BlockPos pos, BlockState state, HeatRules.Reaction r, Direction fromHeat,
                              HeatRules.Source source) {
        switch (r) {
            case IGNITE -> {
                // Vanilla already burns what it knows is flammable beside a flame; the table adds the rest. Vanilla
                // never burns anything from a hearth, so there the table decides it all.
                boolean vanillaBurns = source != HeatRules.Source.HEARTH && state.isFlammable(level, pos, fromHeat);
                if (vanillaBurns || level.random.nextFloat() > 0.3F) return;
                for (Direction d : Direction.values()) {
                    BlockPos side = pos.relative(d);
                    if (level.getBlockState(side).isAir()) {
                        level.setBlockAndUpdate(side, BaseFireBlock.getState(level, side));
                        return;
                    }
                }
            }
            case MELT -> {
                level.destroyBlock(pos, true);
                level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
            }
            case THAW -> thaw(level, pos, state);
            case NONE -> { }
        }
    }

    private static void thawAround(ServerLevel level, BlockPos at, HeatRules.Source source, HeatTable t) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int r = THAW_RADIUS;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    m.setWithOffset(at, x, y, z);
                    BlockState s = level.getBlockState(m);
                    if (!s.is(BlockTags.ICE) && !s.is(BlockTags.SNOW)) continue;
                    HeatTable.Material mat = lookup.apply(s);
                    if (mat == null || level.random.nextFloat() > 0.25F) continue;
                    // thawAround runs only in a warm room; an ice block poking out through the roof stays the weather's.
                    if (HeatRules.react(mat, source, t, !level.canSeeSky(m.above())) == HeatRules.Reaction.THAW) {
                        thaw(level, m.immutable(), s);
                    }
                }
            }
        }
    }

    private static void thaw(ServerLevel level, BlockPos pos, BlockState s) {
        boolean ice = s.is(BlockTags.ICE);
        level.setBlockAndUpdate(pos, ice && !level.dimensionType().ultraWarm() ? Blocks.WATER.defaultBlockState()
                : Blocks.AIR.defaultBlockState());
    }

    /** Loads data/&lt;ns&gt;/legends/heat/*.json: {"sources": {"fire": C, "lava": C, "hearth": C}, "materials": [rows]}. */
    static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() { super(new Gson(), "legends/heat"); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            List<HeatTable.Material> rows = new ArrayList<>();
            double fire = HeatTable.DEFAULT_FIRE_C, lava = HeatTable.DEFAULT_LAVA_C, hearth = HeatTable.DEFAULT_HEARTH_C;
            for (JsonElement json : files.values()) {
                if (!json.isJsonObject()) continue;
                JsonObject o = json.getAsJsonObject();
                if (o.has("sources")) {
                    JsonObject src = o.getAsJsonObject("sources");
                    if (src.has("fire")) fire = src.get("fire").getAsDouble();
                    if (src.has("lava")) lava = src.get("lava").getAsDouble();
                    if (src.has("hearth")) hearth = src.get("hearth").getAsDouble();
                }
                if (!o.has("materials")) continue;
                for (JsonElement e : o.getAsJsonArray("materials")) {
                    JsonObject row = e.getAsJsonObject();
                    String match = row.get("match").getAsString();
                    if (row.has("never") && row.get("never").getAsBoolean()) {
                        rows.add(HeatTable.Material.never(match));
                    } else {
                        rows.add(new HeatTable.Material(match,
                                row.has("ignite_c") ? row.get("ignite_c").getAsDouble() : HeatTable.NEVER,
                                row.has("melt_c") ? row.get("melt_c").getAsDouble() : HeatTable.NEVER));
                    }
                }
            }
            table = new HeatTable(rows, fire, lava, hearth);
            CACHE.clear();
        }
    }
}

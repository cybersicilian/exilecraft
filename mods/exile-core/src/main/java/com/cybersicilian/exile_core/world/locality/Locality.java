package com.cybersicilian.exile_core.world.locality;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.structure.PieceStage;
import com.cybersicilian.exile_core.world.structure.PieceStages;
import com.cybersicilian.exile_core.world.structure.PieceView;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Structures build with what is to hand where they stand (docs/material-locality.md, #3630). A {@link PieceStage}
 * before the structure rewrites: a judged template's piece ({@link LocalityTable#rule}) has its out-of-place materials
 * replaced by the region's own ({@link LocalMaterials}), the region read from the biome at the piece's middle, its
 * wealth from the template's rule. Data: {@code data/<ns>/exile/material_locality/*.json}, merged in file order.
 *
 * <p>Also answers which region a place is ({@link #region}), so a builder can choose its style by it
 * ({@code WayworksTowns.tradition}). The region is read from the generator's biome source, never a loaded chunk, so
 * the answer is the same before and while the chunk generates.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Locality extends SimpleJsonResourceReloadListener {
    /** Before the structure rewrites: a station built of the building's wood reads the local wood. */
    public static final int ORDER = PieceStages.REWRITES - 10;
    /** Pieces are judged by region cell, so the pieces of one village agree. */
    private static final int CELL = 64;
    private static final Locality INSTANCE = new Locality();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private volatile LocalityTable table = LocalityTable.EMPTY;

    private Locality() {
        super(new Gson(), "exile/material_locality");
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<JsonObject> ordered = new ArrayList<>();
        new TreeMap<>(files).forEach((id, json) -> {
            if (json.isJsonObject()) ordered.add(json.getAsJsonObject());
            else ExileCore.LOGGER.error("Material locality {} is not an object", id);
        });
        try {
            table = LocalityTable.parse(ordered);
            FAILED.clear();
            ExileCore.LOGGER.info("Material locality: {} regions, {} families, {} template rules",
                    table.regions().size(), table.families().size(), table.templates().size());
        } catch (RuntimeException ex) {
            ExileCore.LOGGER.error("Material locality is malformed: {}", ex.getMessage());
        }
    }

    public static LocalityTable table() {
        return INSTANCE.table;
    }

    // ---- Regions ----

    /** The region of a biome; null only before the tables load. */
    public static @Nullable LocalityTable.Region region(Holder<Biome> biome) {
        return INSTANCE.table.region(m -> matches(biome, m));
    }

    /** The region at a place, read from the generator's biomes. */
    public static @Nullable LocalityTable.Region region(BiomeSource source, Climate.Sampler sampler, int x, int y, int z) {
        return region(source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), sampler));
    }

    /** The region at a place in a level, read from its generator (no chunk is loaded). */
    public static @Nullable LocalityTable.Region region(ServerLevel level, int x, int y, int z) {
        ServerChunkCache chunks = level.getChunkSource();
        return region(chunks.getGenerator().getBiomeSource(), chunks.randomState().sampler(), x, y, z);
    }

    /**
     * The rock a place stands on, as a block id (#1775 country rock), or null where it is plain stone or has none.
     * Read from the generator alone, like the biome. Set by the mod that lays the rock.
     */
    @FunctionalInterface
    public interface RockSource {
        @Nullable String rockAt(ChunkGenerator generator, int x, int y, int z);
    }

    private static volatile RockSource rocks = (g, x, y, z) -> null;

    public static void rocks(RockSource source) {
        rocks = source;
    }

    /**
     * The region at a place as a builder sees it: its biome's region on the place's own country rock, which leads
     * its stones where the region takes a rock ({@link LocalityTable.Region#withRock}).
     */
    public static @Nullable LocalityTable.Region place(ServerLevel level, int x, int y, int z) {
        LocalityTable.Region region = region(level, x, y, z);
        if (region == null || region.rockAt() < 0) return region;
        String rock;
        try {
            rock = rocks.rockAt(level.getChunkSource().getGenerator(), x, y, z);
        } catch (RuntimeException ex) {
            return region;   // a rock that can't be read leaves the region as written
        }
        return region.withRock(INSTANCE.table.rockFamily(rock));
    }

    private static boolean matches(Holder<Biome> biome, String matcher) {
        ResourceLocation id = ResourceLocation.tryParse(matcher.startsWith("#") ? matcher.substring(1) : matcher);
        if (id == null) return false;
        return matcher.startsWith("#") ? biome.is(TagKey.create(Registries.BIOME, id)) : biome.is(id);
    }

    // ---- The stage ----

    static boolean registered(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl);
    }

    public static final PieceStage STAGE = new PieceStage() {
        @Override
        public boolean wants(List<StructureBlockInfo> infos) {
            LocalityTable t = INSTANCE.table;
            ResourceLocation id = PieceStages.template();
            return id != null && PieceStages.level() != null && t.rule(id.toString()) != null && !t.regions().isEmpty();
        }

        @Override
        public void apply(PieceView view) {
            ResourceLocation id = PieceStages.template();
            try {
                localise(INSTANCE.table, view, id);
            } catch (RuntimeException ex) {
                view.discard();
                if (FAILED.add(String.valueOf(id))) ExileCore.LOGGER.error("Material locality failed on {}", id, ex);
            }
        }
    };

    private static void localise(LocalityTable table, PieceView view, @Nullable ResourceLocation template) {
        ServerLevel level = PieceStages.level();
        if (template == null || level == null || view.size() == 0) return;
        Map<String, Integer> counts = new HashMap<>();
        long sx = 0, sz = 0;
        int minY = Integer.MAX_VALUE;
        for (int i = 0; i < view.size(); i++) {
            BlockPos p = view.pos(i);
            sx += p.getX();
            sz += p.getZ();
            minY = Math.min(minY, p.getY());
            BlockState s = view.world(i);
            if (!s.isAir()) counts.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(), 1, Integer::sum);
        }
        int x = Math.floorDiv((int) (sx / view.size()), CELL) * CELL + CELL / 2;
        int z = Math.floorDiv((int) (sz / view.size()), CELL) * CELL + CELL / 2;
        LocalityTable.Region region = place(level, x, minY + 1, z);
        if (region == null) return;
        LocalityTable.TemplateRule rule = table.rule(template.toString());
        Map<String, String> plan = LocalMaterials.plan(table, region, table.wealth(rule), counts, Locality::registered);
        if (plan.isEmpty()) return;
        Map<Block, Block> blocks = new HashMap<>();
        plan.forEach((from, to) -> blocks.put(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(from)),
                BuiltInRegistries.BLOCK.get(ResourceLocation.parse(to))));
        for (int i = 0; i < view.size(); i++) {
            BlockState s = view.world(i);
            Block to = blocks.get(s.getBlock());
            if (to != null) view.set(i, carry(s, to.defaultBlockState()), false);
        }
        if (ExileCore.LOGGER.isDebugEnabled()) {
            ExileCore.LOGGER.debug("Material locality: {} in {} ({}): {}", template, region.name(), table.wealth(rule).name(), plan);
        }
    }

    /**
     * For a structure built in code block by block (a landmark): what each block becomes where it stands at x, y, z,
     * under the rule for {@code key} (written like a template id, {@code exile_wilderness:landmark/old_well}). The
     * identity when the key has no rule or the tables are not loaded.
     */
    public static java.util.function.UnaryOperator<BlockState> swapper(ServerLevel level, String key, int x, int y, int z) {
        LocalityTable t = INSTANCE.table;
        LocalityTable.TemplateRule rule = t.rule(key);
        LocalityTable.Region region = rule == null ? null : place(level, x, y, z);
        if (region == null) return java.util.function.UnaryOperator.identity();
        LocalityTable.Wealth wealth = t.wealth(rule);
        Map<Block, Block> cache = new ConcurrentHashMap<>();
        return s -> {
            Block to = cache.computeIfAbsent(s.getBlock(), b -> {
                String id = LocalMaterials.swap(t, region, wealth, BuiltInRegistries.BLOCK.getKey(b).toString(), Locality::registered);
                return id == null ? b : BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            });
            return to == s.getBlock() ? s : carry(s, to.defaultBlockState());
        };
    }

    /** The region's first wood at x, y, z as a palette's {@code {wood}} ({@code spruce}); null for none or no rule. */
    public static @Nullable String wood(ServerLevel level, String key, int x, int y, int z) {
        if (INSTANCE.table.rule(key) == null) return null;
        LocalityTable.Region region = region(level, x, y, z);
        if (region == null || region.woods().isEmpty()) return null;
        String stem = region.woods().get(0);
        return stem.substring(stem.indexOf(':') + 1);
    }

    /** {@code to} with every property {@code from} shares by name and value (facing, half, shape, axis, waterlogged). */
    static BlockState carry(BlockState from, BlockState to) {
        for (Property<?> p : from.getProperties()) {
            Property<?> q = to.getBlock().getStateDefinition().getProperty(p.getName());
            if (q != null) to = PieceView.set(to, q, valueName(from, p));
        }
        return to;
    }

    private static <T extends Comparable<T>> String valueName(BlockState s, Property<T> p) {
        return p.getName(s.getValue(p));
    }
}

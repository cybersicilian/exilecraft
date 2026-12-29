package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.structure.PieceStage;
import com.cybersicilian.exile_core.world.structure.PieceStages;
import com.cybersicilian.exile_core.world.structure.PieceView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * No static trees in structures either (README rule 1; Ian, 14 Dec 2026: "structure templates should at best be design
 * inspiration", so wherever Dynamic Trees is loaded a structure's trees are dynamic, never baked in). A piece stage
 * ({@link PieceStages}, after the rewrites and motifs): every tree a template places, from any mod, is taken out of the
 * piece (its logs and the leaves that hang on them become air) and the Dynamic Trees sapling of its wood is stood where
 * the trunk met the ground. {@link #tick} then hurries those saplings up while their chunk ticks, so the yard has a
 * young living tree when a player arrives; one it misses (the server stopped first) grows at Dynamic Trees' own pace.
 *
 * <p>What counts as a tree: logs joined to each other (at most {@link #MAX_LOGS}), at least two of them, with at least
 * {@link #MIN_LEAVES} leaves hanging on them, no log of which stands beside a building block (a wall, a fence, a
 * hive: a post in a house is not a trunk), and whose lowest log stands on soil the piece places or on ground outside
 * the piece. The wood needs a species: {@code dynamictrees:}, {@code dtterralith:}, {@code dtquark:} or
 * {@code exile_core:<wood>_sapling}. A tree that fails any of this stays as built. Hedges (leaves with no log) and
 * Dynamic Trees' own branches are never touched, and {@link #KEPT} names the templates whose tree is the building.
 */
final class StructureTrees implements PieceStage {
    static final StructureTrees STAGE = new StructureTrees();
    /** After Exile Wilderness's motifs (1000) and weathering, so they read the tree as built and this has the last word. */
    static final int ORDER = 1200;
    static final int MAX_LOGS = 96, MIN_LEAVES = 5, MAX_LEAVES = 1200, LEAF_REACH = 9;
    /** Random ticks given a hurried sapling or root a server tick, and in all. */
    static final int PULSES_A_TICK = 8, PULSES = 320, MAX_WAIT_TICKS = 20 * 60 * 10, MAX_QUEUED = 4096;
    /** Templates whose tree is the structure itself (create_ltab's dark tree is the descent hall's entrance, #1735). */
    static final Set<String> KEPT = Set.of("create_ltab:dark_forest/dark_tree");
    private static final String[] SPECIES_NAMESPACES = {ExileCompat.DYNAMIC_TREES, "dtterralith", "dtquark", ExileCore.MODID};
    private static final TagKey<Block> CAPS = tag("fungus_caps");
    private static final TagKey<Block> SAPLINGS = tag("saplings"), ROOTY = tag("rooty_soil");
    private static final AtomicBoolean FAILED = new AtomicBoolean();
    /** Saplings this stage stood, waiting to be hurried: dimension and position to [server ticks waited, pulses given]. */
    private static final Map<GlobalPos, int[]> PLANTED = new ConcurrentHashMap<>();

    private StructureTrees() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCompat.DYNAMIC_TREES, path));
    }

    static void init(IEventBus game) {
        PieceStages.register(ORDER, STAGE);
        game.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        game.addListener((ServerStoppedEvent e) -> PLANTED.clear());
    }

    // ---- The stage ----

    @Override
    public boolean wants(List<StructureBlockInfo> infos) {
        boolean leaves = false, logs = false;
        for (StructureBlockInfo info : infos) {
            BlockState s = info.state();
            if (s.getBlock() instanceof SaplingBlock && !seedling(s)) return true;
            if (!leaves && s.is(BlockTags.LEAVES)) leaves = true;
            else if (!logs && trunk(s)) logs = true;
            if (leaves && logs) return true;
        }
        return false;
    }

    @Override
    public void apply(PieceView p) {
        try {
            ResourceLocation template = PieceStages.template();
            if (template != null && KEPT.contains(template.toString())) return;
            Set<BlockPos> seen = new HashSet<>();
            for (int i = 0; i < p.size(); i++) {
                BlockState state = p.world(i);
                if (state.getBlock() instanceof SaplingBlock && !seedling(state)) {
                    BlockState living = sapling(state.getBlock());
                    if (living != null) plant(p, p.pos(i), living);
                    continue;
                }
                if (!trunk(state) || seen.contains(p.pos(i))) continue;
                List<BlockPos> logs = joined(p, p.pos(i), seen);
                if (logs != null) replant(p, logs);
            }
        } catch (RuntimeException ex) {
            p.discard();
            if (FAILED.compareAndSet(false, true)) ExileCore.LOGGER.error("Structure trees failed; templates keep their static trees", ex);
        }
    }

    /** A log a template placed; Dynamic Trees' own branches are in #minecraft:logs too and are not ours to move. */
    private static boolean trunk(BlockState s) {
        return s.is(BlockTags.LOGS) && !s.is(DynamicTreesCompat.BRANCHES)
                && !BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("stripped_");
    }

    /** The logs joined to {@code start} (corners count), all noted in {@code seen}; null when there are too many for a tree. */
    private static @Nullable List<BlockPos> joined(PieceView p, BlockPos start, Set<BlockPos> seen) {
        List<BlockPos> logs = new ArrayList<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start.immutable());
        seen.add(start.immutable());
        boolean tooMany = false;
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            if (logs.size() < MAX_LOGS) logs.add(at);
            else tooMany = true;   // keep walking, so the rest of a log building is not taken for a second tree
            for (BlockPos n : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                BlockState s = p.worldAt(n);
                if (s != null && trunk(s) && seen.add(n.immutable())) open.add(n.immutable());
            }
        }
        return tooMany ? null : logs;
    }

    private static void replant(PieceView p, List<BlockPos> logs) {
        if (logs.size() < 2) return;
        BlockPos base = logs.get(0);
        for (BlockPos log : logs) {
            if (log.getY() < base.getY() || (log.getY() == base.getY() && log.compareTo(base) < 0)) base = log;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState beside = p.worldAt(log.relative(d));
                if (beside != null && !beside.is(BlockTags.LEAVES) && !trunk(beside) && beside.blocksMotion()) return;   // a post in a building
            }
        }
        BlockState ground = p.worldAt(base.below());
        if (ground != null && !ground.is(BlockTags.DIRT) && !ground.is(ROOTY) && !ground.is(Blocks.FARMLAND)) return;   // a trunk on a floor, a wall or a pot of stone
        BlockState foot = p.worldAt(base);
        if (foot == null || (foot.hasProperty(BlockStateProperties.AXIS) && foot.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y)) return;
        // A beam or a post capped with roof blocks must never be hollowed out
        // just because the wall has ivy. Require a stem and an actual crown.
        BlockState stem = p.worldAt(base.above());
        if (stem == null || !stem.is(foot.getBlock())) return;
        BlockState sapling = sapling(foot.getBlock());
        if (sapling == null) return;
        Set<BlockPos> leaves = hanging(p, logs, base);
        if (leaves.size() < MIN_LEAVES || leaves.size() >= MAX_LEAVES) return;
        int top = logs.stream().mapToInt(BlockPos::getY).max().orElseThrow();
        if (leaves.stream().noneMatch(leaf -> leaf.getY() >= top)) return;
        for (BlockPos leaf : leaves) p.put(leaf, emptied(p.at(leaf)));
        for (BlockPos log : logs) p.put(log, emptied(p.worldAt(log)));
        plant(p, base, sapling);
    }

    private static void plant(PieceView p, BlockPos base, BlockState sapling) {
        p.put(base, sapling);
        ServerLevel level = PieceStages.level();
        if (level != null) enqueue(PLANTED, level.dimension(), base);
    }

    static void enqueue(Map<GlobalPos, int[]> queue, ResourceKey<Level> dimension, BlockPos base) {
        if (queue.size() < MAX_QUEUED) queue.putIfAbsent(GlobalPos.of(dimension, base.immutable()), new int[2]);
    }

    /** Leaves reached from the logs through leaves, within {@link #LEAF_REACH} blocks of the trunk's foot sideways. */
    private static Set<BlockPos> hanging(PieceView p, List<BlockPos> logs, BlockPos base) {
        // Read the original canopy even if an adjacent tree already claimed
        // some of these leaves. Both trunks need their own sapling.
        Set<BlockPos> leaves = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>(logs);
        while (!open.isEmpty() && leaves.size() < MAX_LEAVES) {
            BlockPos at = open.poll();
            for (BlockPos n : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (Math.abs(n.getX() - base.getX()) > LEAF_REACH || Math.abs(n.getZ() - base.getZ()) > LEAF_REACH) continue;
                BlockState s = p.at(n);
                if (s != null && s.is(BlockTags.LEAVES) && leaves.add(n.immutable())) open.add(n.immutable());
            }
        }
        return leaves;
    }

    private static BlockState emptied(@Nullable BlockState was) {
        boolean wet = was != null && was.hasProperty(BlockStateProperties.WATERLOGGED) && was.getValue(BlockStateProperties.WATERLOGGED);
        return wet ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    /**
     * The Dynamic Trees sapling of a log's wood, or null when no species grows it: {@code <wood>_sapling} in Dynamic
     * Trees, its Terralith and Quark addons, or Exile Core's species, by the log's own name ({@code stripped_},
     * {@code _log}, {@code _wood}, {@code _stem} and {@code _hyphae} dropped).
     */
    static @Nullable BlockState sapling(Block log) {
        String wood = woodName(log);
        for (String ns : SPECIES_NAMESPACES) {
            Optional<Block> hit = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(ns, wood + "_sapling"));
            if (hit.isPresent() && seedling(hit.get().defaultBlockState())) return hit.get().defaultBlockState();
        }
        return null;
    }

    static String woodName(Block log) {
        return BuiltInRegistries.BLOCK.getKey(log).getPath().replaceFirst("^stripped_", "")
                .replaceFirst("_(log|wood|stem|hyphae|sapling|propagule)$", "");
    }

    // ---- Hurrying the saplings up ----

    /**
     * Each server tick, every planted sapling whose chunk ticks gets {@link #PULSES_A_TICK} random ticks: first the
     * sapling (until Dynamic Trees turns it into a tree on rooty soil), then the root under it, {@link #PULSES} in
     * all. A chunk that never starts ticking ages out without being loaded.
     */
    static void tick(MinecraftServer server) {
        if (PLANTED.isEmpty()) return;
        for (Iterator<Map.Entry<GlobalPos, int[]>> it = PLANTED.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            BlockPos pos = e.getKey().pos();
            int[] count = e.getValue();
            ServerLevel level = server.getLevel(e.getKey().dimension());
            if (level == null || !level.isLoaded(pos) || !level.shouldTickBlocksAt(ChunkPos.asLong(pos))) {
                if (++count[0] > MAX_WAIT_TICKS) it.remove();
                continue;
            }
            BlockPos target = seedling(level.getBlockState(pos)) ? pos : pos.below();
            try {
                for (int i = 0; i < PULSES_A_TICK; i++) {
                    BlockState state = level.getBlockState(target);
                    if (!seedling(state) && !state.is(ROOTY)) break;
                    state.randomTick(level, target, level.random);
                    count[1]++;
                }
            } catch (RuntimeException ex) {
                count[1] = PULSES;
                if (FAILED.compareAndSet(false, true)) ExileCore.LOGGER.error("Hurrying a structure's sapling failed", ex);
            }
            if (count[1] >= PULSES || !seedling(level.getBlockState(pos)) && !level.getBlockState(pos.below()).is(ROOTY))
                it.remove();
        }
    }

    private static boolean seedling(BlockState state) {
        return state.is(SAPLINGS) || state.is(CAPS);
    }
}

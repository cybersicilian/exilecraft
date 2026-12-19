package com.cybersicilian.exile_core.world.structure;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.rewrite.StructureRewrites;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * The one hook every structure piece, from any mod, passes after its own processors ({@code
 * mixin.world.StructureRewriteMixin}): the registered {@link PieceStage}s run in order over one {@link PieceView}, so a
 * piece is read once and written once (#1869). Exile Core's structure rewrites go first ({@link #REWRITES}), so later
 * stages read the pack's blocks; a mod that can't depend on another registers its stage here, as Exile Wilderness's
 * decor motifs do ({@link #MOTIFS}). Only pieces placed into a world are touched: a Create schematic or a Ponder scene
 * keeps its blocks.
 */
public final class PieceStages {
    /** The order of Exile Core's structure rewrites (swaps, loot holds, stations). */
    public static final int REWRITES = 900;
    /** The order of Exile Core's structure traps (dispensers become dart traps, #1197), after the rewrites. */
    public static final int TRAPS = 950;
    /** The order of Exile Wilderness's decor motifs, after the rewrites. */
    public static final int MOTIFS = 1000;

    private record Entry(int order, PieceStage stage) {
    }

    private static volatile List<Entry> stages = List.of();
    private static final Set<Class<?>> FAILED = ConcurrentHashMap.newKeySet();
    /** The template of the piece the stages are on, per world-generation thread. */
    private static final ThreadLocal<ResourceLocation> CURRENT = new ThreadLocal<>();
    /** The level the piece is placed into, per world-generation thread (#3630: a stage that reads the biome). */
    private static final ThreadLocal<ServerLevel> LEVEL = new ThreadLocal<>();

    static {
        register(com.cybersicilian.exile_core.world.locality.Locality.ORDER, com.cybersicilian.exile_core.world.locality.Locality.STAGE);
        register(REWRITES, StructureRewrites.STAGE);
        register(com.cybersicilian.exile_core.world.footing.FootingStage.ORDER, com.cybersicilian.exile_core.world.footing.FootingStage.STAGE);
    }

    private PieceStages() {
    }

    /** Adds a stage, once, from a mod's constructor; stages run by {@code order}, lowest first. */
    public static synchronized void register(int order, PieceStage stage) {
        List<Entry> next = new ArrayList<>(stages);
        next.add(new Entry(order, stage));
        next.sort(Comparator.comparingInt(Entry::order));
        stages = List.copyOf(next);
    }

    /** A piece's processed blocks with every stage's work in; the same list when no stage changes anything. */
    public static List<StructureBlockInfo> run(ServerLevelAccessor level, List<StructureBlockInfo> infos,
                                               StructurePlaceSettings settings) {
        return run(level, infos, settings, null);
    }

    /**
     * As {@link #run(ServerLevelAccessor, List, StructurePlaceSettings)}, for a piece of {@code template}: while the
     * stages run, {@link #template()} names it (#3434).
     */
    public static List<StructureBlockInfo> run(ServerLevelAccessor level, List<StructureBlockInfo> infos,
                                               StructurePlaceSettings settings, @Nullable StructureTemplate template) {
        if (!(level instanceof WorldGenRegion) && !(level instanceof ServerLevel)) return infos;
        ResourceLocation previous = CURRENT.get();
        ServerLevel previousLevel = LEVEL.get();
        CURRENT.set(TemplateIds.of(template));
        LEVEL.set(level instanceof WorldGenRegion region ? region.getLevel() : (ServerLevel) level);
        try {
            return runStages(infos, settings);
        } finally {
            CURRENT.set(previous);
            LEVEL.set(previousLevel);
        }
    }

    /**
     * The id of the template whose piece the stages are working on, or null when it is not known (a piece built in
     * code, a template loaded before the server noted ids). Only meaningful inside a stage's {@code wants} or
     * {@code apply}.
     */
    public static @Nullable ResourceLocation template() {
        return CURRENT.get();
    }

    /**
     * The level the piece the stages are working on is placed into (a world-generation region's own level), or null
     * outside a stage. Read its generator, not its chunks: the piece's chunks may not be loaded yet.
     */
    public static @Nullable ServerLevel level() {
        return LEVEL.get();
    }

    private static List<StructureBlockInfo> runStages(List<StructureBlockInfo> infos, StructurePlaceSettings settings) {
        PieceView view = null;
        List<StructureBlockInfo> piece = infos;
        for (Entry e : stages) {
            if (!e.stage().wants(piece)) continue;
            if (view == null) view = new PieceView(infos, settings.getMirror(), settings.getRotation());
            try {
                e.stage().apply(view);
                piece = view.settle();
            } catch (RuntimeException ex) {
                // A stage's own errors are its to log; this catches one that let an error out, or a failed settle.
                view.discard();
                if (FAILED.add(e.stage().getClass())) {
                    ExileCore.LOGGER.error("Structure piece stage {} failed; pieces keep its input", e.stage().getClass().getName(), ex);
                }
            }
        }
        return piece;
    }
}

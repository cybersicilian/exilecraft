package com.cybersicilian.exile_core.world.gen;

import com.cybersicilian.exile_core.ExileCore;
import com.google.common.collect.MapMaker;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Chunk steps run in parallel (#1317, docs/performance.md § Chunk generation). Vanilla 1.21.1 runs every generation step
 * of every chunk through one "worldgen" queue in ChunkMap, and the steps that do their work in place (structure starts,
 * surface, carvers, features) ran one at a time on one worker while the rest idled; only noise and biomes went to the
 * pool. A step that hands back an unfinished future frees that queue, and the chunk's task carries on when the future
 * completes (as noise already does), so these steps go to the worker pool here, each holding the chunks it writes
 * ({@link WriteAreas}): its own chunk, and for features the eight round it, as Mojang's {@code blockStateWriteRadius}
 * says. Dependencies between chunks stay vanilla's.
 *
 * <p>Which steps go off the queue is {@code config/exile_core-worldgen.toml}'s {@code parallel_steps}; an empty list is
 * vanilla. If another mod's worldgen code turns out not to be safe in parallel, take its step out of the list first.
 * Only the generation pyramid's steps move; loading a saved chunk is untouched.
 */
public final class ParallelSteps {
    /** The steps that may move: they write only their own chunk, or features their 3x3. */
    private static final Set<ChunkStatus> MOVABLE = Set.of(ChunkStatus.STRUCTURE_STARTS, ChunkStatus.SURFACE,
            ChunkStatus.CARVERS, ChunkStatus.FEATURES);
    private static final List<String> DEFAULT = List.of("structure_starts", "surface", "carvers", "features");

    private static final ModConfigSpec.ConfigValue<List<? extends String>> STEPS;
    private static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("chunk_generation");
        STEPS = b.comment("Chunk generation steps run on all worker threads instead of one queue at a time (#1317).",
                        "Any of: structure_starts, surface, carvers, features. An empty list is vanilla's one queue.",
                        "If a world crashes or a structure or feature comes out wrong in new chunks, remove steps from",
                        "the end of the list first.")
                .defineListAllowEmpty("parallel_steps", DEFAULT,
                        () -> "features", o -> o instanceof String s && named(s) != null);
        b.pop();
        SPEC = b.build();
    }

    private static final ConcurrentMap<ServerLevel, WriteAreas> AREAS = new MapMaker().weakKeys().makeMap();
    private static volatile List<? extends String> readFrom;
    private static volatile Set<ChunkStatus> moved = parse(DEFAULT);

    private ParallelSteps() {
    }

    public static void init(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_core-worldgen.toml");
    }

    /** True when this generation step runs on the worker pool. */
    public static boolean moves(ChunkStep step) {
        ChunkStatus status = step.targetStatus();
        return MOVABLE.contains(status) && steps().contains(status)
                && ChunkPyramid.GENERATION_PYRAMID.getStepTo(status) == step;
    }

    /** Runs a generation step on the worker pool once the chunks it writes are free. */
    public static CompletableFuture<ChunkAccess> submit(ServerLevel level, ChunkStep step, ChunkPos pos,
                                                        Supplier<CompletableFuture<ChunkAccess>> work) {
        return AREAS.computeIfAbsent(level, l -> new WriteAreas(Util.backgroundExecutor()))
                .submit(pos, Math.max(0, step.blockStateWriteRadius()), work)
                .whenComplete((chunk, failure) -> {
                    if (failure != null) ExileCore.LOGGER.error("Worldgen step {} failed in {} at chunk {}",
                            step.targetStatus().getName(), level.dimension().location(), pos, failure);
                });
    }

    private static Set<ChunkStatus> steps() {
        List<? extends String> raw;
        try {
            raw = STEPS.get();
        } catch (IllegalStateException notLoaded) {
            return moved;
        }
        if (raw != readFrom) {
            moved = parse(raw);
            readFrom = raw;
        }
        return moved;
    }

    private static Set<ChunkStatus> parse(List<? extends String> names) {
        Set<ChunkStatus> out = new HashSet<>();
        for (String n : names) {
            ChunkStatus s = named(n);
            if (s != null) {
                out.add(s);
            }
        }
        return Set.copyOf(out);
    }

    /**
     * The movable step a config name stands for, or null. Matched on the registry path: in 1.21.1
     * {@code ChunkStatus.getName()} is the whole key ("minecraft:features"), so comparing the file's "features" to it
     * failed every entry; NeoForge then rewrote the file, its watcher reloaded it, and that repeated every two seconds
     * while nothing ever moved off the queue.
     */
    private static ChunkStatus named(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (n.startsWith("minecraft:")) {
            n = n.substring("minecraft:".length());
        }
        for (ChunkStatus s : MOVABLE) {
            ResourceLocation key = BuiltInRegistries.CHUNK_STATUS.getKey(s);
            if (key != null && key.getPath().equals(n)) {
                return s;
            }
        }
        return null;
    }
}

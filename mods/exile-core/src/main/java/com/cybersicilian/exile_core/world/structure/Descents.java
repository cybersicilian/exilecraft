package com.cybersicilian.exile_core.world.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * The ways down from one layer of the globe into the next that the mods placing them know of (#2764; docs/globe.md
 * § The poles, § Burrows): an Outlands burrow, the Descent under the Foundry. Core holds the question; the mod that
 * places a way answers it ({@link #register}, from its own setup), so whoever sells or marks the ways (Exile Command's
 * cavern-town guides, {@code delve/WaysDown}) never compiles against the placer, as {@link WayIn} does for ways in.
 */
public final class Descents {
    /**
     * One way down: its kind (a short id, {@code burrow} or {@code descent}; the asker names it), the layer it opens
     * from and the spot to stand on beside it.
     */
    public record Way(String kind, ResourceLocation dimension, BlockPos at) {
    }

    /** One placer's ways near {@code from} in {@code level}; the asker picks the nearest. */
    @FunctionalInterface
    public interface Source {
        List<Way> near(ServerLevel level, BlockPos from);
    }

    /** Built in: the ways marked once when built or opened ({@link KnownWays}, #2772). */
    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>(List.of(KnownWays::near));

    private Descents() {
    }

    /** Adds a placer's source, once, from its mod's setup. */
    public static void register(Source source) {
        SOURCES.add(source);
    }

    /** Every way any source knows near {@code from} in {@code level}. */
    public static List<Way> near(ServerLevel level, BlockPos from) {
        List<Way> all = new ArrayList<>();
        for (Source s : SOURCES) all.addAll(s.near(level, from));
        return all;
    }
}

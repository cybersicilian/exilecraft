package com.cybersicilian.exile_core.api;

import java.util.List;
import net.minecraft.server.MinecraftServer;

/**
 * The overworld's roads and live settlements for the in-game fantasy atlas (#3207): Exile Commons installs its towns
 * and town links here ({@link ExileServices#installAtlasRoads}), so Exile Wilderness's Atlas page can draw Annal roads
 * and sized town marks without depending on Commons. {@link #NONE} answers empty when Commons isn't present.
 */
public interface AtlasRoads {
    /** Nothing charted. */
    AtlasRoads NONE = (server, x0, z0, x1, z1) -> Snapshot.EMPTY;

    /**
     * One road polyline in overworld block coordinates as flat {@code [x0, z0, x1, z1, ...]}; {@code dotted} is true
     * for trails and sea lanes and false for paved roads and rails (matching {@code tools/fantasy-map/web/js/lines.js}).
     */
    record Line(int[] xz, boolean dotted) {}

    /** One live overworld town for sizing its mark (city/town/village/hamlet by {@code people}). */
    record Town(int x, int z, int people, String name) {}

    /** Roads and live towns intersecting an overworld query box. */
    record Snapshot(List<Line> roads, List<Town> towns) {
        public static final Snapshot EMPTY = new Snapshot(List.of(), List.of());

        public Snapshot {
            roads = List.copyOf(roads);
            towns = List.copyOf(towns);
        }
    }

    /** Overworld roads and live towns intersecting the block box {@code [x0..x1, z0..z1]}. */
    Snapshot inBounds(MinecraftServer server, int x0, int z0, int x1, int z1);
}

package com.cybersicilian.exile_wilderness.world.wayworks.far;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Where Distant Horizons gets far terrain (#3451), in {@code config/exile_wilderness-far-terrain.toml}. {@code CHUNKS}
 * leaves DH to generate real chunks with its own settings ({@code DistantHorizons.toml}: every generation step,
 * structures included, on the server's workers). {@code WAYWORKS} answers DH from the seed ({@link FarTerrain}): no
 * chunk generated, ground, water and woods drawn, structures not yet. Read when a world loads. Holds no DH types, so it
 * loads whether DH is there or not.
 */
public final class FarSource {
    public enum Kind { CHUNKS, WAYWORKS }

    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Kind> SOURCE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        SOURCE = b.comment("Where Distant Horizons' far terrain comes from. CHUNKS: DH generates real chunks (every",
                        "generation step, structures included). WAYWORKS: drawn from the seed with no chunk generated",
                        "(ground, rivers, lakes and woods; no structures yet). Takes effect when a world loads.")
                .defineEnum("source", Kind.CHUNKS);
        SPEC = b.build();
    }

    private FarSource() {
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_wilderness-far-terrain.toml");
    }

    /** The configured source; {@code -Dexile.farTerrain.approximate=true} still forces WAYWORKS for a test run. */
    public static Kind get() {
        if (Boolean.getBoolean("exile.farTerrain.approximate")) {
            return Kind.WAYWORKS;
        }
        return SPEC.isLoaded() ? SOURCE.get() : SOURCE.getDefault();
    }
}

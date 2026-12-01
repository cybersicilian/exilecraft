package com.cybersicilian.exile_frontier.foundry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The layer under the overworld, where the Descent lands: the Undergarden, the globe's mantle ({@code docs/globe.md}),
 * when the server has it, and otherwise the Nether (a dev run without the mod). This is the one place that names it.
 * The Undergarden is named by its key only, so Frontier has no compile dependency on the mod.
 */
public final class Below {
    /** The Undergarden's dimension, {@code undergarden:undergarden}. */
    public static final ResourceKey<Level> UNDERGARDEN =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("undergarden", "undergarden"));
    /**
     * Where the landing goes: under the Foundry, in the layer's middle band. The Undergarden runs from Y -64 to 127
     * (sea level 32); in the Nether fallback Y 48 is above the lava sea.
     */
    public static final BlockPos LANDING = new BlockPos(0, 48, 0);

    private Below() {
    }

    /** The dimension the Descent opens onto on this server. */
    public static ResourceKey<Level> dimension(MinecraftServer server) {
        return server.getLevel(UNDERGARDEN) != null ? UNDERGARDEN : Level.NETHER;
    }

    /** The layer itself, or null when the server has neither (a stripped test server). */
    @Nullable
    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(dimension(server));
    }

    /** True when this level is the layer the Descent opens onto. */
    public static boolean is(ServerLevel level) {
        return level.dimension() == dimension(level.getServer());
    }
}

package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The clearing around the Sunken Foundry. The Foundry is built in code at the overworld's center, not placed as a
 * structure set, so a vanilla exclusion zone can't name it. Instead no structure may start within {@link #RADIUS}
 * chunks of (0, 0) in the overworld, unless it is tagged {@link #ALLOWED}, nor within {@link #LANDING_RADIUS} of the
 * Descent's landing in the layer below ({@link Below}). The rule is registered with Exile Core's
 * {@code StructureVetoes}, so chunk generation, /locate and the world map's forecast all ask it (#1683).
 */
public final class FoundryClearing {
    /** Chunks out from the center, on either axis: 32 chunks is 512 blocks. */
    public static final int RADIUS = 32;
    /** Keep structure starts away from the landing below as well. */
    public static final int LANDING_RADIUS = 3;
    public static final TagKey<Structure> ALLOWED =
            TagKey.create(Registries.STRUCTURE, ExileFrontier.id("allowed_near_foundry"));

    /** The overworld's generator, recorded as the level loads (before its spawn chunks generate). */
    @Nullable
    private static volatile ChunkGenerator overworld;
    /** The generator of the layer the Descent lands in. */
    @Nullable
    private static volatile ChunkGenerator below;

    private FoundryClearing() {
    }

    /**
     * Levels load one by one, so the Nether may load while the Undergarden doesn't exist yet and look like the layer
     * below; the Undergarden then takes its place as it loads. Either order ends on {@link Below}'s answer.
     */
    @SubscribeEvent
    public static void levelLoaded(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (level.dimension() == Level.OVERWORLD) {
            overworld = level.getChunkSource().getGenerator();
        } else if (Below.is(level)) {
            below = level.getChunkSource().getGenerator();
        }
    }

    @SubscribeEvent
    public static void levelUnloaded(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (generator == overworld) {
            overworld = null;
        } else if (generator == below) {
            below = null;
        }
    }

    public static boolean refuses(ChunkGenerator generator, Holder<Structure> structure, ChunkPos chunk) {
        return (generator == overworld && inside(chunk) && !structure.is(ALLOWED))
                || (generator == below && Math.abs(chunk.x) <= LANDING_RADIUS && Math.abs(chunk.z) <= LANDING_RADIUS);
    }

    static boolean inside(ChunkPos chunk) {
        return Math.abs(chunk.x) <= RADIUS && Math.abs(chunk.z) <= RADIUS;
    }
}

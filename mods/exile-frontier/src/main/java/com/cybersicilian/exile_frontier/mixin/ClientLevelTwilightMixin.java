package com.cybersicilian.exile_frontier.mixin;

import com.cybersicilian.exile_frontier.client.SandsTwilight;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.WritableLevelData;
import java.util.function.Supplier;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Gives the client's level its own time of day, so the Scintillant Sands can hold the sky at dusk
 * ({@link SandsTwilight}). Sky colour, sun and moon, stars, clouds, fog and sky light all read it.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelTwilightMixin extends Level {
    protected ClientLevelTwilightMixin(WritableLevelData data, ResourceKey<Level> dimension, RegistryAccess registries,
                                       Holder<DimensionType> type, Supplier<ProfilerFiller> profiler, boolean client,
                                       boolean debug, long seed, int maxUpdates) {
        super(data, dimension, registries, type, profiler, client, debug, seed, maxUpdates);
    }

    @Override
    public float getTimeOfDay(float partialTick) {
        return SandsTwilight.apply(dimensionType().timeOfDay(dayTime()), partialTick);
    }
}

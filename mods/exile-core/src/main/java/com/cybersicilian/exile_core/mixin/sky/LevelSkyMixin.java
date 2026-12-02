package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The sun where you stand ({@link LocalSky}, docs/sky.md): a level's day, darkness and time of day answer for the
 * place being ticked on the server, or the camera on the client, and the world clock otherwise. Monster spawning's
 * light test reads the sun over the very block.
 */
@Mixin(Level.class)
public abstract class LevelSkyMixin implements LocalSky.Holder {
    @Unique
    private final LocalSky.Cache exile$skyCache = new LocalSky.Cache();

    @Override
    public LocalSky.Cache exile$sky() {
        return exile$skyCache;
    }

    @ModifyReturnValue(method = "isDay", at = @At("RETURN"))
    private boolean exile$localDay(boolean day) {
        return LocalSky.isDay((Level) (Object) this, day);
    }

    @ModifyReturnValue(method = "getSkyDarken", at = @At("RETURN"))
    private int exile$localDarken(int darken) {
        return LocalSky.skyDarken((Level) (Object) this, darken);
    }

    /** Overrides {@code LevelTimeAccess.getTimeOfDay}, which every sky colour, light and angle reads. */
    public float getTimeOfDay(float partialTick) {
        Level self = (Level) (Object) this;
        return LocalSky.timeOfDay(self, self.dimensionType().timeOfDay(self.dayTime()));
    }

    /** Overrides {@code LevelReader.getMaxLocalRawBrightness(BlockPos)}: monsters spawn by the sun over the block. */
    public int getMaxLocalRawBrightness(BlockPos pos) {
        Level self = (Level) (Object) this;
        return self.getMaxLocalRawBrightness(pos, LocalSky.darkenFor(self, pos, self.getSkyDarken()));
    }
}

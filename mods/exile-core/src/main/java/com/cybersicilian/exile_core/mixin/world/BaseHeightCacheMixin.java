package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.gen.BaseHeights;
import java.util.OptionalInt;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The noise generator's base height is answered from {@link BaseHeights}: a column scanned before is answered from the
 * table, and a new one is scanned once for every heightmap ({@link BaseHeights.Scan}), down to its first block that
 * blocks motion, as vanilla's scan for the ocean floor would go. Structure starts ask the same columns many times and
 * for two heightmaps at once (a town's footprint: its surface, and whether water stands over it).
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BaseHeightCacheMixin {
    @Shadow
    @Final
    private Holder<NoiseGeneratorSettings> settings;

    @Shadow
    protected abstract OptionalInt iterateNoiseColumn(LevelHeightAccessor level, RandomState random, int x, int z,
                                                      @Nullable MutableObject<NoiseColumn> column,
                                                      @Nullable Predicate<BlockState> stoppingState);

    @Inject(method = "getBaseHeight", at = @At("HEAD"), cancellable = true)
    private void exile$keptHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random,
                                  CallbackInfoReturnable<Integer> cir) {
        if (!BaseHeights.ON) return;
        BaseHeights table = BaseHeights.of(random);
        long range = BaseHeights.range(level);
        int kept = table.get(x, z, range, type);
        if (kept != BaseHeights.UNKNOWN) {
            cir.setReturnValue(kept);
            return;
        }
        // The scan hears the column from the top of the noise's range down, as iterateNoiseColumn walks it.
        NoiseSettings noise = settings.value().noiseSettings().clampToHeightAccessor(level);
        int cell = noise.getCellHeight();
        int top = (Mth.floorDiv(noise.minY(), cell) + Mth.floorDiv(noise.height(), cell)) * cell - 1;
        BaseHeights.Scan scan = new BaseHeights.Scan(top);
        boolean bottom = iterateNoiseColumn(level, random, x, z, null, scan).isEmpty();
        int[] heights = scan.heights(bottom, level.getMinBuildHeight());
        table.put(x, z, range, heights);
        int answer = heights[type.ordinal()];
        if (answer != BaseHeights.UNKNOWN) cir.setReturnValue(answer);
    }
}

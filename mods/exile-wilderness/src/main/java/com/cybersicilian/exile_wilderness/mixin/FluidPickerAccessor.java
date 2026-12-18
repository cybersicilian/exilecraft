package com.cybersicilian.exile_wilderness.mixin;

import java.util.function.Supplier;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets the Fathom's generator say what fills its open blocks: vanilla's picker pours lava under y -54 in every noise
 * world, and the Fathom is sea all the way down (docs/fathom.md).
 */
@Mixin(NoiseBasedChunkGenerator.class)
public interface FluidPickerAccessor {
    @Mutable
    @Accessor("globalFluidPicker")
    void exile$setGlobalFluidPicker(Supplier<Aquifer.FluidPicker> picker);
}

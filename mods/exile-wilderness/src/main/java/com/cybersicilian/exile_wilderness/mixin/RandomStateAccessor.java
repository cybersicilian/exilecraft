package com.cybersicilian.exile_wilderness.mixin;

import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets SeaWiring give the overworld's RandomState its re-wired router and climate sampler (the Boundary Seas). */
@Mixin(RandomState.class)
public interface RandomStateAccessor {
    @Mutable
    @Accessor("router")
    void exile$setRouter(NoiseRouter router);

    @Mutable
    @Accessor("sampler")
    void exile$setSampler(Climate.Sampler sampler);
}

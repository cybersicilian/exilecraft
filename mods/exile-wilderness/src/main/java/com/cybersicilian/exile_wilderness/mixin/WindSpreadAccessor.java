package com.cybersicilian.exile_wilderness.mixin;

import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Goety gives each expansion a private copy of the parent grid. Point it to the actual parent instead. */
@Pseudo
@Mixin(targets = "com.Vivideru.Goety.common.world.structures.WindShrineExpansionPlacement", remap = false)
public interface WindSpreadAccessor {
    @Accessor("shrineSalt")
    int exile$shrineSalt();

    @Accessor("shrineSpread")
    RandomSpreadStructurePlacement exile$spread();

    @Mutable
    @Accessor("shrineSpread")
    void exile$setSpread(RandomSpreadStructurePlacement parent);
}

package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets {@link com.cybersicilian.exile_core.combat.HealthCeiling} raise an attribute's ceiling (vanilla's is final). */
@Mixin(RangedAttribute.class)
public interface RangedAttributeAccess {
    @Mutable
    @Accessor("maxValue")
    void exile$setMaxValue(double maxValue);
}

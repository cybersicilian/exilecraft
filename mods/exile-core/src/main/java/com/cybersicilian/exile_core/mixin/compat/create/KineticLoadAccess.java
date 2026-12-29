package com.cybersicilian.exile_core.mixin.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Create already propagates total stress to each member. Never walk a factory to measure it. */
@Mixin(value = KineticBlockEntity.class, remap = false)
public interface KineticLoadAccess {
    @Accessor("stress") float exile$networkLoad();
}

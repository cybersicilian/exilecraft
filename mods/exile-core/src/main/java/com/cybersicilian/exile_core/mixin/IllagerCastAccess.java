package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.monster.SpellcasterIllager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SpellcasterIllager.class)
public interface IllagerCastAccess {
    @Accessor("spellCastingTickCount")
    void exile$castTicks(int ticks);
}

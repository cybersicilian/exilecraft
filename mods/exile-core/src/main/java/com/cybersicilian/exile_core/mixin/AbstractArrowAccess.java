package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's private pierce setter, for Archery's Piercing perk (skills/ArcheryVolleys, #2421). */
@Mixin(AbstractArrow.class)
public interface AbstractArrowAccess {
    @Invoker("setPierceLevel")
    void exile$setPierceLevel(byte level);
}

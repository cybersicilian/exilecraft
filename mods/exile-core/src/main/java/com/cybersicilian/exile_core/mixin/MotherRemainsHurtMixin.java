package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.compat.vampirism.MotherFight;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The Mother's lever (#3161, docs/bosses/31-mother.md): a remains takes full damage only while her pulse draws
 * through it, a quarter otherwise ({@link MotherFight#weigh}). Vampirism's dummy passes a blow on to its remains from
 * its own {@code hurt}, so the blow is weighed as it arrives there. Pseudo and {@code require = 0}: skipped without
 * Vampirism, and with a build whose dummy is named otherwise the damage event in {@link MotherFight} does the same.
 */
@Pseudo
@Mixin(targets = "de.teamlapen.vampirism.entity.VulnerableRemainsDummyEntity")
abstract class MotherRemainsHurtMixin {
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, require = 0)
    private float exile$weigh(float amount) {
        return MotherFight.weigh((Entity) (Object) this, amount);
    }
}

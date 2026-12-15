package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.modifier.BeeProof;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A full set of bee-proof Tinkers armour counts as Complicated Bees' apiarist suit ({@link BeeProof}, #935). The mod's
 * one test for the suit is the private {@code BeeEffect.hasApiaristArmorEquipped(Player)}, which
 * {@code getTerritoryEntities} asks before a queen's effect reaches a player (read from its 3.6.2 source, the version
 * the pack pins); it names its four items and has no tag, so the answer is given here. Pseudo: without Complicated
 * Bees the mixin is skipped.
 */
@Pseudo
@Mixin(targets = "com.accbdd.complicated_bees.bees.effect.BeeEffect", remap = false)
abstract class BeeProofMixin {
    @Inject(method = "hasApiaristArmorEquipped", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_tinkers$beeProof(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (BeeProof.suited(player)) {
            cir.setReturnValue(true);
        }
    }
}

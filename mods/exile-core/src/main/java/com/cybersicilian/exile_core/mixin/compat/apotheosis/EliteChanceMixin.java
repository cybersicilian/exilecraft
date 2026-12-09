package com.cybersicilian.exile_core.mixin.compat.apotheosis;

import com.cybersicilian.exile_core.combat.PartyMobs;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Party scaling's third default (#2484, docs/progression/balance.md § Multiplayer): Apotheosis rolls
 * {@code rand.nextFloat() <= elite.getChance()} in {@code ApothMobEvents.trySpawnElite}; with players near the spawn
 * the chance read there gains {@code Scaling.PARTY_ELITE_CHANCE} per extra player ({@link PartyMobs#eliteChance}).
 * Targeted by name (Apotheosis 8.9.0), so Core needs no Apotheosis jar to build; CompatMixinPlugin applies it only
 * when {@code apotheosis} is loaded, and it is optional, so a renamed method costs the bonus, not the game.
 */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.mobs.ApothMobEvents", remap = false)
abstract class EliteChanceMixin {
    @ModifyExpressionValue(method = "trySpawnElite", require = 0,
            at = @At(value = "INVOKE", target = "Ldev/shadowsoffire/apotheosis/mobs/types/Elite;getChance()F"))
    private float exile$partyChance(float chance, @Local(argsOnly = true) FinalizeSpawnEvent event) {
        return PartyMobs.eliteChance(chance, event);
    }
}

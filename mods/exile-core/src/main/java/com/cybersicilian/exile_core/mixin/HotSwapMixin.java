package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Combat's Hot Swap (#2421): in a fight (you struck or were struck by a creature in the last five seconds), changing
 * what your main hand holds doesn't reset your swing. Player's tick resets the attack strength when the held item
 * changes; the server's strength is the one blows are judged by.
 */
@Mixin(Player.class)
public abstract class HotSwapMixin {
    private static final int FIGHT = 100;

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;resetAttackStrengthTicker()V"))
    private void exile$hotSwap(Player self) {
        if (self instanceof ServerPlayer p && (p.tickCount - p.getLastHurtMobTimestamp() < FIGHT || p.tickCount - p.getLastHurtByMobTimestamp() < FIGHT)
                && ExileSkills.has(p, "combat.hot_swap")) return;
        self.resetAttackStrengthTicker();
    }
}

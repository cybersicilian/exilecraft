package com.cybersicilian.exile_core.mixin.compat.apothic;

import com.cybersicilian.exile_core.skills.SkillStats;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.shadowsoffire.apothic_enchanting.table.EnchantmentTableStats;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Increase gathered power before Apothic applies the player's Eterna cap. */
@Mixin(value = EnchantmentTableStats.class, remap = false)
abstract class ShelfPowerMixin {
    @ModifyExpressionValue(method = "eterna(Lnet/minecraft/world/entity/player/Player;)F", require = 1,
            at = @At(value = "FIELD", target = "Ldev/shadowsoffire/apothic_enchanting/table/EnchantmentTableStats;eterna:F"))
    private float exile$shelves(float gathered, Player player) {
        return gathered * (float) (1 + SkillStats.predicted(player, "enchanting.shelf_power"));
    }
}

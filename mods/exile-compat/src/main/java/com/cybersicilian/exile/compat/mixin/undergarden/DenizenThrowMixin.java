package com.cybersicilian.exile.compat.mixin.undergarden;

import com.cybersicilian.exile.compat.undergarden.DenizenSpears;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The spear a Denizen throws carries a copy of the held Denizen spear, so a javelin flies as a javelin. */
@Mixin(targets = "quek.undergarden.entity.monster.denizen.Denizen", remap = false)
abstract class DenizenThrowMixin {
    @ModifyArg(method = "performRangedAttack", index = 2, at = @At(value = "INVOKE",
            target = "Lquek/undergarden/entity/projectile/ThrownSpear;<init>(Lnet/minecraft/world/level/Level;"
                    + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack exile_compat$throwHeld(ItemStack spear) {
        return DenizenSpears.thrown((LivingEntity) (Object) this, spear);
    }
}

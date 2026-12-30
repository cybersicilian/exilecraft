package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.combat.ParryWindow;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.SuperAndFightWaveOnePerks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resolve a hammer user's shield before Better Combat masks the offhand. Never change either inventory slot. */
@Mixin(value = Player.class, priority = 1200)
abstract class IronGripMixin {
    @Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
    private void exile$shield(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> result) {
        if (slot != EquipmentSlot.OFFHAND) return;
        Player p = (Player) (Object) this;
        var inventory = p.getInventory();
        if (inventory == null || inventory.offhand.isEmpty()) return;
        ItemStack off = inventory.offhand.getFirst();
        if (off.isEmpty()) return;
        if (!SuperAndFightWaveOnePerks.isHeavyWeapon(inventory.getSelected()) || !ParryWindow.guard(off)) return;
        String perk = SuperAndFightWaveOnePerks.IRON_GRIP;
        if (p instanceof ServerPlayer server ? ExileSkills.has(server, perk) : p.isLocalPlayer() && FightSync.clientHas(perk)) {
            result.setReturnValue(off);
        }
    }
}

package com.cybersicilian.exile_core.mixin.guns;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.nukateam.ntgl.common.data.holders.AmmoHolder;
import com.nukateam.ntgl.common.util.helpers.context.AmmoContext;
import com.nukateam.ntgl.common.util.helpers.context.IAmmoContext;
import com.nukateam.ntgl.common.util.util.InventoryUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create: Gunsmithing's guns (on NTGL) reload from the bullet slots before the bag. NTGL looks for ammo in
 * {@code InventoryUtil.findPlayerAmmo(player, holder)} (the inventory, then a worn backpack); this answers first with
 * the first bullet slot the gun's ammo holder accepts. The context's container is the inventory, where NTGL puts what a
 * spent round leaves (casings). Pseudo: skipped without NTGL; {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "com.nukateam.ntgl.common.util.util.InventoryUtil")
abstract class NtglBulletSlotMixin {
    @Inject(method = "findPlayerAmmo", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$bulletSlotFirst(Player player, AmmoHolder holder, CallbackInfoReturnable<IAmmoContext> ci) {
        ItemStack round = AmmoSlots.projectile(player, Ammo.Kind.BULLETS, s -> InventoryUtil.isAmmo(s, holder));
        if (!round.isEmpty()) ci.setReturnValue(new AmmoContext(round, player.getInventory()));
    }
}

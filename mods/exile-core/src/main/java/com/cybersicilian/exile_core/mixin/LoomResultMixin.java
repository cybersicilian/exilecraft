package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.skills.SkillPassives;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The vanilla loom fires no craft event, so taking its result pays the {@code minecraft:loom} act (Tailoring, #829).
 * The loom's result slot is an anonymous subclass whose {@code onTake} ends in {@code super.onTake}, so this hooks
 * {@link Slot#onTake} and pays only for the open loom's own result slot (a click or a shift-click both end here; a
 * shift-click passes the emptied stack, so its count isn't read). Tailoring's {@code tailoring.dye} (#1266): with the
 * bonus as the chance, the pattern leaves its dye, handed back before the loom takes it.
 */
@Mixin(Slot.class)
abstract class LoomResultMixin {
    private static final ResourceLocation LOOM = ResourceLocation.withDefaultNamespace("loom");
    private static final String DYE = "tailoring.dye";

    @Inject(method = "onTake", at = @At("HEAD"))
    private void exile$woven(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && player.containerMenu instanceof LoomMenu loom
                && loom.getResultSlot() == (Object) this) {
            ActXpTable.award(sp, LOOM, null, 0);
            ItemStack dye = loom.getDyeSlot().getItem();
            if (!dye.isEmpty() && SkillPassives.chance(sp, DYE)) sp.getInventory().placeItemBackInInventory(dye.copyWithCount(1));
        }
    }
}

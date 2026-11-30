package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Starting a craft at the enchanting apparatus trains Arcana ({@code ars_nouveau:apparatus}, #1030). */
@Mixin(value = EnchantingApparatusTile.class, remap = false)
abstract class ApparatusActMixin {
    @Unique
    private static final ResourceLocation exile$ACT = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "apparatus");

    @Inject(method = "attemptCraft", at = @At("RETURN"))
    private void exile$apparatusAct(ItemStack reagent, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && player instanceof ServerPlayer p) ActXpTable.award(p, exile$ACT, null, 0);
    }
}

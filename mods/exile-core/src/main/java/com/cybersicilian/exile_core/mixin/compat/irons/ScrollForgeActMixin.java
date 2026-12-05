package com.cybersicilian.exile_core.mixin.compat.irons;

import com.cybersicilian.exile_core.data.ActXpTable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Writing a scroll at Iron's scroll forge trains Arcana ({@code irons_spellbooks:scroll_forge}, #99). The forge fires
 * no event; its result slot (the menu's fourth anonymous slot, Iron's 3.16.4) spends the ink, paper and reagent in
 * {@code onTake}, which a click and a shift-click both reach, so the take is the act.
 */
@Mixin(targets = "io.redspace.ironsspellbooks.gui.scroll_forge.ScrollForgeMenu$4", remap = false)
abstract class ScrollForgeActMixin {
    @Unique
    private static final ResourceLocation exile$ACT = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "scroll_forge");

    @Inject(method = "onTake", at = @At("HEAD"))
    private void exile$scrollWritten(Player player, ItemStack stack, CallbackInfo ci) {
        if (player instanceof ServerPlayer p) ActXpTable.award(p, exile$ACT, null, 0);
    }
}

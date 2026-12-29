package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BannerDuplicateRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The source banner returns to the grid with its deed. The new banner inherits only the design. */
@Mixin(BannerDuplicateRecipe.class)
abstract class BannerCopyMixin {
    @ModifyReturnValue(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"), require = 1)
    private ItemStack exile$copyDesign(ItemStack output) {
        if (output.isEmpty() || !output.has(HuntTrophies.TROPHY.get())) return output;
        output.remove(HuntTrophies.TROPHY.get());
        output.remove(HuntTrophies.TROPHY_SCORE.get());
        var name = output.get(DataComponents.ITEM_NAME);
        if (name != null && name.getContents() instanceof TranslatableContents text
                && text.getKey().equals("item.exile_core.hunt_banner")) output.remove(DataComponents.ITEM_NAME);
        return output;
    }
}

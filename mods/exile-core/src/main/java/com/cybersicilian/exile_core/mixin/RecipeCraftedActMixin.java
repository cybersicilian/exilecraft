package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.StationActs;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A recipe a station credits to a player pays its recipe type's act row ({@link StationActs#crafted}, #1030). */
@Mixin(ServerPlayer.class)
abstract class RecipeCraftedActMixin {
    @Inject(method = "triggerRecipeCrafted(Lnet/minecraft/world/item/crafting/RecipeHolder;Ljava/util/List;)V", at = @At("HEAD"))
    private void exile$recipeCrafted(RecipeHolder<?> recipe, List<ItemStack> items, CallbackInfo ci) {
        StationActs.crafted((ServerPlayer) (Object) this, recipe);
    }
}

package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.compat.ars.GlyphPrices;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.hollingsworth.arsnouveau.common.block.tile.ScribesTile;
import com.hollingsworth.arsnouveau.common.crafting.recipes.GlyphRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Setting a glyph to scribe at the scribe's table trains Arcana ({@code ars_nouveau:scribe}, #1030): paid where the
 * table takes the glyph's experience, so a refused or creative set pays nothing. The glyph's recipe id is the subject.
 * Before that, the glyph's price is taken in Resonance ({@link GlyphPrices}, #2499); short of it, the glyph isn't set.
 */
@Mixin(value = ScribesTile.class, remap = false)
abstract class ScribeActMixin {
    @Unique
    private static final ResourceLocation exile$ACT = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "scribe");

    @Inject(method = "setRecipe", at = @At("HEAD"), cancellable = true)
    private void exile$priceInResonance(RecipeHolder<GlyphRecipe> recipe, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p && !GlyphPrices.pay(p, recipe.value())) ci.cancel();
    }

    @Inject(method = "setRecipe", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;giveExperiencePoints(I)V"))
    private void exile$scribeAct(RecipeHolder<GlyphRecipe> recipe, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p) ActXpTable.award(p, exile$ACT, recipe.id(), 0);
    }
}

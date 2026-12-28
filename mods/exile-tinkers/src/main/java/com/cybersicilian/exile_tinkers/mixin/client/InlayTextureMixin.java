package com.cybersicilian.exile_tinkers.mixin.client;

import com.cybersicilian.exile_tinkers.assembly.client.InlayAtlas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.armortrim.TrimMaterial;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.client.armor.texture.ArmorTextureSupplier.ArmorTexture;

@Mixin(targets = "slimeknights.tconstruct.library.client.armor.texture.TrimArmorTextureSupplier$TrimArmorTexture", remap = false)
abstract class InlayTextureMixin {
    @Inject(method = "create", at = @At("HEAD"), cancellable = true, require = 1)
    private static void exile$wornInlay(ResourceLocation base, TrimMaterial metal,
                                         CallbackInfoReturnable<ArmorTexture> result) {
        if (!InlayAtlas.owned(base)) return;
        var atlas = Minecraft.getInstance().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET);
        if (atlas.getSprite(InlayAtlas.KEY).contents() instanceof InlayAtlas bank) {
            ArmorTexture found = bank.resolve(base.withSuffix("_" + metal.assetName()));
            if (found != null) result.setReturnValue(found);
        }
    }
}

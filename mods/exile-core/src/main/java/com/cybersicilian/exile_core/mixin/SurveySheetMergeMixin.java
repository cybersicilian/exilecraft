package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.SurveySheets;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Taking a merged sheet from the survey desk makes it, as taking a locked or widened one does ({@link SurveySheets}, #2973). */
@Mixin(MapItem.class)
abstract class SurveySheetMergeMixin {
    @Inject(method = "onCraftedPostProcess", at = @At("HEAD"))
    private void exile$mergeSheets(ItemStack stack, Level level, CallbackInfo ci) {
        SurveySheets.make(stack, level);
    }
}

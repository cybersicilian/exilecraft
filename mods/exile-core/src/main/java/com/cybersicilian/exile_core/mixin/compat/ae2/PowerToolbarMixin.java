package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.config.Settings;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.widgets.SettingToggleButton;
import net.minecraft.client.gui.components.Button;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The AE/FE switch has no effect on the shared display. Keep the saved AE2 preference intact. */
@Mixin(value = AEBaseScreen.class, remap = false)
abstract class PowerToolbarMixin {
    @Inject(method = "addToLeftToolbar", at = @At("HEAD"), cancellable = true)
    private void exile$oneScale(Button button, CallbackInfoReturnable<Button> cir) {
        if (button instanceof SettingToggleButton<?> toggle && toggle.getSetting() == Settings.POWER_UNITS)
            cir.setReturnValue(button);
    }
}

package com.cybersicilian.exile.compat.mixin.terracurio;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Terra Curio's info accessories (stopwatch, metal detector, Strike Tally / DPS meter, Naturalist's Lens / life-form
 * analyzer, tally counter) now draw their readings as rows on Exile Core's HUD plate ({@code survey/client/InstrumentGauges},
 * #2949). Cancel Terra Curio's own floating text overlay so they are not drawn twice.
 */
@Pseudo
@Mixin(targets = "org.confluence.terra_curio.client.gui.InfoHudOverlay", remap = false)
public abstract class InfoHudOverlayMixin {
    @Inject(method = "render", remap = false, cancellable = true, at = @At("HEAD"))
    private void exile_compat$gaugedOnPlate(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        ci.cancel();
    }
}

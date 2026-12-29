package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.geo.client.GeoClient;
import com.cybersicilian.exile_core.survey.client.InstrumentRoll;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/** Keep the FPS line independent. In play the instrument roll and compass bar already show earned fixes. */
@Pseudo
@Mixin(targets = "me.flashyreese.mods.sodiumextra.client.gui.SodiumExtraHud", remap = false)
abstract class SurveyOverlayMixin {
    @WrapOperation(method = "onStartTick", require = 1, allow = 1,
            slice = @Slice(from = @At(value = "FIELD", target = "Lme/flashyreese/mods/sodiumextra/client/config/"
                    + "SodiumExtraGameOptions$ExtraSettings;showCoords:Z")),
            at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean exile$survey(List<Component> lines, Object label, Operation<Boolean> original, Minecraft client) {
        if (client.gameMode == null || client.player == null || InstrumentRoll.survival()) return false;
        if (!client.showOnlyReducedInfo()) {
            var frame = GeoClient.cameraFrame(client.player);
            if (frame != null) label = Component.literal(GeoClient.position(frame, client.player));
        }
        return original.call(lines, label);
    }
}

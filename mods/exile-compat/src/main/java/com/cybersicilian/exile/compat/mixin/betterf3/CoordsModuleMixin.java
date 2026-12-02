package com.cybersicilian.exile.compat.mixin.betterf3;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoText;
import com.cybersicilian.exile_core.geo.client.GeoClient;
import java.util.List;
import me.cominixo.betterf3.modules.CoordsModule;
import me.cominixo.betterf3.utils.DebugLine;
import me.cominixo.betterf3.utils.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * BetterF3's coordinates as latitude, longitude and altitude where the camera's dimension is on the globe (docs/globe.md
 * § Coordinates): its own line ({@code XYZ}) becomes {@code Lat Long Alt}, and the Block line the block's. Both keep
 * BetterF3's three colours, one per word. The chunk lines, velocity and a dimension off the globe are left as they are.
 */
@Mixin(value = CoordsModule.class, remap = false)
public abstract class CoordsModuleMixin {
    @Inject(method = "update", at = @At("TAIL"), remap = false)
    private void exile_compat$latLongAlt(Minecraft mc, CallbackInfo ci) {
        Entity camera = mc.getCameraEntity();
        Geo.Frame frame = camera == null ? null : GeoClient.cameraFrame(camera);
        if (frame == null) {
            return;
        }
        CoordsModule self = (CoordsModule) (Object) this;
        DebugLine own = self.line("player_coords");
        if (own != null) {
            GeoText.Parts p = GeoText.parts(frame, camera.getX(), camera.getY(), camera.getZ(), GeoText.PRECISE, 3);
            Component header = Utils.styledText("Lat ", self.colorX).append(Utils.styledText("Long ", self.colorY))
                    .append(Utils.styledText("Alt", self.colorZ));
            own.value(List.of(header, Utils.styledText(p.first(), self.colorX), Utils.styledText(p.second(), self.colorY),
                    Utils.styledText(p.third(), self.colorZ)));
        }
        DebugLine block = self.line("block_coords");
        if (block != null) {
            BlockPos b = camera.blockPosition();
            GeoText.Parts p = GeoText.block(frame, b.getX(), b.getY(), b.getZ(), GeoText.BLOCK);
            block.value(List.of(Utils.styledText(p.first(), self.colorX), Utils.styledText(p.second(), self.colorY),
                    Utils.styledText(p.third(), self.colorZ)));
        }
    }
}

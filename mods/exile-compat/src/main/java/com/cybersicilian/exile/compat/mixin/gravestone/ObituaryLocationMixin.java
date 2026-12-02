package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_core.geo.GeoText;
import de.maxhenkel.gravestone.corelib.death.Death;
import de.maxhenkel.gravestone.gui.ObituaryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The Gravestone obituary's location as latitude, longitude and altitude where the death's dimension is on the globe
 * (docs/globe.md § Coordinates): its {@code X:}, {@code Y:} and {@code Z:} rows read {@code Lat:}, {@code Long:} and
 * {@code Alt:}. Off the globe the rows keep the block's x, y and z.
 */
@Mixin(value = ObituaryScreen.class, remap = false)
public abstract class ObituaryLocationMixin {
    @Shadow(remap = false)
    private Death death;

    @ModifyArg(method = "drawFirstPage", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
    private String exile_compat$latLongAlt(String text) {
        if (death == null || text.length() < 3 || text.charAt(1) != ':') {
            return text;
        }
        ResourceLocation dimension = ResourceLocation.tryParse(death.getDimension());
        Geo.Frame frame = dimension == null ? null : GeoFrames.client(dimension);
        if (frame == null) {
            return text;
        }
        BlockPos pos = death.getBlockPos();
        GeoText.Parts p = GeoText.block(frame, pos.getX(), pos.getY(), pos.getZ(), GeoText.PLACE);
        if (text.equals("X: " + pos.getX())) {
            return "Lat: " + p.first();
        }
        if (text.equals("Y: " + pos.getY())) {
            return "Long: " + p.second();
        }
        if (text.equals("Z: " + pos.getZ())) {
            return "Alt: " + p.third();
        }
        return text;
    }
}

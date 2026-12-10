package com.cybersicilian.exile.compat.mixin.celestech;

import com.crist.celestech.cliente.cielo.TexturasCielo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** CelesTech's package-private {@code Textura.opaca}, for {@link SkySpritesMixin}. */
@Mixin(value = TexturasCielo.Textura.class, remap = false)
public interface TexturaAccess {
    @Accessor(value = "opaca", remap = false)
    boolean exile_compat$opaca();
}

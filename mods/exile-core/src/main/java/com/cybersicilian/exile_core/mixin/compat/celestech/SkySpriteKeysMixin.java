package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** CelesTech 0.601.2 batches sky sprites by an immutable (texture enum, seed) record. */
@Pseudo
@Mixin(targets = "com.crist.celestech.cliente.cielo.DibujoCielo$Sprites", remap = false)
abstract class SkySpriteKeysMixin {
    // One entry per enum constant. The long-seed constructor handles procedural textures
    // and must never use or populate this table. No sprite, resource or world is retained.
    @Unique private static final ConcurrentHashMap<Object, Object> exile$unseeded = new ConcurrentHashMap<>();

    @Coerce
    @WrapOperation(method = {"poner*", "cuadro"}, at = @At(value = "NEW",
            target = "(Lcom/crist/celestech/cliente/cielo/TexturasCielo$Textura;)"
                    + "Lcom/crist/celestech/cliente/cielo/TexturasCielo$Clave;"), require = 0, allow = 3)
    private Object exile$textureKey(@Coerce Object texture, Operation<Object> original) {
        if (!(texture instanceof Enum<?>)) return original.call(texture);
        Object known = exile$unseeded.get(texture);
        if (known != null) return known;
        Object key = original.call(texture);
        Object previous = exile$unseeded.putIfAbsent(texture, key);
        return previous == null ? key : previous;
    }
}

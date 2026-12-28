package com.cybersicilian.exile_core.mixin.compat.decocraft;

import com.razz.decocraft.models.libgdx.Vector3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 3.0.11 compares every vertex transform with a fresh identity. Nothing else reads it. */
@Pseudo
@Mixin(targets = "com.razz.decocraft.models.bbmodel.BlockbenchBakery", remap = false)
abstract class FurnitureIdentityMixin {
    @Unique private static final Matrix4f exile$identity = new Matrix4f();

    @Redirect(method = "applyModelRotation", at = @At(value = "NEW", target = "()Lorg/joml/Matrix4f;"),
            require = 0, allow = 1)
    private Matrix4f exile$comparison(Vector3 position, Vector3 center, Matrix4f transform) {
        // An override of equals(Object) could mutate or retain the argument.
        return transform != null && transform.getClass() == Matrix4f.class ? exile$identity : new Matrix4f();
    }
}

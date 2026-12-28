package com.cybersicilian.exile_core.mixin.compat.decocraft;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.math.Transformation;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The pinned bakery reads its matrix without storing or mutating it. Scope a copy to one build. */
@Pseudo
@Mixin(targets = "com.razz.decocraft.models.bbmodel.BlockbenchModel", remap = false)
abstract class FurnitureBakeMixin {
    @Shadow @Final private ModelState bakeSettings;

    @Redirect(method = "buildQuads", at = @At(value = "NEW", target = "()Lorg/joml/Matrix4f;"),
            require = 0, allow = 1)
    private Matrix4f exile$unrotated(@Share("identity") LocalRef<Matrix4f> identity) {
        var matrix = identity.get();
        if (matrix == null) identity.set(matrix = new Matrix4f());
        return matrix;
    }

    @Redirect(method = "buildQuads", at = @At(value = "INVOKE",
            target = "Lcom/mojang/math/Transformation;getMatrix()Lorg/joml/Matrix4f;"),
            require = 0, allow = 1)
    private Matrix4f exile$rotation(Transformation transformation, @Share("rotation") LocalRef<Matrix4f> rotation) {
        // A custom ModelState can supply a different transform for each face.
        if (!(bakeSettings instanceof BlockModelRotation)) return transformation.getMatrix();
        var matrix = rotation.get();
        if (matrix == null) rotation.set(matrix = transformation.getMatrix());
        return matrix;
    }
}

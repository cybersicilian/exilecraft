package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.SharedFaces;
import java.lang.invoke.MethodHandles;
import java.util.function.UnaryOperator;
import net.minecraft.client.resources.model.SimpleBakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** FerriteCore 7.0.3 canonicalizes each face's vertex array at method entry. */
@Mixin(value = SimpleBakedModel.Builder.class, remap = false)
abstract class QuadFacesMixin {
    @Unique private static final UnaryOperator<Object> exile$faces = SharedFaces.bind(MethodHandles.lookup());

    @ModifyArg(method = {"addCulledFace", "addUnculledFace"},
            at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"),
            index = 0, require = 0, allow = 2)
    private Object exile$shareFace(Object value) {
        return exile$faces.apply(value);
    }
}

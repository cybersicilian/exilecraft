package com.cybersicilian.exile.compat.mixin.punchy;

import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.component.CustomModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Share only the serializer. Punchy's per-item rules and animation entries can change at runtime. */
@Pseudo
@Mixin(targets = "punchy.client.render.ToolTuning", remap = false)
abstract class ToolTuningMixin {
    @Unique private static final Gson exile$conditions = new Gson();

    @Redirect(method = "animationMergeKeyBase(Lpunchy/config/PunchyTuningConfig$CustomAnimationEntry;)Ljava/lang/String;",
            at = @At(value = "NEW", target = "()Lcom/google/gson/Gson;", remap = false), require = 0, remap = false)
    private static Gson exile$conditionSerializer() {
        return exile$conditions;
    }

    /** Direct access on this game version. Leave other types to Punchy's compatibility fallback. */
    @ModifyExpressionValue(method = "resolveCustomModelData(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/Integer;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;",
                    remap = false), require = 0, remap = false)
    private static Object exile$modelValue(Object value) {
        return value instanceof CustomModelData data ? Integer.valueOf(data.value()) : value;
    }
}

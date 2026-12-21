package com.cybersicilian.exile.compat.mixin.punchy;

import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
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

    @Shadow @Final private static Map<ResourceLocation, ?> ITEM_SPECIFICS;
    @Shadow @Final private static Map<ResourceLocation, ?> ITEM_SPECIFICS_BY_MODEL;
    @Shadow @Final private static Map<ResourceLocation, ?> ITEM_SPECIFICS_BY_RENAMED;
    @Shadow @Final private static Map<ResourceLocation, ?> ITEM_SPECIFICS_BY_MODEL_AND_RENAMED;

    /** Only read stack components for IDs with component-specific rules. Use the live maps across reloads. */
    @Inject(method = "getSpecificEntryBase(Lnet/minecraft/world/item/ItemStack;)Lpunchy/client/render/ToolTuning$SpecificEntry;",
            at = @At(value = "INVOKE", target = "Lpunchy/client/render/ToolTuning;resolveCustomModelData(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/Integer;"),
            cancellable = true, require = 0)
    private static void exile$plainRule(ItemStack stack, CallbackInfoReturnable<Object> result,
                                        @Local(ordinal = 0) ResourceLocation id) {
        if (!ITEM_SPECIFICS_BY_MODEL.containsKey(id) && !ITEM_SPECIFICS_BY_RENAMED.containsKey(id)
                && !ITEM_SPECIFICS_BY_MODEL_AND_RENAMED.containsKey(id)) {
            result.setReturnValue(ITEM_SPECIFICS.get(id));
        }
    }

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

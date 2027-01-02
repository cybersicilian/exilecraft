package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.FurnitureLeaves;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.Variant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the original independent ArrayLists. A singleton needs one slot, not ten. */
@Mixin(MultiVariant.Deserializer.class)
abstract class VariantListMixin {
    @WrapOperation(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;"
            + "Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/MultiVariant;",
            at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Lists;newArrayList()Ljava/util/ArrayList;"),
            require = 0, allow = 1)
    private ArrayList<Variant> exile$variantList(Operation<ArrayList<Variant>> original, JsonElement json) {
        if (!FurnitureLeaves.ENABLED) return original.call();
        int size = json instanceof JsonArray array ? array.size() : 1;
        // Never speculate beyond the first allocation of the original list for untrusted input.
        return size > 0 && size < 10 ? new ArrayList<>(size) : original.call();
    }
}

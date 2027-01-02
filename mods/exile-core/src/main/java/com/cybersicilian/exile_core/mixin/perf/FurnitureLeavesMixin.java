package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.FurnitureLeaves;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Run before publication, never while a render worker may be reading the definition. */
@Mixin(targets = "net.minecraft.client.renderer.block.model.BlockModelDefinition$Deserializer")
abstract class FurnitureLeavesMixin {
    @ModifyArg(method = "getVariants", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),
            index = 0, require = 0, allow = 1)
    private Object exile$selector(Object key) {
        return key instanceof String text ? FurnitureLeaves.selector(text) : key;
    }

    @ModifyReturnValue(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;"
            + "Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/BlockModelDefinition;",
            at = @At("RETURN"), require = 1)
    private BlockModelDefinition exile$shareFurniture(BlockModelDefinition definition) {
        if (FurnitureLeaves.ENABLED) FurnitureLeaves.share(definition);
        return definition;
    }
}

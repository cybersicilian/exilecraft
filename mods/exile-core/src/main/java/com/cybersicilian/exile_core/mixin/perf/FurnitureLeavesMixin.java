package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.FurnitureLeaves;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Run before publication, never while a render worker may be reading the definition. */
@Mixin(targets = "net.minecraft.client.renderer.block.model.BlockModelDefinition$Deserializer")
abstract class FurnitureLeavesMixin {
    @Unique private static final boolean exile$shareLeaves = Boolean.getBoolean("exilecraft.experiment.furnitureLeaves");

    @ModifyReturnValue(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;"
            + "Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/BlockModelDefinition;",
            at = @At("RETURN"), require = 1)
    private BlockModelDefinition exile$shareFurniture(BlockModelDefinition definition) {
        if (exile$shareLeaves) FurnitureLeaves.share(definition);
        return definition;
    }
}

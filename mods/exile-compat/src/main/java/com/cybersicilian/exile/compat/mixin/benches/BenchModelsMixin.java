package com.cybersicilian.exile.compat.mixin.benches;

import com.cybersicilian.exile.compat.benches.CompactBench;
import com.cybersicilian.exile.compat.benches.client.CushionVariant;
import java.util.LinkedHashMap;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockStateModelLoader.LoadedJson.class)
abstract class BenchModelsMixin {
    @Inject(method = "parse", at = @At("RETURN"))
    private void exile$compactBenchModels(ResourceLocation id, BlockModelDefinition.Context context,
            CallbackInfoReturnable<BlockModelDefinition> output) {
        if (!id.getNamespace().equals("everycomp") || !id.getPath().startsWith("hc/")
                || !(BuiltInRegistries.BLOCK.getOptional(id).orElse(null) instanceof CompactBench)) return;
        var variants = output.getReturnValue().getVariants();
        var compact = new LinkedHashMap<String, MultiVariant>();
        boolean legacy = false;
        for (var entry : variants.entrySet()) {
            String selector = entry.getKey();
            StringBuilder projected = new StringBuilder();
            boolean bare = true;
            for (String pair : selector.split(",")) {
                if (pair.startsWith("color=")) {
                    legacy = true;
                    bare = pair.equals("color=none");
                } else {
                    if (!projected.isEmpty()) projected.append(',');
                    projected.append(pair);
                }
            }
            if (bare) compact.put(projected.toString(), new CushionVariant(entry.getValue()));
        }
        if (legacy) {
            variants.clear();
            variants.putAll(compact);
        }
    }
}

package com.cybersicilian.exile_core.mixin.compat.modernfix;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

/** One ModernFix 5.28.0 builder per event. Only the ordered option strings are shared. */
@Pseudo
@Mixin(targets = "org.embeddedt.modernfix.neoforge.dynresources.ModelLocationBuilder", remap = false)
abstract class BakeVariantsMixin {
    @Unique private final LinkedHashMap<List<List<String>>, String[]> exile$variants = new LinkedHashMap<>(16, 0.75f, true);
    @Unique private final BitSet exile$seen = new BitSet(8192);
    @Unique private int exile$remaining = 8192;

    @Inject(method = "generateForBlock(Ljava/util/Set;Lnet/minecraft/world/level/block/Block;"
            + "Lnet/minecraft/resources/ResourceLocation;)V", cancellable = true, require = 0, allow = 1,
            locals = LocalCapture.CAPTURE_FAILSOFT, at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Lists;cartesianProduct(Ljava/util/List;)Ljava/util/List;"))
    private void exile$reuse(Set<ModelResourceLocation> out, Block block, ResourceLocation base,
                             CallbackInfo ci, Set<?> properties, List<List<String>> options) {
        if (options.isEmpty() || options.size() > 16) return;
        int count = 1;
        for (var axis : options) {
            if (!(axis instanceof ImmutableList<?>) || axis.isEmpty() || axis.size() > 2048 / count) return;
            count *= axis.size();
        }
        if (count < 2) return;
        // A first encounter uses the original loop. A collision only admits a grid sooner.
        // Reuse always checks every ordered option string.
        int tag = it.unimi.dsi.fastutil.HashCommon.mix(options.hashCode()) & 8191;
        if (!exile$seen.get(tag)) {
            exile$seen.set(tag);
            return;
        }
        var grid = exile$variants.get(options);
        if (grid != null) {
            for (String variant : grid) out.add(new ModelResourceLocation(base, variant));
        } else {
            int maxLength = options.size() - 1;
            for (var axis : options) {
                int widest = 0;
                for (String value : axis) widest = Math.max(widest, value.length());
                if (widest > 256 - maxLength) return;
                maxLength += widest;
            }
            var combinations = Lists.cartesianProduct(options);
            grid = new String[count];
            var text = new StringBuilder(maxLength);
            for (int i = 0; i < count; i++) {
                text.setLength(0);
                var row = combinations.get(i);
                for (int j = 0; j < row.size(); j++) {
                    if (j != 0) text.append(',');
                    text.append(row.get(j));
                }
                var raw = text.toString();
                var key = new ModelResourceLocation(base, raw);
                grid[i] = raw.equals(key.variant()) ? key.variant() : raw;
                out.add(key);
            }
            // Leave room for repeated grids even when unrelated blocks filled the builder first.
            while (count > exile$remaining || exile$variants.size() >= 512)
                exile$remaining += exile$variants.pollFirstEntry().getValue().length;
            exile$remaining -= count;
            exile$variants.put(List.copyOf(options), grid);
        }
        ci.cancel();
    }
}

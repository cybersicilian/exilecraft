package com.cybersicilian.exile_core.mixin.compat.decocraft;

import com.cybersicilian.exile_core.client.perf.PackedQuads;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** The private general quad list is completely baked before publication. Leave side lists alone. */
@Pseudo
@Mixin(targets = "com.razz.decocraft.models.bbmodel.BlockbenchModel", remap = false)
abstract class CompactFurnitureMixin {
    @ModifyReturnValue(method = "buildQuads", at = @At("RETURN"), require = 0, allow = 1)
    private List<BakedQuad> exile$packFurniture(List<BakedQuad> quads) {
        return Boolean.parseBoolean(System.getProperty("exilecraft.optimize.decocraftQuads", "true"))
                ? PackedQuads.pack(quads) : quads;
    }
}

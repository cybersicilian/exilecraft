package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.budget.TemplateInput;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StructureTemplateManager.class, remap = false)
abstract class TemplateInputMixin {
    @Redirect(method = "readStructure(Ljava/io/InputStream;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtAccounter;unlimitedHeap()Lnet/minecraft/nbt/NbtAccounter;"),
            require = 1, allow = 1)
    private NbtAccounter exile$templateInput() {
        return new TemplateInput();
    }
}

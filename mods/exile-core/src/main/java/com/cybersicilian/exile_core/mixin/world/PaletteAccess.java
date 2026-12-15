package com.cybersicilian.exile_core.mixin.world;

import java.util.List;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(StructureTemplate.Palette.class)
public interface PaletteAccess {
    @Invoker("<init>")
    static StructureTemplate.Palette exileCore$palette(List<StructureTemplate.StructureBlockInfo> blocks) {
        throw new AssertionError();
    }
}

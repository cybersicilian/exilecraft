package com.cybersicilian.exile_core.mixin.world;

import java.util.List;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StructureTemplate.class)
public interface TemplateAccess {
    @Accessor("palettes")
    List<StructureTemplate.Palette> exileCore$palettes();
}

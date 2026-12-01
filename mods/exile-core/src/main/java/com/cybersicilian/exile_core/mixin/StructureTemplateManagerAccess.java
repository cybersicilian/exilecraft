package com.cybersicilian.exile_core.mixin;

import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The server's loaded structure templates (vanilla's private final {@code structureRepository}), for the template expiry. */
@Mixin(StructureTemplateManager.class)
public interface StructureTemplateManagerAccess {
    @Accessor("structureRepository")
    Map<ResourceLocation, Optional<StructureTemplate>> exile$repository();

    @Mutable
    @Accessor("structureRepository")
    void exile$setRepository(Map<ResourceLocation, Optional<StructureTemplate>> repository);
}

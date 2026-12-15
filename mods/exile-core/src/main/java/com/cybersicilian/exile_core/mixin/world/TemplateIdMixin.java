package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.structure.TemplateIds;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Notes the id of every template the manager hands out, for {@link TemplateIds} (structure weathering, #3434). */
@Mixin(StructureTemplateManager.class)
public abstract class TemplateIdMixin {
    @ModifyReturnValue(method = "get(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;", at = @At("RETURN"))
    private Optional<StructureTemplate> exileCore$noteId(Optional<StructureTemplate> template, ResourceLocation id) {
        template.ifPresent(t -> TemplateIds.note(t, id));
        return template;
    }
}

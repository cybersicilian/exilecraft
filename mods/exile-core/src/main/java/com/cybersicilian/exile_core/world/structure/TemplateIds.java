package com.cybersicilian.exile_core.world.structure;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Which id each loaded structure template came from ({@code mixin.world.TemplateIdMixin}, on
 * {@code StructureTemplateManager.get}), so a {@link PieceStage} can ask which template a piece is
 * ({@link PieceStages#template()}). Weak keys: a template the manager lets go ({@code budget.TemplateExpiry}) is not
 * kept alive here. {@code StructureTemplate} keeps identity equality, so two templates never share an entry.
 */
public final class TemplateIds {
    private static final Map<StructureTemplate, ResourceLocation> IDS = Collections.synchronizedMap(new WeakHashMap<>());

    private TemplateIds() {
    }

    public static void note(StructureTemplate template, ResourceLocation id) {
        IDS.put(template, id);
    }

    /** The id the template was loaded under, or null (a template built in code, or one placed before the server knew it). */
    public static @Nullable ResourceLocation of(@Nullable StructureTemplate template) {
        return template == null ? null : IDS.get(template);
    }
}

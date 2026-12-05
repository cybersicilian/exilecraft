package com.cybersicilian.exile_tinkers.mixin.client;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import slimeknights.tconstruct.library.client.modifiers.ModifierIconManager;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/** Which modifiers have an icon: Tinkers draws its plain book for the rest, which would say nothing on a tooltip. */
@Mixin(value = ModifierIconManager.class, remap = false)
public interface ModifierIconManagerAccessor {
    @Accessor("modifierIcons")
    static Map<ModifierId, List<ResourceLocation>> exile$icons() {
        throw new AssertionError();
    }
}

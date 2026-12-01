package com.cybersicilian.exile.compat.jei;

import com.cybersicilian.exile.compat.CompatPatch;
import com.cybersicilian.exile.compat.ExileCompat;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiFeatures;
import net.minecraft.resources.ResourceLocation;

/**
 * JEI is in the pack only as a plugin source for EMI (DESIGN-CALLS #338), so its own GUI stays off: with EMI loaded, no
 * JEI ingredient list, search index, overlay or bookmarks are built (#1263). JEI's library half still starts, since
 * EMI's JEMI reads the JEI plugins' recipes, categories and ingredients from it; EMI already fills the GUI slots of
 * JEI's runtime (overlay, recipes screen, ingredient filter) with its own.
 */
@JeiPlugin
public final class EmiOnlyJei implements IModPlugin {
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "emi_only");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void configureJei(IJeiFeatures features) {
        if (CompatPatch.JEI_GUI_OFF.active()) features.disableJeiGui();
    }
}

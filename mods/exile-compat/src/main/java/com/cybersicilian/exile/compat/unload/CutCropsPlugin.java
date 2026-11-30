package com.cybersicilian.exile.compat.unload;

import com.blakebr0.mysticalagriculture.api.IMysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.MysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import com.cybersicilian.exile.compat.CompatPatch;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Mystical Agriculture finds this by its annotation in the mod scan, so it never loads without MA. MA's own plugin
 * always runs first ({@code PluginRegistry.loadPlugins}), so its crops are in the map when this one is asked for crops;
 * MA registers the crop blocks straight after every plugin has been asked (in the block {@code RegisterEvent}), so the
 * cut crops are removed here ({@link CutCrops}). {@code onPostRegisterCrops} would be too late: it runs at items.
 */
@MysticalAgriculturePlugin
public final class CutCropsPlugin implements IMysticalAgriculturePlugin {
    private static final Logger LOG = LogUtils.getLogger();

    @Override
    public void onRegisterCrops(ICropRegistry registry) {
        if (!CompatPatch.MYSTICAL_CUT_CROPS.active() || !CutIds.enabled("mysticalagriculture")) return;
        LOG.info("Exile Compat: {} cut Mystical Agriculture crops left unregistered", CutCrops.remove(registry));
    }
}

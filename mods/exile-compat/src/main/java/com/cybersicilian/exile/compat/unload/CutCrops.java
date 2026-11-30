package com.cybersicilian.exile.compat.unload;

import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * Leaves the crops the ledger cuts out of Mystical Agriculture's registry, so their crop block, essence and seeds are
 * never registered (#1231). MA asks its plugins for crops inside its block {@code RegisterEvent} and registers only
 * what its crop map then holds; no config switch reaches that map and the API has no remove, so the map is read by
 * reflection. Refusing the items one by one ({@link CutIds#refuse}) would leave MA holding crops whose items are
 * missing, so crops go whole, here. The list is {@link CutIds#crops()}, applied once {@code mysticalagriculture} is
 * enabled.
 */
final class CutCrops {
    private static final Logger LOG = LogUtils.getLogger();

    private CutCrops() {}

    /** Removes the cut crops from the registry; returns how many were removed (0 when MA's layout changed). */
    static int remove(ICropRegistry registry) {
        Set<ResourceLocation> cut = CutIds.crops();
        if (cut.isEmpty()) return 0;
        try {
            Field field = registry.getClass().getDeclaredField("crops");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, Crop> crops = (Map<ResourceLocation, Crop>) field.get(registry);
            int before = crops.size();
            crops.keySet().removeAll(cut);
            return before - crops.size();
        } catch (ReflectiveOperationException | ClassCastException | UnsupportedOperationException e) {
            LOG.warn("Exile Compat: Mystical Agriculture's crop registry changed shape; cut crops stay registered", e);
            return 0;
        }
    }
}

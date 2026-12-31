package com.cybersicilian.exile_core.client.motion;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import org.embeddedt.modernfix.api.entrypoint.ModernFixClientIntegration;

/**
 * ModernFix's hook for models baked on demand (its dynamic resources, which the pack turns on for the 8 GB budget,
 * #1047): a swinging block's state model is wrapped when ModernFix bakes it, so only the models the world actually
 * shows are made and kept. ModernFix finds this class through {@code "modernfix:integration"} in Exile Core's
 * {@code neoforge.mods.toml}, and nothing else names it, so it never loads without ModernFix.
 */
public final class SwingModelsOnDemand implements ModernFixClientIntegration {
    @Override
    public BakedModel onBakedModelLoad(ModelResourceLocation location, UnbakedModel unbaked, BakedModel baked, ModelState state,
            ModelBakery bakery, ModelBakery.TextureGetter textures) {
        baked = com.cybersicilian.exile_core.storage.client.BookcaseModel.wrap(location, baked);
        baked = com.cybersicilian.exile_core.client.terrain.TerrainBlending.wrap(location, baked);
        baked = com.cybersicilian.exile_core.multiblock.service.client.ServiceHousing.wrap(location, baked);
        baked = com.cybersicilian.exile_core.multiblock.form.client.JoinedFrames.wrap(location, baked);
        return com.cybersicilian.exile_core.client.bloom.SeasonalFlowers.wrapIfFlower(location,
                HiddenWhileSwinging.wrapIfSwinging(location, baked));   // and a staged wildflower's (#1781)
    }
}

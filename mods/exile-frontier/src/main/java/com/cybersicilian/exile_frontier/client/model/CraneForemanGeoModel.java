package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Crane Foreman's GeckoLib model ({@code geo/entity/crane_foreman.geo.json}, its clips, skin and glowmask, #2079,
 * #3000). The furnace grate glows only once its shutters open (the synced phase), eased in; the lamp and the torch's
 * pilot flame keep the glowmask's steady light. Cracked booms and heads show their wear ({@link BossWear}).
 */
public class CraneForemanGeoModel extends DefaultedEntityGeoModel<CraneForemanEntity> implements BossGeoRenderer.GlowStrength {
    private static final float EASE = 0.1F;
    private float furnace;

    public CraneForemanGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "crane_foreman"), false);
    }

    @Override
    public void setCustomAnimations(CraneForemanEntity crane, long instanceId, AnimationState<CraneForemanEntity> state) {
        super.setCustomAnimations(crane, instanceId, state);
        BossWear.apply(this, crane.parts());
        furnace += ((crane.furnaceOpen() ? 1.0F : 0.0F) - furnace) * EASE;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("furnace") ? furnace : -1.0F;
    }
}

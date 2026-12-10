package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Crane Foreman's GeckoLib model ({@code geo/entity/crane_foreman.geo.json}, its clips, skin and glowmask, #2079,
 * #3000). The furnace grate glows only once its shutters open (the synced phase), eased in; the lamp and the torch's
 * pilot flame keep the glowmask's steady light. Cracked booms and heads show their wear ({@link BossWear}).
 */
public class CraneForemanGeoModel extends DefaultedEntityGeoModel<CraneForemanEntity> implements BossGeoRenderer.GlowStrength {
    private static final float EASE = 0.1F, AIM_EASE = 0.3F;
    private float furnace;
    private final float[] aims = new float[4];
    private static final String[] HEADS = {"bucket", "torch", "hook", "ball"};

    public CraneForemanGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "crane_foreman"), false);
    }

    @Override
    public void setCustomAnimations(CraneForemanEntity crane, long instanceId, AnimationState<CraneForemanEntity> state) {
        super.setCustomAnimations(crane, instanceId, state);
        BossWear.apply(this, crane.parts());
        furnace += ((crane.furnaceOpen() ? 1.0F : 0.0F) - furnace) * EASE;
        // each boom turned on the slew toward what it strikes, as the server aims it (Minecraft's yaw is clockwise from
        // above, GeckoLib's Y turn counter-clockwise: hence the minus); eased, over whatever its clip draws
        for (int i = 0; i < HEADS.length; i++) {
            aims[i] += (crane.aim(i) - aims[i]) * AIM_EASE;
            float turn = -aims[i] * Mth.DEG_TO_RAD;
            getBone("boom_" + HEADS[i] + "_0").ifPresent(b -> b.setRotY(b.getRotY() + turn));
        }
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("furnace") ? furnace : -1.0F;
    }
}

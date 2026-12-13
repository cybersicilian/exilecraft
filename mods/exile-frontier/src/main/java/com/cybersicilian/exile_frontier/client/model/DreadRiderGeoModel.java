package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadRiderEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A Dread Queen's rider ({@code geo/entity/dread_rider.geo.json}, its animations, skin and glowmask): knight, horse and
 * standard in one model. A torn standard and a broken foreleg show through
 * {@link BossWear} until it remounts whole. Its standard's cloth glows in its court's dye
 * ({@link DreadRiderEntity#dye}; {@link BossGeoRenderer.GlowTint}), so each of the four courts, and the Review's white,
 * is known on sight (#3113).
 */
public class DreadRiderGeoModel extends DefaultedEntityGeoModel<DreadRiderEntity> implements BossGeoRenderer.GlowTint {
    private static final String CLOTH = "rider_cloth";
    /** The dye of the rider being drawn this frame (set in setCustomAnimations, read while the glowmask is drawn). */
    private int dye = -1;

    public DreadRiderGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "dread_rider"), false);
    }

    @Override
    public void setCustomAnimations(DreadRiderEntity rider, long instanceId, AnimationState<DreadRiderEntity> state) {
        super.setCustomAnimations(rider, instanceId, state);
        if (rider instanceof Parted parted) BossWear.apply(this, parted.parts());
        dye = rider.dye();
    }

    @Override
    public int tint(GeoBone bone) {
        return CLOTH.equals(bone.getName()) ? dye : -1;
    }
}

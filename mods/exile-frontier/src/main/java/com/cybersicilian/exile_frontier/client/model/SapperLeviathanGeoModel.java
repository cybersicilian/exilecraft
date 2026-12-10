package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Sapper Leviathan's GeckoLib model ({@code geo/entity/sapper_leviathan.geo.json}, its clips, skin and
 * {@code sapper_leviathan_glowmask.png}, #2079, #2999). Each seam's inner band glows only while that seam is open
 * (the synced {@code openSeams}), eased so a stretch flares and a recoil cools, so an open seam reads across the vault;
 * the goad's coils and lamp keep the glowmask's steady light. Broken plates fall off and leave the flesh bare
 * ({@link BossWear}); broken teeth go with their zone.
 */
public class SapperLeviathanGeoModel extends DefaultedEntityGeoModel<SapperLeviathanEntity>
        implements BossGeoRenderer.GlowStrength {
    private static final int SEAMS = 13;
    private static final float EASE = 0.25F;
    private final float[] seams = new float[SEAMS];

    public SapperLeviathanGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "sapper_leviathan"), false);
    }

    @Override
    public void setCustomAnimations(SapperLeviathanEntity worm, long instanceId, AnimationState<SapperLeviathanEntity> state) {
        super.setCustomAnimations(worm, instanceId, state);
        BossWear.apply(this, worm.parts());
        boolean teeth = worm.parts().broken("teeth");
        for (String t : new String[]{"teeth_top", "teeth_l", "teeth_r"}) getBone(t).ifPresent(b -> b.setHidden(teeth));
        int open = worm.openSeams();
        for (int i = 0; i < SEAMS; i++) seams[i] += (((open >> i) & 1) - seams[i]) * EASE;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (!name.startsWith("seam_")) return -1.0F;
        try {
            int i = Integer.parseInt(name.substring(5));
            return i >= 0 && i < SEAMS ? seams[i] : -1.0F;
        } catch (NumberFormatException e) {
            return -1.0F;
        }
    }
}

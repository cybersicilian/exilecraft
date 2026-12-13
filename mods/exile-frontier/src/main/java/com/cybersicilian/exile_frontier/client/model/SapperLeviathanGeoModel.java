package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRig;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Sapper Leviathan's GeckoLib model ({@code geo/entity/sapper_leviathan.geo.json}, its clips, skin and
 * {@code sapper_leviathan_glowmask.png}, #2079, #2999). Each seam's inner band glows only while that seam is open
 * (the synced {@code openSeams}), eased so a stretch flares and a recoil cools, so an open seam reads across the vault;
 * the goad's coils and lamp keep the glowmask's steady light. Broken plates fall off and leave the flesh bare
 * ({@link BossWear}); broken teeth go with their zone. While it crawls, lunges or swims its ring segments bend along
 * the {@code SpinePath} its collar drew, so the body trails where the head went (#2999).
 */
public class SapperLeviathanGeoModel extends DefaultedEntityGeoModel<SapperLeviathanEntity>
        implements BossGeoRenderer.GlowStrength {
    private static final int SEAMS = 13;
    private static final float EASE = 0.25F;
    private static final int SEGMENTS = 14;
    /** How far the model sinks while it is under the yard (pixels: six blocks), and how fast it goes. */
    private static final float SINK = 96.0F, SINK_EASE = 0.2F;
    private final float[] seams = new float[SEAMS];
    private float led, sunk;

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
        rideSpine(worm);
    }

    /**
     * Bends the ring segments along the path the collar drew, eased in while the path leads and out when a clip takes
     * the body back. Each {@code seg_NN} is a child of the one before, so each turns by how much the path's heading
     * changes over its own length; a bone's y turn runs against an entity's yaw, hence the minus. Under the yard the
     * whole worm sinks out of sight below the spoil.
     */
    private void rideSpine(SapperLeviathanEntity worm) {
        led += ((worm.spineLed() ? 1.0F : 0.0F) - led) * EASE;
        sunk += ((worm.under() ? 1.0F : 0.0F) - sunk) * SINK_EASE;
        if (sunk > 0.01F) getBone("root").ifPresent(b -> b.setPosY(b.getPosY() - SINK * sunk));
        if (led < 0.01F) return;
        float before = worm.yBodyRot;
        for (int i = 0; i < SEGMENTS; i++) {
            float yaw = worm.spine().yaw(LeviathanRig.NECK + LeviathanRig.SEGMENT * i);
            float turn = Mth.wrapDegrees(yaw - before) * Mth.DEG_TO_RAD * led;
            before = yaw;
            getBone(String.format("seg_%02d", i)).ifPresent(b -> b.setRotY(b.getRotY() - turn));
        }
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

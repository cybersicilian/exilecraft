package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrummotherEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Thrummother's GeckoLib model ({@code geo/entity/thrummother.geo.json}, docs/bosses/04-thrummother.md § Model):
 * her glow stripes, shard tip and antenna tips glow by her synced {@link ThrummotherEntity#glow()}, in the glowmask's
 * alpha ({@link BossGeoRenderer.GlowStrength}, #2581), so each buzz flashes and a Thrum's charge builds where it can be
 * seen; in a heat dance or while a heat ball is up the glow turns orange ({@link ThrummotherEntity#hot()}, #2652). The
 * shard cracks and breaks off through {@link BossWear}.
 */
public class ThrummotherGeoModel extends DefaultedEntityGeoModel<ThrummotherEntity>
        implements BossGeoRenderer.GlowStrength, BossGeoRenderer.GlowTint {
    /** A heat dance or ball (#2651): the glow shifts to orange. */
    private static final int HEAT = 0xFF8C33;
    private static final List<String> GLOW = List.of("abdomen_1_glow", "abdomen_2_glow", "abdomen_3_glow",
            "abdomen_4_glow", "shard_glow", "antenna_glow_l", "antenna_glow_r");
    /** The glow of the queen being drawn this frame (set in setCustomAnimations, read while the glowmask is drawn). */
    private float glow = 0.35F;
    private boolean hot;

    public ThrummotherGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "thrummother"), false);
    }

    @Override
    public void setCustomAnimations(ThrummotherEntity queen, long instanceId, AnimationState<ThrummotherEntity> state) {
        super.setCustomAnimations(queen, instanceId, state);
        if (queen instanceof Parted parted) BossWear.apply(this, parted.parts());
        glow = queen.glow();
        hot = queen.hot();
    }

    @Override
    public float glow(GeoBone bone) {
        return GLOW.contains(bone.getName()) ? glow : -1.0F; // the rest as drawn
    }

    @Override
    public int tint(GeoBone bone) {
        return hot && GLOW.contains(bone.getName()) ? HEAT : -1;
    }
}

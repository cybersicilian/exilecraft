package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrummotherEntity;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Thrummother's GeckoLib model ({@code geo/entity/thrummother.geo.json}, docs/bosses/04-thrummother.md § Model):
 * her glow stripes, shard tip and antenna tips swell with her synced glow, so each buzz flashes and a Thrum's charge
 * builds where it can be seen (the plan's glow alpha, done as the glow texels' size until the renderer drives
 * alpha). The shard cracks and breaks off through {@link BossWear}.
 */
public class ThrummotherGeoModel extends DefaultedEntityGeoModel<ThrummotherEntity> {
    private static final List<String> GLOW = List.of("abdomen_1_glow", "abdomen_2_glow", "abdomen_3_glow",
            "abdomen_4_glow", "shard_glow", "antenna_glow_l", "antenna_glow_r");

    public ThrummotherGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "thrummother"), false);
    }

    @Override
    public void setCustomAnimations(ThrummotherEntity queen, long instanceId, AnimationState<ThrummotherEntity> state) {
        super.setCustomAnimations(queen, instanceId, state);
        if (queen instanceof Parted parted) BossWear.apply(this, parted.parts());
        float swell = 1.0F + 0.12F * Math.max(0.0F, queen.glow() - 0.35F) / 0.65F;
        for (String bone : GLOW) {
            getBone(bone).ifPresent(b -> {
                b.setScaleX(b.getScaleX() * swell);
                b.setScaleY(b.getScaleY() * swell);
                b.setScaleZ(b.getScaleZ() * swell);
            });
        }
    }
}

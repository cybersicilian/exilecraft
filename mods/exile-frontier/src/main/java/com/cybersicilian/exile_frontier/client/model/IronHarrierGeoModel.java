package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.harrier.IronHarrierEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Iron Harrier's GeckoLib model ({@code geo/entity/iron_harrier.geo.json}, its clips, skin, cracks and
 * {@code iron_harrier_glowmask.png}, #2079, #3001). Rent sail panels tear away and bare their ribs ({@link BossWear});
 * the afterburner shows only in Dissonant's burn (phase three) and the grapnel only from phase two, as
 * {@code bosses.HIDDEN} has them; the wings' beat follows its synced airspeed on its own controller
 * ({@code HarrierRig.register}).
 */
public class IronHarrierGeoModel extends DefaultedEntityGeoModel<IronHarrierEntity> {
    public IronHarrierGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "iron_harrier"), false);
    }

    @Override
    public void setCustomAnimations(IronHarrierEntity harrier, long instanceId, AnimationState<IronHarrierEntity> state) {
        super.setCustomAnimations(harrier, instanceId, state);
        BossWear.apply(this, harrier.parts());
        int phase = harrier.phase();
        getBone("afterburner").ifPresent(b -> b.setHidden(phase < 3));
        getBone("grapnel").ifPresent(b -> b.setHidden(phase < 2));
    }
}

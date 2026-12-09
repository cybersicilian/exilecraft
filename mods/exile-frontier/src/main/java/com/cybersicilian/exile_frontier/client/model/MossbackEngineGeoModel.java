package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Mossback Engine's GeckoLib model ({@code geo/entity/mossback_engine.geo.json}, docs/bosses/05-mossback-engine.md
 * § Model, "What the fight code sets"): its moss shows until the Burn-off, then the heat seams at its joints and its
 * whistles' mouths glow instead; without the moss a curled or flipped pose stands lower, so the root drops 3 px.
 * Broken legs show their stumps through {@link BossWear}.
 */
public class MossbackEngineGeoModel extends DefaultedEntityGeoModel<MossbackEngineEntity> {
    private static final List<String> MOSS = List.of("moss_head", "moss1", "moss2", "moss3", "moss4", "moss5", "moss_tail");
    private static final List<String> HOT = List.of("seam_1", "seam_2", "seam_3", "seam_4", "seam_5", "seam_6",
            "stack_l_mouth", "stack_r_mouth");
    /** Model pixels the root drops in a curled pose once the moss is gone. */
    private static final float BARE_DROP = 3.0F;

    public MossbackEngineGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "mossback_engine"), true);
    }

    @Override
    public void setCustomAnimations(MossbackEngineEntity engine, long instanceId, AnimationState<MossbackEngineEntity> state) {
        super.setCustomAnimations(engine, instanceId, state);
        if (engine instanceof Parted parted) BossWear.apply(this, parted.parts());
        boolean burned = engine.burned();
        for (String bone : MOSS) getBone(bone).ifPresent(b -> b.setHidden(burned));
        for (String bone : HOT) getBone(bone).ifPresent(b -> b.setHidden(!burned));
        boolean curled = switch (engine.stance()) {
            case FLIPPED, GYRE, DIGGING, LOCKED, TUNNELLING -> true;
            default -> false;
        };
        getBone("root").ifPresent(b -> b.setPosY(b.getPosY() - (burned && curled ? BARE_DROP : 0.0F)));
    }
}

package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRegentEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Ooze Regent's GeckoLib model ({@code geo/entity/ooze_regent.geo.json}, docs/bosses/02-ooze-regent.md § Model,
 * "What the fight code sets"): its body turns only in quarters, so the {@code aim} bone carries the rest of the turn to
 * where its pseudopods reach; under the island (the Drink) the whole drop is hidden. The crown's crystals show their
 * cracks and break through {@link BossWear}.
 */
public class OozeRegentGeoModel extends DefaultedEntityGeoModel<OozeRegentEntity> {
    /** The earth islands' skin (same UVs), worn when a Sounding Weight raised it from an earth island's pool. */
    private static final ResourceLocation EARTH =
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "textures/entity/ooze_regent_earth.png");

    public OozeRegentGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "ooze_regent"), false);
    }

    @Override
    public ResourceLocation getTextureResource(OozeRegentEntity regent) {
        return regent.variant() == OozeRegentEntity.Variant.EARTH ? EARTH : super.getTextureResource(regent);
    }

    @Override
    public void setCustomAnimations(OozeRegentEntity regent, long instanceId, AnimationState<OozeRegentEntity> state) {
        super.setCustomAnimations(regent, instanceId, state);
        if (regent instanceof Parted parted) BossWear.apply(this, parted.parts());
        float turn = Mth.wrapDegrees(regent.aimDrawn(state.getPartialTick()) - regent.yBodyRot);
        getBone("aim").ifPresent(b -> b.setRotY(b.getRotY() - turn * Mth.DEG_TO_RAD));
        getBone("root").ifPresent(b -> b.setHidden(regent.beneath()));
    }
}

package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Arc Tyrant's GeckoLib model ({@code geo/entity/arc_tyrant.geo.json}, its clips, its skin and
 * {@code arc_tyrant_glowmask.png}: the tail of lightning, the crown's eight lamps, the claws' tips and the eye; #3105).
 * The crown turns on the tyrant's own synced spin ({@link ArcTyrantEntity#crownTurn}: 2 degrees a tick perched, three
 * turns in a leader, still when earthed), on top of whatever clip plays, so no clip ends wound up. Riding an arc it is
 * hidden: the leader's line is all there is. Earthed, its glow dims; over its 80-tick death it gutters out. Broken
 * claws, the coil and crown segments show through {@link BossWear}.
 */
public class ArcTyrantGeoModel extends DefaultedEntityGeoModel<ArcTyrantEntity> implements BossGeoRenderer.GlowStrength {
    private static final float DEATH_TICKS = 80.0F;
    /** Its glow perched, and earthed (drained into the floor). */
    private static final float LIVE = 1.0F, DRAINED = 0.4F, EASE = 0.2F;

    private float lit = LIVE;

    public ArcTyrantGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "arc_tyrant"), false);
    }

    @Override
    public void setCustomAnimations(ArcTyrantEntity tyrant, long instanceId, AnimationState<ArcTyrantEntity> state) {
        super.setCustomAnimations(tyrant, instanceId, state);
        BossWear.apply(this, tyrant.parts());
        float turn = (float) Math.toRadians(tyrant.crownTurn(state.getPartialTick()));
        getBone("crown").ifPresent(b -> b.setRotY(b.getRotY() + turn));
        getBone("root").ifPresent(b -> b.setHidden(tyrant.riding()));
        float want = tyrant.earthed() ? DRAINED : LIVE;
        if (tyrant.deathTime > 0) {
            want *= Mth.clamp(1.0F - (tyrant.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F);
        }
        lit += (want - lit) * EASE;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F; // every glow below rides on the root's
    }
}

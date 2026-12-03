package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingRingBells;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Tolling Ring's GeckoLib model ({@code geo/entity/tolling_ring.geo.json}, built by
 * {@code tools/textures/boss_drafts/tolling_ring_rig.py} and {@code bosses.py}). The bells' mouths light through a
 * toll's tell, the hub's window swells on every beat of its clock, and a bell broken off hides ({@link BossWear}) once
 * its fall in the break clip has been seen.
 */
public class TollingRingGeoModel extends DefaultedEntityGeoModel<TollingRingEntity> {
    private static final String[] ZONES = breakable();
    /** Ticks a beat: the Ring's clock, as its idle sways. */
    private static final float BEAT = 10.0F;

    public TollingRingGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_ring"));
    }

    private static String[] breakable() {
        return java.util.stream.IntStream.range(0, TollingRingBells.COUNT)
                .filter(i -> TollingRingBells.brokenAt(i) != Integer.MAX_VALUE)
                .mapToObj(TollingRingEntity::bell).toArray(String[]::new);
    }

    @Override
    public void setCustomAnimations(TollingRingEntity ring, long instanceId, AnimationState<TollingRingEntity> state) {
        super.setCustomAnimations(ring, instanceId, state);
        BossWear.apply(this, ring.parts(), ZONES);
        boolean lit = ring.tollDrawing();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            // Every flag both ways, every frame: the model's bones are shared by every Ring drawn.
            if (ring.bellFalling(i)) getBone(TollingRingEntity.bell(i)).ifPresent(b -> b.setHidden(false));
            getBone(TollingRingEntity.bell(i) + "_glow").ifPresent(b -> b.setHidden(!lit));
        }
        float since = ((ring.tickCount + state.getPartialTick()) % BEAT) / BEAT;
        float swell = 1.0F + 0.3F * (1.0F - since) * (1.0F - since);
        getBone("hub_window").ifPresent(b -> {
            b.setScaleX(swell);
            b.setScaleZ(swell);
        });
    }
}

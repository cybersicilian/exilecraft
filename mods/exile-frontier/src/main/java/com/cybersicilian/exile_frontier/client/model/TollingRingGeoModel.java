package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingRingBells;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Tolling Ring's GeckoLib model ({@code geo/entity/tolling_ring.geo.json}, built by
 * {@code tools/textures/boss_drafts/tolling_ring_rig.py} and {@code bosses.py}). The bells' mouths light through a
 * toll's tell, the hub's window swells on every beat of its clock, and a bell broken off hides ({@link BossWear}) once
 * its fall in the break clip has been seen. A bell humming before a sortie shivers with its lip lit, and one out on a
 * sortie leaves its hook empty (it flies as a {@code tolling_bell}).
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
        float t = ring.tickCount + state.getPartialTick();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            // Every flag both ways, every frame: the model's bones are shared by every Ring drawn.
            String bell = TollingRingEntity.bell(i);
            if (ring.bellFalling(i)) getBone(bell).ifPresent(b -> b.setHidden(false));
            if (ring.bellAway(i)) getBone(bell).ifPresent(b -> b.setHidden(true)); // out on a sortie: its hook is empty
            boolean humming = ring.bellHumming(i);
            getBone(bell + "_glow").ifPresent(b -> b.setHidden(!lit && !humming));
            // The hum's shiver, on top of the idle's sway (which sets the bell's rotation afresh every frame).
            if (humming) getBone(bell).ifPresent(b -> {
                b.setRotX(b.getRotX() + 0.07F * Mth.sin(t * 2.7F));
                b.setRotZ(b.getRotZ() + 0.07F * Mth.cos(t * 3.3F));
            });
        }
        float since = (t % BEAT) / BEAT;
        float swell = 1.0F + 0.3F * (1.0F - since) * (1.0F - since);
        getBone("hub_window").ifPresent(b -> {
            b.setScaleX(swell);
            b.setScaleZ(swell);
        });
    }
}

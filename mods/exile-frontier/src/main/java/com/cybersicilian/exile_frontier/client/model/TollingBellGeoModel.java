package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingBellEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A loose bell's GeckoLib model ({@code geo/entity/tolling_bell.geo.json}, built with the Tolling Ring's): its mouth
 * lights as it hums and lunges, it shivers through its hum (the tell before a dash), and a bell whose Ring is gone
 * swings wild on its broken chain as it drops.
 */
public class TollingBellGeoModel extends DefaultedEntityGeoModel<TollingBellEntity> {
    /** The clip's draw-back, its -30 degrees as the bone holds it (GeckoLib flips a rotation's x into the bone's). */
    private static final float DRAW_BACK = (float) Math.toRadians(30.0);

    public TollingBellGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_bell"));
    }

    @Override
    public void setCustomAnimations(TollingBellEntity bell, long instanceId, AnimationState<TollingBellEntity> state) {
        super.setCustomAnimations(bell, instanceId, state);
        boolean lit = bell.lunging() || bell.humming();
        getBone("bell_glow").ifPresent(b -> b.setHidden(!lit));
        float t = bell.tickCount + state.getPartialTick();
        float fallen = bell.fallen(state.getPartialTick());
        // On top of the clip (which sets the bone afresh every frame): the hum's shiver, or the fall's wild swing.
        if (bell.humming()) getBone("bell").ifPresent(b -> {
            b.setRotX(b.getRotX() + 0.08F * Mth.sin(t * 2.9F));
            b.setRotZ(b.getRotZ() + 0.08F * Mth.cos(t * 3.4F));
        });
        // The lunge's draw-back: it leans away through the hum, then hands over to the clip's own (#2168).
        float back = bell.drawnBack(state.getPartialTick());
        if (back > 0.0F) getBone("bell").ifPresent(b -> b.setRotX(b.getRotX() + DRAW_BACK * back * back * (3.0F - 2.0F * back)));
        if (fallen > 0.0F) getBone("bell").ifPresent(b -> {
            float wild = Math.min(1.0F, fallen / 10.0F);
            b.setRotX(b.getRotX() + 0.9F * wild * Mth.sin(fallen * 0.7F));
            b.setRotZ(b.getRotZ() + 0.6F * wild * Mth.cos(fallen * 0.9F));
        });
    }
}

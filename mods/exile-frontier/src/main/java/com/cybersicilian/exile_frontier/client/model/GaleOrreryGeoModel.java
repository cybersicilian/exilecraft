package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.GaleOrreryEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Gale Orrery's GeckoLib model ({@code geo/entity/gale_orrery.geo.json}, built by {@code tools/textures/bosses.py}).
 * The weathervane turns to point the way the next gust will shove ({@link GaleOrreryEntity#vaneYaw}, on top of its
 * clips' flutter, which key the vane every frame), the gale ring's lips glow through a gust's tell, the planets leave
 * their arms once the release has thrown them, and lightning shows in the storm glass as a strike lands.
 */
public class GaleOrreryGeoModel extends DefaultedEntityGeoModel<GaleOrreryEntity> {
    public GaleOrreryGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "gale_orrery"));
    }

    @Override
    public void setCustomAnimations(GaleOrreryEntity orrery, long instanceId, AnimationState<GaleOrreryEntity> state) {
        super.setCustomAnimations(orrery, instanceId, state);
        float partial = state.getPartialTick();
        // The model turns with the body (180 - body yaw); a vane turned by (body - wind) then points along the wind.
        float body = Mth.rotLerp(partial, orrery.yBodyRotO, orrery.yBodyRot);
        float turn = Mth.wrapDegrees(body - orrery.vaneYaw(partial)) * Mth.DEG_TO_RAD;
        getBone("vane").ifPresent(b -> b.setRotY(b.getRotY() + turn));
        getBone("gale_edges").ifPresent(b -> b.setHidden(!orrery.gustTold()));
        boolean loose = orrery.planetsLoose();
        getBone("planet_a").ifPresent(b -> b.setHidden(loose));
        getBone("planet_b").ifPresent(b -> b.setHidden(loose));
        getBone("lightning").ifPresent(b -> b.setHidden(!orrery.flashing()));
    }
}

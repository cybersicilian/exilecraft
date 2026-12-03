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
 * their arms once the release has thrown them, and lightning shows in the storm glass as a strike lands. A slab or
 * planet broken off its part hitbox ({@link BossWear}) is no longer drawn, and once the glass shatters its storm has
 * run loose ({@code LooseStormEntity}), so the cage is empty.
 */
public class GaleOrreryGeoModel extends DefaultedEntityGeoModel<GaleOrreryEntity> {
    private static final int SLABS = 8;
    /**
     * Its breakable zones (boss/parts, #1953): the storm glass (cracks glowing with the storm's light, then teeth at
     * its collars), the gale ring's eight slabs and the two planets (cracking, then gone).
     */
    private static final String[] ZONES = {"glass", "segment_0", "segment_1", "segment_2", "segment_3", "segment_4",
            "segment_5", "segment_6", "segment_7", "planet_a", "planet_b"};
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
        // A slab or planet broken off is simply gone (no stump); a slab's glowing lip goes with it.
        BossWear.apply(this, orrery.parts(), ZONES);
        for (int i = 0; i < SLABS; i++) {
            // Set both ways every frame: the model's bones are shared by every Orrery drawn.
            boolean gone = orrery.parts().wear("segment_" + i) >= 3;
            getBone("edge_" + i).ifPresent(b -> b.setHidden(gone));
        }
        if (orrery.planetsLoose()) {
            getBone("planet_a").ifPresent(b -> b.setHidden(true));
            getBone("planet_b").ifPresent(b -> b.setHidden(true));
        }
        boolean stormOut = orrery.parts().wear("glass") >= 3;
        getBone("storm").ifPresent(b -> b.setHidden(stormOut));
        getBone("lightning").ifPresent(b -> b.setHidden(stormOut || !orrery.flashing()));
    }
}

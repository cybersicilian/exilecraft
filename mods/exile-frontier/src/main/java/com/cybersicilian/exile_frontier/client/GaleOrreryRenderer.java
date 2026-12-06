package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.GaleOrreryEntity;
import com.cybersicilian.exile_frontier.client.model.GaleOrreryGeoModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Set;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * The Gale Orrery, drawn as every boss is ({@link BossGeoRenderer}) except that the lightning in its storm glass is
 * full bright in the model's own pass (#2003). The glowmask pass is depth-tested, and the glass in front of the storm
 * has already been drawn, so it would hide any glow inside; drawn full bright with the rest, the bolts are sorted in
 * behind the glass's panes like the cloud and shine through them. If another boss comes to hold light behind glass,
 * this belongs in {@link BossGeoRenderer} as a hook its model names the bones for.
 */
public class GaleOrreryRenderer extends BossGeoRenderer<GaleOrreryEntity> {
    /** The storm's crackling bolts, a strike's lightning and the vane's head as it aims a lance (children lit too). */
    private static final Set<String> LAMPS = Set.of("bolts", "lightning", "vane_glow");

    public GaleOrreryRenderer(EntityRendererProvider.Context context) {
        super(context, new GaleOrreryGeoModel(), 0.0F);
    }

    @Override
    public void renderRecursively(PoseStack pose, GaleOrreryEntity orrery, GeoBone bone, RenderType type,
            MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender, float partial, int light, int overlay,
            int colour) {
        if (LAMPS.contains(bone.getName())) light = LightTexture.FULL_BRIGHT;
        super.renderRecursively(pose, orrery, bone, type, buffers, buffer, isReRender, partial, light, overlay, colour);
    }
}

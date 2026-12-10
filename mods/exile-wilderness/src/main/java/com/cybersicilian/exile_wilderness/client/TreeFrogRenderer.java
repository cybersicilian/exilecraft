package com.cybersicilian.exile_wilderness.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.FrogRenderer;
import net.minecraft.world.entity.animal.frog.Frog;

/** Vanilla's frog, half the size, in the tree frog variants' own sheets (#1779). */
public final class TreeFrogRenderer extends FrogRenderer {
    public TreeFrogRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.15F;
    }

    @Override
    protected void scale(Frog frog, PoseStack pose, float partialTick) {
        pose.scale(0.5F, 0.5F, 0.5F);
    }
}

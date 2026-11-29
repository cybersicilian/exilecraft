package com.cybersicilian.exile_core.automata.client;

import com.cybersicilian.exile_core.automata.Automata;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a golem's Resonance cell on its back, riding the model part named in its {@link Placement} so it follows the
 * body's animation. A charged cell is drawn full-bright, so a working golem's back glows Resonance blue; a flat cell is
 * lit like the golem.
 */
public final class CellOnBackLayer<T extends LivingEntity, M extends HierarchicalModel<T>> extends RenderLayer<T, M> {
    /** Where the cell sits: a path of model part names from the root, then an offset in model pixels and a size. */
    public record Placement(List<String> part, float x, float y, float z, float scale) {}

    private final Placement at;
    private boolean broken;

    public CellOnBackLayer(RenderLayerParent<T, M> parent, Placement at) {
        super(parent);
        this.at = at;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T golem, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack cell = Automata.cell(golem);
        if (cell.isEmpty() || broken || golem.isInvisible()) return;
        pose.pushPose();
        try {
            ModelPart part = getParentModel().root();
            part.translateAndRotate(pose);
            for (String name : at.part()) {
                part = part.getChild(name);
                part.translateAndRotate(pose);
            }
        } catch (java.util.NoSuchElementException missing) {
            broken = true; // the model changed under us; draw nothing rather than float the cell
            pose.popPose();
            return;
        }
        pose.translate(at.x() / 16f, at.y() / 16f, at.z() / 16f);
        pose.mulPose(Axis.ZP.rotationDegrees(180)); // model space is upside down
        pose.scale(at.scale(), at.scale(), at.scale());
        int lit = Automata.charge(cell) > 0 ? LightTexture.FULL_BRIGHT : light;
        Minecraft.getInstance().getItemRenderer().renderStatic(cell, ItemDisplayContext.FIXED, lit, OverlayTexture.NO_OVERLAY,
                pose, buffers, golem.level(), golem.getId());
        pose.popPose();
    }
}

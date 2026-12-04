package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import com.cybersicilian.exile_core.look.client.WornMesh;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.client.DyedBuffers;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.item.ItemStack;

/** Draws the clothes in a player's vanity places ({@link ClothesItem}), each row in its dye, a hidden row not at all. */
public final class ClothesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** Inside out: what is worn over something is drawn after it. */
    private static final Place[] ROWS = {Place.FEET, Place.LEGS, Place.WAIST, Place.CHEST, Place.HANDS, Place.NECK, Place.HEAD, Place.FACE};

    public ClothesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
        for (Place row : ROWS) {
            ItemStack s = row.over != null ? Vanity.shown(p, row.over, ItemStack.EMPTY) : Vanity.worn(p, row);
            if (!(s.getItem() instanceof ClothesItem)) continue;
            MultiBufferSource dyed = DyedBuffers.begin(buffer, pose, p, row);
            try {
                draw(pose, dyed, getParentModel(), s, slim, ageInTicks, limbSwingAmount, light);
            } finally {
                DyedBuffers.end();
            }
        }
    }

    /** Draws a garment on a model as it is posed; nothing when the stack is not one. */
    public static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, ItemStack stack, boolean slim,
                            float age, float walk, int light) {
        if (!(stack.getItem() instanceof ClothesItem item)) return;
        Layers look = layers(item, stack, slim);
        Shapes.garment(item.piece().shape(), WornMesh.Fit.valueOf(item.piece().place().name()), look, slim)
                .ifPresent(mesh -> mesh.draw(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(LookBaker.texture(look, null))),
                        model, age, Math.min(walk, 1), false, light, OverlayTexture.NO_OVERLAY));
    }

    /** Whether what a head place shows hides the crown of the head, and the hair standing on it. */
    public static boolean coversCrown(ItemStack head) {
        return !head.isEmpty() && (!(head.getItem() instanceof ClothesItem c) || c.piece().covers());
    }

    private static Layers layers(ClothesItem item, ItemStack stack, boolean slim) {
        Clothes.Piece p = item.piece();
        List<Layers.Layer> over = new ArrayList<>();
        if (p.cloth()) over.add(new Layers.Layer(p.texture("", slim), item.colour(stack)));
        if (p.trim()) over.add(new Layers.Layer(p.texture("_trim", slim), Layers.NO_TINT));
        return new Layers("", over);
    }
}

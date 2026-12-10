package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.Form;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.CharacterData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.client.ClothesLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Draws the boxes a built look wears (docs/characters.md, Boxes): hair that stands or hangs, ears, horns, muzzles,
 * tails, spines. A hat or helmet hides the hair over the crown; a cloak or elytra hides what stands on the back.
 * What changes in play (#1744): a species whose form glows is drawn again, dim and at full light, over its body and
 * boxes, so it shows faintly in the dark; the slot its form grows swells a step at each turning of its blood.
 */
final class FeatureLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final String HAIR = "hair", BACK = "back";

    /** What the wearer has on that hides boxes: something over the crown, something down the back. */
    record Hidden(boolean crown, boolean back) {}

    FeatureLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (p.isInvisible() || !p.hasData(Characters.DATA.get())) return;
        CharacterData d = p.getData(Characters.DATA);
        Form form = LookKitLoader.current().form(d.species());
        if (form.glow() != 0) {   // the body, skin overlays and all, added over itself at full light
            getParentModel().renderToBuffer(pose, buffer.getBuffer(RenderType.eyes(getTextureLocation(p))),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glow(form));
        }
        var look = SleeperSkins.drawn(p, d.look());   // a form's colours too (#2838)
        List<LookKit.Worn> shapes = SleeperSkins.shapes(look);
        if (shapes.isEmpty()) return;
        ItemStack chest = Vanity.shown(p, EquipmentSlot.CHEST, p.getItemBySlot(EquipmentSlot.CHEST));
        Hidden hidden = new Hidden(ClothesLayer.coversCrown(Vanity.shown(p, EquipmentSlot.HEAD, p.getItemBySlot(EquipmentSlot.HEAD))),
                !Vanity.cape(p).isEmpty() || chest.is(Items.ELYTRA));
        draw(pose, buffer, getParentModel(), shapes, look.slender(), hidden, ageInTicks, Math.min(limbSwingAmount, 1), light,
                LivingEntityRenderer.getOverlayCoords(p, 0), ClothesLayer.shapes(p, shapes), form, d.turnings());
    }

    static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, List<LookKit.Worn> shapes, boolean slim,
                     Hidden hidden, float age, float walk, int light, int overlay, List<String> garments) {
        draw(pose, buffer, model, shapes, slim, hidden, age, walk, light, overlay, garments, Form.plain(""), 0);
    }

    /** The same, as a form changes them in play: grown by its turnings, and glowing. */
    static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, List<LookKit.Worn> shapes, boolean slim,
                     Hidden hidden, float age, float walk, int light, int overlay, List<String> garments, Form form, int turnings) {
        List<LookKit.Worn> drawn = hidden.back ? shapes.stream().filter(w -> !w.slot().equals(BACK)).toList() : shapes;
        List<LookKit.Worn> all = Stream.concat(drawn.stream(), garments.stream().map(LookKit::garment)).toList();
        for (LookKit.Worn w : drawn) {
            boolean hatted = hidden.crown && w.slot().equals(HAIR);
            float grow = form.growth(w.slot(), turnings);
            // each is cut round the firmer parts worn with it: hair round horns and brims, a beard round a snout
            Shapes.mesh(w.shape(), slim, LookKit.around(w, all)).ifPresent(mesh -> {
                var texture = LookBaker.texture(w.layers(), null);
                mesh.draw(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(texture)), model, age, walk, hatted, light,
                        overlay, 0xFFFFFFFF, grow);
                if (form.glow() != 0) mesh.draw(pose, buffer.getBuffer(RenderType.eyes(texture)), model, age, walk, hatted,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glow(form), grow);
            });
        }
    }

    /** A form's glow as a vertex colour: opaque, its channels how much of the texture is added. */
    private static int glow(Form form) { return 0xFF000000 | form.glow(); }
}

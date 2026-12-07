package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.LookKit;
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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Draws the boxes a built look wears (docs/characters.md, Boxes): hair that stands or hangs, ears, horns, muzzles,
 * tails, spines. A hat or helmet hides the hair over the crown; a cloak or elytra hides what stands on the back.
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
        var look = p.getData(Characters.DATA).look();
        List<LookKit.Worn> shapes = SleeperSkins.shapes(look);
        if (shapes.isEmpty()) return;
        ItemStack chest = Vanity.shown(p, EquipmentSlot.CHEST, p.getItemBySlot(EquipmentSlot.CHEST));
        Hidden hidden = new Hidden(ClothesLayer.coversCrown(Vanity.shown(p, EquipmentSlot.HEAD, p.getItemBySlot(EquipmentSlot.HEAD))),
                !Vanity.cape(p).isEmpty() || chest.is(Items.ELYTRA));
        var data = p.getData(Characters.DATA);
        float horns = data.species().equals("fellborn") ? 0.55f + 0.15f * Math.min(3, Math.max(0, data.turnings())) : 1;
        draw(pose, buffer, getParentModel(), shapes, look.slender(), hidden, ageInTicks, Math.min(limbSwingAmount, 1), light,
                LivingEntityRenderer.getOverlayCoords(p, 0), ClothesLayer.shapes(p), horns);
    }

    static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, List<LookKit.Worn> shapes, boolean slim,
                     Hidden hidden, float age, float walk, int light, int overlay, List<String> garments) {
        draw(pose, buffer, model, shapes, slim, hidden, age, walk, light, overlay, garments, 1);
    }

    private static void draw(PoseStack pose, MultiBufferSource buffer, HumanoidModel<?> model, List<LookKit.Worn> shapes, boolean slim,
                     Hidden hidden, float age, float walk, int light, int overlay, List<String> garments, float horns) {
        List<LookKit.Worn> drawn = hidden.back ? shapes.stream().filter(w -> !w.slot().equals(BACK)).toList() : shapes;
        List<LookKit.Worn> all = Stream.concat(drawn.stream(), garments.stream().map(LookKit::garment)).toList();
        for (LookKit.Worn w : drawn) {
            Shapes.mesh(w.shape(), slim, LookKit.around(w, all)).ifPresent(mesh -> mesh.draw(pose,
                    buffer.getBuffer(RenderType.entityCutoutNoCull(LookBaker.texture(w.layers(), null))), model, age, walk,
                    hidden.crown && w.slot().equals(HAIR), light, overlay, w.slot().equals("horns") ? horns : 1));
        }
    }
}

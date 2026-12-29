package com.cybersicilian.exile_core.implant.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.LimbState;
import com.cybersicilian.exile_core.implant.ImplantSync;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Fitted implants on the body model (#2967, {@link ImplantSync}): each implant shows on the part it sits in, as its
 * own item at a fifth of an item's size, set just off the skin. An optic sits over an eye (the next ones over the other
 * eye, then the temples), a core on the chest (then lower, then on the back), a servo down the outside of its arm or
 * leg. Up to {@link #SHOWN} show per part. They ride the model's parts after the species body has shaped them, as the
 * belt's holders do ({@code holder/client/HolderBelt}), and sit under worn armour, so a covered part hides its implants.
 * The item is the stand-in look until implants have worn models of their own.
 */
public final class ImplantWornLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** How many implants show on one part. */
    public static final int SHOWN = 4;
    private static final float SCALE = 0.2F;
    /** How far off the skin an implant sits, in sixteenths. */
    private static final float OFF = 0.35F;

    /** Head spots, in sixteenths from the neck: x, y, z and the turn about the upright axis. The face is at -z. */
    private static final float[][] HEAD = {
            {-2F, -4.5F, -4F - OFF, 0F}, {2F, -4.5F, -4F - OFF, 0F}, {-4F - OFF, -4.5F, 0F, 90F}, {4F + OFF, -4.5F, 0F, 90F}};
    /** Torso spots, from the neck: two on the chest, two on the back. */
    private static final float[][] TORSO = {
            {0F, 3.5F, -2F - OFF, 0F}, {0F, 8F, -2F - OFF, 0F}, {0F, 3.5F, 2F + OFF, 0F}, {0F, 8F, 2F + OFF, 0F}};
    /** How far down a limb, from its joint, the first implant sits, and the step to the next. */
    private static final float LIMB_FIRST = 2F, LIMB_STEP = 2.6F;
    /** The outside face of a limb from its joint: an arm's is 3 out, a leg's 2. */
    private static final float ARM_OUT = 3F, LEG_OUT = 2F;

    ImplantWornLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    /** Client set-up: the layer goes on both player models. */
    public static void init(IEventBus modBus) {
        modBus.addListener(ImplantWornLayer::addLayers);
    }

    static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model model : e.getSkins()) {
            if (e.getSkin(model) instanceof PlayerRenderer r) r.addLayer(new ImplantWornLayer(r));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        var organs = com.cybersicilian.exile_core.implant.Implants.appendages(p);
        if (organs.bits()!=0) AppendageModel.draw(pose,buffer,light,getParentModel(),organs,ageInTicks,p.onGround());
        var limbs = com.cybersicilian.exile_core.implant.Implants.limbs(p);
        if (limbs.bits()!=0) {
            for (var part : LimbState.LIMBS) ProsthesisModel.draw(pose,buffer,light,part(part),part,limbs.at(part),
                    p.getSkin().model()==PlayerSkin.Model.SLIM);
        }
        List<ImplantSync.Worn> worn = ImplantSync.heard(p.getId());
        if (worn.isEmpty()) return;
        int[] seen = new int[BodyPart.values().length];
        int seed = p.getId() * 31;
        for (ImplantSync.Worn w : worn) {
            if (limbs.at(w.part())==LimbState.Kind.MISSING) continue;
            int slot = seen[w.part().ordinal()]++;
            if (slot >= SHOWN) continue;
            float[] at = spot(w.part(), slot);
            pose.pushPose();
            part(w.part()).translateAndRotate(pose);
            pose.translate(at[0] / 16F, at[1] / 16F, at[2] / 16F);
            pose.mulPose(Axis.YP.rotationDegrees(at[3]));
            pose.mulPose(Axis.ZP.rotationDegrees(180F));   // model space runs down; the item sits upright
            pose.scale(SCALE, SCALE, SCALE);
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(w.item()), ItemDisplayContext.FIXED,
                    light, OverlayTexture.NO_OVERLAY, pose, buffer, p.level(), seed++);
            pose.popPose();
        }
    }

    private ModelPart part(BodyPart part) {
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        return switch (part) {
            case HEAD -> m.head;
            case TORSO -> m.body;
            case LEFT_ARM -> m.leftArm;
            case RIGHT_ARM -> m.rightArm;
            case LEFT_LEG -> m.leftLeg;
            case RIGHT_LEG -> m.rightLeg;
        };
    }

    /** Where implant {@code slot} of {@code part} sits on its model part: x, y, z in sixteenths, and its turn. */
    static float[] spot(BodyPart part, int slot) {
        return switch (part) {
            case HEAD -> HEAD[slot];
            case TORSO -> TORSO[slot];
            // The model's left arm is on +x; a limb's implants run down its outside face, turned to face outward.
            case LEFT_ARM -> new float[] {ARM_OUT + OFF, LIMB_FIRST + LIMB_STEP * slot, 0F, 90F};
            case RIGHT_ARM -> new float[] {-ARM_OUT - OFF, LIMB_FIRST + LIMB_STEP * slot, 0F, 90F};
            case LEFT_LEG -> new float[] {LEG_OUT + OFF, LIMB_FIRST + LIMB_STEP * slot, 0F, 90F};
            case RIGHT_LEG -> new float[] {-LEG_OUT - OFF, LIMB_FIRST + LIMB_STEP * slot, 0F, 90F};
        };
    }
}

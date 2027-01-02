package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.food.campfire.BowDrillItem;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * The bow drill's hands (Ian, 2026-11-29: skeuomorphic actions are animated). While drawing, the bow saws back and
 * forth across the spindle: in first person the held drill strokes left and right with a little lift at each turn and
 * a tremble that grows as the draw goes on; in third person the drawing arm saws while the other arm presses the
 * spindle down in front of the body. One stroke out and back takes {@link #STROKE_TICKS}.
 *
 * <p>The arm pose is a NeoForge enum extension of {@link HumanoidModel.ArmPose} (see
 * {@code META-INF/enumextensions.json}); the item's use animation is {@code UseAnim.CUSTOM} so vanilla's bow pose
 * doesn't win first.
 */
public final class BowDrillClient {
    /** Ticks for one stroke out and back (two passes of the cord over the spindle). */
    public static final float STROKE_TICKS = 10f;
    private static final float RAD_PER_TICK = (float) (Math.PI * 2.0) / STROKE_TICKS;

    /** The enum extension's argument holder, named in enumextensions.json: (twoHanded, transformer). */
    public static final EnumProxy<HumanoidModel.ArmPose> POSE_PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class,
            true, (IArmPoseTransformer) BowDrillClient::poseArms);

    private BowDrillClient() {}

    public static void init(IEventBus modBus) {
        if (!WorkBeat.animationsEnabled()) return;
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new Extensions(), CampfireRegistry.BOW_DRILL.get()));
    }

    /** How far through the draw (0..1) and the stroke phase (radians), from the using entity and this frame's partial tick. */
    static float ticksUsing(LivingEntity entity, float partialTick) {
        return entity.getTicksUsingItem() + partialTick;
    }

    public static float stroke(float ticks) {
        return Mth.sin(ticks * RAD_PER_TICK);
    }

    static float progress(float ticks) {
        return Mth.clamp(ticks / BowDrillItem.DRAW_TICKS, 0f, 1f);
    }

    static boolean drawing(LivingEntity entity, InteractionHand hand) {
        return entity.isUsingItem() && entity.getUsedItemHand() == hand && entity.getUseItem().getItem() instanceof BowDrillItem;
    }

    /**
     * Third person. {@code arm} is the arm holding the drill; the transformer poses both arms (HumanoidModel only
     * calls the using arm's pose while an item is in use). Inward is +yRot for the left arm and -yRot for the right.
     */
    static void poseArms(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float t = ticksUsing(entity, pt);
        float saw = stroke(t);
        float effort = progress(t);
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart bowArm = right ? model.rightArm : model.leftArm;
        ModelPart spindleArm = right ? model.leftArm : model.rightArm;
        float inBow = right ? -1f : 1f;
        float inSpindle = -inBow;
        // The bow arm reaches forward and low, sawing across the body; a faint bob at each turn of the stroke.
        bowArm.xRot = -0.95f + 0.08f * Mth.abs(Mth.cos(t * RAD_PER_TICK)) + model.head.xRot * 0.2f;
        bowArm.yRot = inBow * (0.2f + 0.45f * saw);
        bowArm.zRot = inBow * 0.1f * saw;
        // The other hand bears down on the spindle's top, steadier, with a tremble that grows with the effort.
        float tremble = 0.03f * effort * Mth.sin(t * 2.7f);
        spindleArm.xRot = -1.15f + tremble;
        spindleArm.yRot = inSpindle * 0.45f;
        spindleArm.zRot = 0f;
    }

    static final class Extensions implements IClientItemExtensions {
        private HumanoidModel.ArmPose pose;

        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            if (!drawing(entity, hand)) return null;
            if (pose == null) pose = POSE_PROXY.getValue();
            return pose;
        }

        /** First person: the drill held low and forward, sawing side to side across the screen. */
        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                               float partialTick, float equipProcess, float swingProcess) {
            InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (!drawing(player, hand)) return false;
            float side = arm == HumanoidArm.RIGHT ? 1f : -1f;
            float t = ticksUsing(player, partialTick);
            float saw = stroke(t);
            float turn = Mth.abs(Mth.cos(t * RAD_PER_TICK));
            float effort = progress(t);
            // vanilla's applyItemArmTransform base, then centre the hearth below the crosshair
            pose.translate(side * 0.56f, -0.52f + equipProcess * -0.6f, -0.72f);
            pose.translate(side * -0.24f + 0.14f * saw, 0.24f + 0.03f * turn, -0.34f + 0.04f * Mth.cos(t * RAD_PER_TICK));
            float tremble = effort * 0.6f * Mth.sin(t * 2.7f);
            pose.mulPose(Axis.XP.rotationDegrees(-25f + tremble));
            pose.mulPose(Axis.YP.rotationDegrees(side * 30f + 10f * saw));
            pose.mulPose(Axis.ZP.rotationDegrees(side * -12f + 4f * saw));
            return true;
        }
    }
}

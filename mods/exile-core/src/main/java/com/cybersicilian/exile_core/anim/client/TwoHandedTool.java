package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.client.BowDrillClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A shared work surface. Both cameras and both wrists use the same tool-local contact points. */
public record TwoHandedTool(WorkBeat verb, float phase, boolean left) {
    private static TwoHandedTool active(LivingEntity owner) {
        var stack = owner.getMainHandItem();
        if (stack.isEmpty() || !owner.getOffhandItem().isEmpty() || CombatPose.busy(owner)) return null;
        boolean left = owner.getMainArm() == HumanoidArm.LEFT;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (owner.isUsingItem()) {
            if (owner.getUseItem() != stack || !stack.is(CampfireRegistry.BOW_DRILL.get())) return null;
            return new TwoHandedTool(WorkBeat.LIGHT, BowDrillClient.stroke(owner.getTicksUsingItem() + partial), left);
        }
        var seen = BeatsClient.recent(owner);
        if (seen == null || seen.tool() == null || seen.tool().offhand() || !stack.is(seen.tool().item())) return null;
        boolean supported = switch (seen.verb()) {
            case GRIND, TIP_IN -> stack.is(AlchemyRegistry.MORTAR.get());
            case LIGHT -> stack.is(CampfireRegistry.BOW_DRILL.get());
            case KNEAD -> stack.is(HeldTool.ROLLERS);
            case ROCK, PUMP -> true;
            default -> false;
        };
        if (!supported) return null;
        var clip = Clips.get(seen.verb().clip());
        if (clip == null || clip.length() <= 0) return null;
        float t = (owner.tickCount - seen.at() + partial) / (20 * clip.length());
        if (t <= 0 || t >= 1) return null;
        if (seen.verb() == WorkBeat.LIGHT) t = HeldTool.drillStroke(t);
        return new TwoHandedTool(seen.verb(), t, left);
    }

    private PoseStack surface(boolean first) {
        var p = new PoseStack();
        float scale = first ? .60f : .56f;
        float wave = (float) Math.sin(4 * Math.PI * phase);
        p.translate(0, first ? -.225f : -.36f, first ? -1.05f : -.59f);
        if (left) p.mulPose(Axis.YP.rotationDegrees(180));
        if (verb == WorkBeat.ROCK) {
            scale *= .78f;
            p.translate(.095f * wave, .025f * wave * wave, 0);
            p.mulPose(Axis.XP.rotationDegrees(23));
            p.mulPose(Axis.ZP.rotationDegrees(12 * wave));
        } else if (verb == WorkBeat.PUMP) {
            p.mulPose(Axis.ZP.rotationDegrees(45));
        } else if (verb == WorkBeat.KNEAD) {
            p.mulPose(Axis.XP.rotationDegrees(-70));
            p.mulPose(Axis.ZP.rotationDegrees(-90));
            p.translate(.03125f * scale, -.3125f * scale, .03125f * scale);
        }
        p.scale(scale, scale, scale);
        p.translate(-.5f, -.5f, -.5f);
        return p;
    }

    private Vector3f wrist(boolean working, boolean first) {
        var p = surface(first);
        var at = new Vector3f();
        switch (verb) {
            case GRIND, TIP_IN -> {
                if (working) {
                    (verb == WorkBeat.GRIND ? ToolMechanism.MORTAR : ToolMechanism.LOAD).move(p, Leaf.MOVING, phase);
                    at.set(11, 14, 8);
                } else at.set(2, 5, 8);
            }
            case PUMP -> {
                ToolJoint.BELLOWS.move(p, working ? Leaf.LOWER : Leaf.UPPER, ToolJoint.BELLOWS.angle(verb, phase));
                if (working) at.set(14.5f, 9, 8);
                else at.set(7, 14, 8);
            }
            case LIGHT -> at.set(working ? 12 + ToolMechanism.DRILL.travel(phase).dx() : 8, working ? 6 : 13, 8);
            case KNEAD -> at.set(7.5f + ToolMechanism.ROLLER.travel(phase).dx(), working ? 19 : 7, 7.5f);
            case ROCK -> at.set(working ? 16 : 0, 10, 10);
            default -> throw new IllegalStateException(verb.name());
        }
        return p.last().pose().transformPosition(at.div(16));
    }

    static void poseArms(HumanoidModel<?> model, LivingEntity owner) {
        var tool = active(owner);
        if (tool == null) return;
        tool.aim(model.rightArm, !tool.left);
        tool.aim(model.leftArm, tool.left);
    }

    private void aim(ModelPart arm, boolean working) {
        var target = wrist(working, false);
        float x = -target.x - arm.x / 16, y = -target.y - arm.y / 16, z = target.z - arm.z / 16;
        arm.zRot = 0;
        arm.xRot = (float) -Math.atan2(Math.hypot(x, z), y);
        arm.yRot = (float) Math.atan2(-x, -z);
    }

    public static boolean third(LivingEntity owner, ItemStack stack, HumanoidArm arm, PoseStack pose,
                                MultiBufferSource buffers, int light) {
        if (arm != owner.getMainArm() || stack.isEmpty() || !stack.is(owner.getMainHandItem().getItem())) return false;
        var tool = active(owner);
        if (tool == null) return false;
        pose.pushPose();
        try {
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            tool.draw(owner, stack, pose, buffers, light, false);
        } finally {
            pose.popPose();
        }
        return true;
    }

    static void first(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible()
                || !event.getItemStack().is(player.getMainHandItem().getItem())) return;
        var tool = active(player);
        if (tool == null || !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        event.setCanceled(true);
        tool.draw(player, event.getItemStack(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), true);
        tool.hand(event, renderer, true);
        tool.hand(event, renderer, false);
    }

    private void hand(RenderHandEvent event, PlayerRenderer renderer, boolean working) {
        var player = Minecraft.getInstance().player;
        var at = wrist(working, true);
        boolean right = working != left;
        int side = right ? 1 : -1;
        var reach = new Vector3f(at).sub(side * .58f, -.76f, -.24f).normalize();
        var pose = event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, reach.x, reach.y, reach.z));
            // The skin ends at 12/16 from the shoulder. Keep its cuff outside the frustum
            // even with a raised grip, and leave the working edge of the tool visible.
            pose.scale(.66f, 1.34f, .66f);
            pose.translate(side * .375f, -.75f, 0);
            if (right) renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            else renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } finally {
            pose.popPose();
        }
    }

    private void draw(LivingEntity owner, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, boolean first) {
        var renderer = Minecraft.getInstance().getItemRenderer();
        var view = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var model = renderer.getModel(stack, owner.level(), owner, owner.getId());
        var display = new PoseStack();
        model.getTransforms().getTransform(view).apply(left, display);
        pose.pushPose();
        try {
            pose.mulPose(surface(first).last().pose());
            pose.translate(.5f, .5f, .5f);
            // Cancel the ordinary one-handed display transform. Keep the normal atlas, tint and foil passes.
            pose.mulPose(display.last().pose().invert());
            renderer.renderStatic(owner, stack, view, left, pose, buffers, owner.level(), light,
                    OverlayTexture.NO_OVERLAY, owner.getId());
        } finally {
            pose.popPose();
        }
    }
}

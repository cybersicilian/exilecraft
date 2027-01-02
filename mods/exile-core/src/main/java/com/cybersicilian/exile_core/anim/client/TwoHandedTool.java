package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.anim.client.ToolGrip.Kind;
import com.cybersicilian.exile_core.bestiary.SketchingKitItem;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.client.BowDrillClient;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.cybersicilian.exile_core.pottery.CrucibleItem;
import com.cybersicilian.exile_core.rockhound.AssayKitItem;
import com.cybersicilian.exile_core.survey.Survey;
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
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A shared work surface. Both cameras and both wrists use the same tool-local contact points. */
public record TwoHandedTool(ToolGrip grip) {
    private static boolean vessel(ItemStack stack) {
        return stack.getItem() instanceof CrucibleItem || stack.is(Livestock.PAILS)
                || stack.getItem() instanceof BucketItem;
    }

    // HeldTool has already matched the stack to the beat. Narrow ambiguous verbs here.
    static Kind kind(ItemStack stack, WorkBeat verb) {
        return switch (verb) {
            case GRIND -> stack.is(AlchemyRegistry.MORTAR.get()) ? Kind.MORTAR : null;
            case TIP_IN -> stack.is(AlchemyRegistry.MORTAR.get()) ? Kind.LOAD : vessel(stack) ? Kind.POUR : null;
            case LIGHT -> stack.is(CampfireRegistry.BOW_DRILL.get()) ? Kind.DRILL
                    : stack.is(Items.FLINT_AND_STEEL) ? Kind.STRIKER : null;
            case KNEAD -> stack.is(HeldTool.ROLLERS) ? Kind.ROLLER : null;
            case ROCK -> Kind.SIFTER;
            case PUMP -> Kind.PUMP;
            case INSCRIBE -> stack.getItem() instanceof SketchingKitItem ? Kind.SKETCH : null;
            case EXAMINE -> stack.getItem() instanceof AssayKitItem ? Kind.ASSAY : null;
            case STIR -> stack.is(AlchemyRegistry.PADDLE.get()) ? Kind.PADDLE : null;
            case FILE -> Kind.FILE;
            case TILL -> Kind.TILL;
            case STRIKE, PULL -> HeldTool.longHandle(stack)
                    ? (verb == WorkBeat.STRIKE ? Kind.STRIKE : Kind.PULL) : null;
            case NET -> stack.is(CritterNet.NETS) ? Kind.NET : null;
            case POUR, CLAMP -> vessel(stack) ? Kind.POUR : null;
            case MILK -> Kind.MILK;
            default -> null;
        };
    }

    private TwoHandedTool(Kind kind, float phase, boolean left) {
        this(new ToolGrip(kind, phase, left));
    }

    private static TwoHandedTool active(LivingEntity owner) {
        if (!WorkBeat.animationsEnabled()) return null;
        var stack = owner.getMainHandItem();
        if (stack.isEmpty() || !owner.getOffhandItem().isEmpty()) return null;
        var seen = BeatsClient.recent(owner);
        if (seen == null && !owner.isUsingItem() && !stack.is(Survey.SEXTANT.get())
                && !stack.is(Survey.THEODOLITE.get())) return null;
        if (CombatPose.busy(owner)) return null;
        boolean left = owner.getMainArm() == HumanoidArm.LEFT;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        if (owner.isUsingItem()) {
            if (owner.getUseItem() != stack || !stack.is(CampfireRegistry.BOW_DRILL.get())) return null;
            return new TwoHandedTool(Kind.DRILL, BowDrillClient.stroke(owner.getTicksUsingItem() + partial), left);
        }
        if (stack.is(Survey.SEXTANT.get()))
            return new TwoHandedTool(Kind.SEXTANT, HeldTool.sextantAngle(owner, partial), left);
        if (stack.is(Survey.THEODOLITE.get()))
            return new TwoHandedTool(Kind.THEODOLITE, HeldTool.scopeAngle(owner, partial), left);
        if (seen == null || seen.tool() == null || seen.tool().offhand() || !stack.is(seen.tool().item())) return null;
        var kind = kind(stack, seen.verb());
        if (kind == null) return null;
        var clip = Clips.get(seen.verb().clip());
        if (clip == null || clip.length() <= 0) return null;
        float t = (owner.tickCount - seen.at() + partial) / (20 * clip.length());
        if (t <= 0 || t >= 1) return null;
        if (kind == Kind.DRILL) t = HeldTool.drillStroke(t);
        return new TwoHandedTool(kind, t, left);
    }

    static boolean poseArms(HumanoidModel<?> model, LivingEntity owner) {
        var tool = active(owner);
        if (tool == null) return false;
        tool.aim(model.rightArm, !tool.grip.left());
        tool.aim(model.leftArm, tool.grip.left());
        return true;
    }

    private void aim(ModelPart arm, boolean working) {
        var target = grip.wrist(working, false);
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
        var at = grip.wrist(working, true);
        boolean right = working != grip.left();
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
        boolean left = grip.left();
        var view = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var model = renderer.getModel(stack, owner.level(), owner, owner.getId());
        var display = new PoseStack();
        model.getTransforms().getTransform(view).apply(left, display);
        pose.pushPose();
        try {
            pose.mulPose(grip.surface(first).last().pose());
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

package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.food.campfire.BowDrillItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * Plays a body's last work beat ({@link BeatsClient#recent}) on a humanoid model, from the same Bedrock clip Punchy!
 * Moves reads ({@link Clips}): a townsperson or another player working a station strikes, stirs and cranks as you do
 * (docs/animation.md § Work and crafting, § Who sees what; docs/npc-artisans-observed). Every {@code PlayerModel} calls
 * it ({@code mixin/anim/WorkPoseMixin}); while it plays, Moves is told to yield ({@link #playing}).
 *
 * <p>Call it after the model's own {@code setupAnim}. The clip adds to the pose (walking, looking) rather than replacing
 * it. Bedrock's x axis is mirrored against the Java model's, so a clip's y and z rotations and x position change sign,
 * and its y position too (Bedrock's y is up, the model's down). Only the six humanoid bones move: tails, ears and
 * a species' other parts ride on the body as they already do ({@code SpeciesBody}), so one clip fits every build.
 */
public final class WorkPose {
    private static final float[] V = new float[3];

    private WorkPose() {}

    /**
     * Whether the entity's work clip is playing this tick: what {@code compat/punchy/MovesYield} tells Punchy! Moves, so
     * it steps aside from a working player. Client thread only.
     */
    public static boolean playing(Entity entity) {
        BeatsClient.Seen seen = BeatsClient.recent(entity);
        Clips.Clip clip = seen == null ? null : Clips.get(seen.verb().clip());
        return clip != null && time(clip, seen, entity.tickCount) >= 0;
    }

    /** Adds the entity's work clip, if one is playing, to the model's pose. Client render thread only. */
    public static void apply(HumanoidModel<?> model, LivingEntity entity, float ageInTicks) {
        BeatsClient.Seen seen = BeatsClient.recent(entity);
        if (ageInTicks == 0) return;
        if (entity.isUsingItem() && entity.getUseItem().getItem() instanceof BowDrillItem) {
            TwoHandedTool.poseArms(model, entity);
            sleeves(model);
            return;
        }
        if (seen == null) return;
        Clips.Clip clip = Clips.get(seen.verb().clip());
        if (clip == null) return;
        float t = time(clip, seen, ageInTicks);
        if (t < 0) return;
        // Clips are authored with the tool on the right. Reflect only the clip, never the base pose.
        applyClip(model, clip, t, entity.getMainArm() == HumanoidArm.LEFT);
        TwoHandedTool.poseArms(model, entity);
        sleeves(model);
    }

    private static void sleeves(HumanoidModel<?> model) {
        if (model instanceof PlayerModel<?> player) {
            player.leftSleeve.copyFrom(model.leftArm);
            player.rightSleeve.copyFrom(model.rightArm);
        }
    }

    static void applyClip(HumanoidModel<?> model, Clips.Clip clip, float t, boolean left) {
        int side = left ? -1 : 1;
        bone(clip, "head", model.head, t, side);
        float pitch = model.body.xRot;
        bone(clip, "body", model.body, t, side);
        // Split the bend across equal-length torso and legs. The hips follow the waist
        // and the counter-rotation keeps both feet planted through a standing stroke.
        if (!model.riding && !model.crouching && model.swimAmount == 0) {
            float lean = (model.body.xRot - pitch) * .5f;
            model.body.xRot -= lean;
            float hip = 12 * Mth.sin(lean);
            model.leftLeg.z += hip;
            model.rightLeg.z += hip;
            model.leftLeg.xRot -= lean;
            model.rightLeg.xRot -= lean;
        }
        bone(clip, "right_arm", left ? model.leftArm : model.rightArm, t, side);
        bone(clip, "left_arm", left ? model.rightArm : model.leftArm, t, side);
        bone(clip, "right_leg", left ? model.leftLeg : model.rightLeg, t, side);
        bone(clip, "left_leg", left ? model.rightLeg : model.leftLeg, t, side);
        model.hat.copyFrom(model.head);
        if (model instanceof PlayerModel<?> p) {
            p.jacket.copyFrom(p.body);
            p.rightSleeve.copyFrom(p.rightArm);
            p.leftSleeve.copyFrom(p.leftArm);
            p.rightPants.copyFrom(p.rightLeg);
            p.leftPants.copyFrom(p.leftLeg);
        }
    }

    /** Seconds into the clip at {@code ageInTicks}, or -1 when the beat has not landed or has played out. */
    private static float time(Clips.Clip clip, BeatsClient.Seen seen, float ageInTicks) {
        if (ageInTicks == 0) return -1;  // first-person hand pass, including an entity's first tick
        float t = (ageInTicks - seen.at()) / 20f;
        return t < 0 || t > clip.length() ? -1 : t;
    }

    private static void bone(Clips.Clip clip, String name, ModelPart part, float t, int side) {
        Clips.Bone bone = clip.bones().get(name);
        if (bone == null) return;
        if (bone.rotation() != null) {
            bone.rotation().sample(t, V);
            part.xRot += V[0] * Mth.DEG_TO_RAD;
            part.yRot -= side * V[1] * Mth.DEG_TO_RAD;
            part.zRot -= side * V[2] * Mth.DEG_TO_RAD;
        }
        if (bone.position() != null) {
            bone.position().sample(t, V);
            part.x -= side * V[0];
            part.y -= V[1];
            part.z += V[2];
        }
    }
}

package com.cybersicilian.exile_core.anim.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Plays a body's last work beat ({@link BeatsClient#recent}) on a humanoid model, from the same Bedrock clip Punchy!
 * Moves plays on the player ({@link Clips}): a townsperson working a station strikes, stirs and cranks as you do
 * (docs/animation.md § Work and crafting; docs/npc-artisans-observed).
 *
 * <p>Call it after the model's own {@code setupAnim}. The clip adds to the pose (walking, looking) rather than replacing
 * it. Bedrock's x axis is mirrored against the Java model's, so a clip's y and z rotations and x position change sign,
 * and its y position too (Bedrock's y is up, the model's down). Only the six humanoid bones move: tails, ears and
 * a species' other parts ride on the body as they already do ({@code SpeciesBody}), so one clip fits every build.
 */
public final class WorkPose {
    private static final float[] V = new float[3];

    private WorkPose() {}

    /** Adds the entity's work clip, if one is playing, to the model's pose. Client render thread only. */
    public static void apply(HumanoidModel<?> model, LivingEntity entity, float ageInTicks) {
        BeatsClient.Seen seen = BeatsClient.recent(entity.getId());
        if (seen == null) return;
        Clips.Clip clip = Clips.get(seen.verb().clip());
        if (clip == null) return;
        float t = (ageInTicks - seen.at()) / 20f;
        if (t < 0 || t > clip.length()) return;
        bone(clip, "head", model.head, t);
        bone(clip, "body", model.body, t);
        bone(clip, "right_arm", model.rightArm, t);
        bone(clip, "left_arm", model.leftArm, t);
        bone(clip, "right_leg", model.rightLeg, t);
        bone(clip, "left_leg", model.leftLeg, t);
        model.hat.copyFrom(model.head);
        if (model instanceof PlayerModel<?> p) {
            p.jacket.copyFrom(p.body);
            p.rightSleeve.copyFrom(p.rightArm);
            p.leftSleeve.copyFrom(p.leftArm);
            p.rightPants.copyFrom(p.rightLeg);
            p.leftPants.copyFrom(p.leftLeg);
        }
    }

    private static void bone(Clips.Clip clip, String name, ModelPart part, float t) {
        Clips.Bone bone = clip.bones().get(name);
        if (bone == null) return;
        if (bone.rotation() != null) {
            bone.rotation().sample(t, V);
            part.xRot += V[0] * Mth.DEG_TO_RAD;
            part.yRot -= V[1] * Mth.DEG_TO_RAD;
            part.zRot -= V[2] * Mth.DEG_TO_RAD;
        }
        if (bone.position() != null) {
            bone.position().sample(t, V);
            part.x -= V[0];
            part.y -= V[1];
            part.z += V[2];
        }
    }
}

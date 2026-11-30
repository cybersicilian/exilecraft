package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The Foundry Keeper: a hulking cast-iron caretaker with an open crucible for a chest, a furnace-grate face, heavy
 * riveted shoulders, long tong-handed arms and short legs. The torso pivots at the hip so it can tip forward to
 * pour and slump when it dies while the legs stay planted. About 2.6 blocks tall before the renderer's scale.
 * Geometry and texture from batch 05b; the crucible and eyes glow from {@code foundry_keeper_glow.png}.
 */
public class FoundryKeeperModel extends HierarchicalModel<FoundryKeeperEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileFrontier.id("foundry_keeper"), "main");

    private final ModelPart root;
    private final ModelPart head;

    public FoundryKeeperModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("torso").getChild("head");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(22, 0).addBox(-9, -22, 3, 18, 19, 3)
                .texOffs(0, 0).addBox(-9, -22, -5, 3, 19, 8)
                .texOffs(0, 0).addBox(6, -22, -5, 3, 19, 8)
                .texOffs(14, 58).addBox(-6, -10, -5, 12, 7, 3)
                .texOffs(0, 44).addBox(-9, -3, -5, 18, 3, 11), PartPose.offset(0, 13, 0));
        torso.addOrReplaceChild("chest", CubeListBuilder.create()
                .texOffs(0, 68).addBox(-7, 10, -4, 14, 1, 7)
                .texOffs(62, 58).addBox(-6, 2, 2, 12, 8, 1)
                .texOffs(66, 68).addBox(-9, -1, -6, 18, 2, 2)
                .texOffs(66, 68).addBox(-9, -1, 3, 18, 2, 2)
                .texOffs(44, 58).addBox(-9, -1, -4, 2, 2, 7)
                .texOffs(44, 58).addBox(7, -1, -4, 2, 2, 7), PartPose.offset(0, -22, 0));
        torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(32, 27).addBox(-5, -8, -4, 10, 8, 8)
                .texOffs(48, 68).addBox(-4, -6, -5, 8, 5, 1)
                .texOffs(106, 68).addBox(-3, -5, -6, 2, 1, 1)
                .texOffs(106, 68).addBox(1, -5, -6, 2, 1, 1)
                .texOffs(0, 76).addBox(-4, -3, -6, 8, 1, 1)
                .texOffs(0, 76).addBox(-4, -1, -6, 8, 1, 1)
                .texOffs(42, 68).addBox(-1, -6, -6, 2, 5, 1), PartPose.offset(0, -22, 0));
        arm(torso, "left", 1);
        arm(torso, "right", -1);
        for (int side : new int[] {1, -1}) {
            root.addOrReplaceChild(side > 0 ? "left_leg" : "right_leg", CubeListBuilder.create()
                    .texOffs(0, 27).addBox(-4, 0, -4, 8, 9, 8)
                    .texOffs(68, 27).addBox(-4, 7, -6, 8, 4, 10), PartPose.offset(5 * side, 13, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Shoulder and upper arm, forearm with a heavy cuff, and a two-pronged tong hand; {@code side} 1 is left. */
    private static void arm(PartDefinition torso, String name, int side) {
        float shoulderX = side > 0 ? 0 : -8;
        PartDefinition arm = torso.addOrReplaceChild(name + "_arm", CubeListBuilder.create()
                .texOffs(92, 0).addBox(shoulderX, -2, -5, 8, 7, 10)
                .texOffs(64, 0).addBox(shoulderX + 1, 5, -4, 6, 9, 8), PartPose.offset(9 * side, -20, 0));
        PartDefinition forearm = arm.addOrReplaceChild(name + "_forearm", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-3, 0, -4, 6, 9, 8)
                .texOffs(58, 44).addBox(-4, 6, -5, 8, 3, 10), PartPose.offset(4 * side, 14, 0));
        // Hand at 8 (not 9) below the forearm, so the tongs hang just clear of the floor.
        forearm.addOrReplaceChild(name + "_hand", CubeListBuilder.create()
                .texOffs(94, 44).addBox(-4, 0, -4, 8, 3, 8)
                .texOffs(0, 58).addBox(-4, 3, -4, 3, 6, 4)
                .texOffs(0, 58).addBox(1, 3, -4, 3, 6, 4), PartPose.offset(0, 8, 0));
    }

    @Override
    public void setupAnim(FoundryKeeperEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        if (!entity.deathAnimation.isStarted()) {
            animateWalk(FoundryKeeperAnimations.WALK, limbSwing, limbSwingAmount, 2.0F, 2.5F);
        }
        animate(entity.idleAnimation, FoundryKeeperAnimations.IDLE, ageInTicks);
        animate(entity.slamAnimation, FoundryKeeperAnimations.SLAM, ageInTicks);
        animate(entity.pourAnimation, FoundryKeeperAnimations.POUR, ageInTicks);
        animate(entity.throwAnimation, FoundryKeeperAnimations.THROW, ageInTicks);
        animate(entity.deathAnimation, FoundryKeeperAnimations.DEATH, ageInTicks);
    }

    @Override
    public ModelPart root() {
        return root;
    }
}

package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.CaretakerEntity;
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
 * The Caretaker: a stooped boiler on two odd legs. A copper barrel gone green, strapped in brass, with a cold grate in
 * its belly, a cracked gauge, a water tank and a leaning chimney on its back; a diver's helmet of a head with one lens
 * left and a jaw hanging loose; a long left arm ending in a claw, a right arm torn off at the elbow with a cable
 * hanging from it, and a pipe for a right foot. About 1.9 blocks tall. The texture is drawn box by box to match these
 * offsets by {@code tools/textures/caretaker.py}; change both together.
 */
public class CaretakerModel extends HierarchicalModel<CaretakerEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileFrontier.id("caretaker"), "main");
    /**
     * Ground covered by one loop of its limp: the good leg's 58° swing on a 10 px leg sweeps about 0.55 blocks a step,
     * the peg's 38° about 0.3. A pace set for a brisk mob played the loop once every 2.5 blocks, so its feet slid. At
     * its shuffle this plays one loop about every 1.6 seconds.
     */
    private static final float STRIDE = 0.85F;
    /**
     * Its shuffle, in blocks a tick: speed 0.2 × 0.55, squared by a mob's travel, over ground drag (0.454): about 0.026,
     * half a block a second. At this pace the walk plays its whole swing, not the third it did.
     */
    private static final float SHUFFLE_SPEED = 0.026F;
    private static final float WALK_PACE = Keys.pace(1.0F, STRIDE);
    private static final float WALK_SCALE = Keys.fullSwingAt(SHUFFLE_SPEED);

    private final ModelPart root;
    private final ModelPart head;

    public CaretakerModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("torso").getChild("head");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hip", CubeListBuilder.create()
                .texOffs(64, 22).addBox(-5, -1, -3, 10, 2, 6), PartPose.offset(0, 14, 0));
        PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5, -12, -4, 10, 12, 8)
                .texOffs(64, 0).addBox(-5.5F, -9, -4.5F, 11, 2, 9)
                .texOffs(36, 0).addBox(-3, -6, -5, 6, 5, 1)
                .texOffs(36, 6).addBox(1, -11.5F, -5, 3, 3, 1)
                .texOffs(80, 33).addBox(-4, -10, 4, 7, 8, 3)
                .texOffs(102, 33).addBox(-6, -11, 1, 1, 9, 2), PartPose.offsetAndRotation(0, 13, 0, 0.22F, 0, 0));
        torso.addOrReplaceChild("stack", CubeListBuilder.create()
                .texOffs(52, 0).addBox(-1.5F, -8, -1.5F, 3, 9, 3)
                .texOffs(36, 10).addBox(-2, -9, -2, 4, 2, 4), PartPose.offsetAndRotation(-3, -11, 3, -0.2F, 0, -0.18F));
        PartDefinition head = torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(52, 12).addBox(-1.5F, -2, -1.5F, 3, 3, 3)
                .texOffs(0, 20).addBox(-4, -8, -4, 8, 6, 7)
                .texOffs(30, 20).addBox(-3, -10, -3, 6, 2, 5)
                .texOffs(30, 27).addBox(0.5F, -6.5F, -5, 3, 3, 1),
                PartPose.offsetAndRotation(0.5F, -12, -1.5F, -0.1F, 0, 0.12F));
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(38, 27).addBox(-3, 0, -3.5F, 6, 2, 3), PartPose.offsetAndRotation(0, -2, 0, 0.25F, 0, 0.14F));
        PartDefinition leftArm = torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(64, 12).addBox(0, -2, -2, 4, 4, 4)
                .texOffs(80, 12).addBox(1, 2, -1, 2, 7, 2), PartPose.offsetAndRotation(5, -9, 0, -0.3F, 0, -0.06F));
        leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(88, 12).addBox(-1.5F, 0, -1.5F, 3, 6, 3)
                .texOffs(100, 12).addBox(-1.5F, 6, -1, 1, 4, 2)
                .texOffs(100, 12).addBox(0.5F, 6, -1, 1, 4, 2), PartPose.offsetAndRotation(2, 8.5F, 0, -0.25F, 0, 0));
        PartDefinition rightArm = torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 12).addBox(-4, -2, -2, 4, 4, 4)
                .texOffs(106, 12).addBox(-3, 2, -1, 2, 4, 2), PartPose.offsetAndRotation(-5, -9, 0, -0.1F, 0, 0.12F));
        rightArm.addOrReplaceChild("cable", CubeListBuilder.create()
                .texOffs(114, 12).addBox(-0.5F, 0, -0.5F, 1, 6, 1), PartPose.offset(-2, 5.5F, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 33).addBox(-2, 0, -2, 4, 8, 4)
                .texOffs(16, 33).addBox(-2.5F, 7, -4.5F, 5, 3, 7), PartPose.offset(2.75F, 14, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(44, 33).addBox(-2, 0, -2, 4, 4, 4)
                .texOffs(60, 33).addBox(-1, 4, -1, 2, 5, 2)
                .texOffs(68, 33).addBox(-1.5F, 9, -1.5F, 3, 1, 3), PartPose.offset(-2.75F, 14, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(CaretakerEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.8F;
        head.xRot += headPitch * Mth.DEG_TO_RAD * 0.6F;
        animateWalk(CaretakerAnimations.WALK, limbSwing, limbSwingAmount, WALK_PACE, WALK_SCALE);
        animate(entity.idleAnimation, CaretakerAnimations.IDLE, ageInTicks);
    }

    @Override
    public ModelPart root() {
        return root;
    }
}

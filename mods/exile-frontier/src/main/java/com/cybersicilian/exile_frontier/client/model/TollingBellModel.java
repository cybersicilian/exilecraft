package com.cybersicilian.exile_frontier.client.model;

import static com.cybersicilian.exile_frontier.client.model.Keys.pos;
import static com.cybersicilian.exile_frontier.client.model.Keys.position;
import static com.cybersicilian.exile_frontier.client.model.Keys.rot;
import static com.cybersicilian.exile_frontier.client.model.Keys.rotation;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingBellEntity;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;

/**
 * A bell broken off the Tolling Ring: crown, shoulder, waist and flared lip, the clapper, and the snapped stub of
 * its yoke. It wobbles as it flies and lunges when it rings into you. Geometry and texture from batch 05b.
 */
public class TollingBellModel extends HierarchicalModel<TollingBellEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileFrontier.id("tolling_bell"), "main");

    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(2.4F).looping()
            .addAnimation("bell", rotation(rot(0, 0, 0, -5), rot(1.2F, 0, 0, 5), rot(2.4F, 0, 0, -5)))
            .addAnimation("bell", position(pos(0, 0, 0, 0), pos(1.2F, 0, 1, 0), pos(2.4F, 0, 0, 0)))
            .build();
    /** Draws back, then rings forward into its target, over 0.6 s. */
    public static final AnimationDefinition LUNGE = AnimationDefinition.Builder.withLength(0.6F)
            .addAnimation("bell", rotation(rot(0, 0, 0, 0), rot(0.2F, -28, 0, 0), rot(0.4F, 18, 0, 0),
                    rot(0.6F, 0, 0, 0)))
            .addAnimation("bell", position(pos(0, 0, 0, 0), pos(0.2F, 0, 0, 2), pos(0.4F, 0, 0, -3),
                    pos(0.6F, 0, 0, 0)))
            .build();

    private final ModelPart root;

    public TollingBellModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        // Pivot 5 px above the feet: the clapper's tip touches the ground, the yoke stub reaches a block up.
        mesh.getRoot().addOrReplaceChild("bell", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2, -7, -2, 4, 2, 4)
                .texOffs(0, 12).addBox(-3, -5, -3, 6, 3, 6)
                .texOffs(0, 28).addBox(-4, -2, -4, 8, 4, 8)
                .texOffs(0, 49).addBox(-5, 2, -5, 10, 2, 2)
                .texOffs(0, 49).addBox(-5, 2, 3, 10, 2, 2)
                .texOffs(0, 57).addBox(-5, 2, -3, 2, 2, 6)
                .texOffs(0, 57).addBox(3, 2, -3, 2, 2, 6)
                .texOffs(0, 70).addBox(-1, 2, -1, 2, 3, 2)
                .texOffs(28, 70).addBox(-1, -10, -1, 2, 3, 2)
                .texOffs(40, 70).addBox(-1, -11, -1, 5, 1, 2), PartPose.offset(0, 19, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(TollingBellEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        animate(entity.idleAnimation, IDLE, ageInTicks);
        animate(entity.lungeAnimation, LUNGE, ageInTicks);
    }

    @Override
    public ModelPart root() {
        return root;
    }
}

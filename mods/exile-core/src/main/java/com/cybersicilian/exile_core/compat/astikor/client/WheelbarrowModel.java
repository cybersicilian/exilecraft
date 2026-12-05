package com.cybersicilian.exile_core.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.WheelbarrowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * A plank tray on two rails, one iron-tyred wheel under the nose and two legs at the back; the rails run on as the
 * handles. Model space as Astikor's carts: ground at y 0 (up is negative), the nose toward -z. The body turns about
 * the axle, so pushing lifts the handles and the legs come off the ground. UVs ({@link WheelbarrowClient} paints
 * them from the wood): tray at the top left, rails below it, hub, legs, rims and spokes in the right-hand column.
 */
public final class WheelbarrowModel extends EntityModel<WheelbarrowEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("exile_core", "wheelbarrow"), "main");
    /** Handles up while pushed, radians. */
    private static final float LIFT = 0.14F;
    private static final float AXLE_Y = -4.0F;
    private static final float AXLE_Z = -12.0F;
    private static final float RADIUS = 4.0F;

    private final ModelPart body;
    private final ModelPart wheel;

    public WheelbarrowModel(ModelPart root) {
        this.body = root.getChild("body");
        this.wheel = root.getChild("wheel");
    }

    /** The tray and frame, for placing the load. Coordinates under it are relative to the axle. */
    public ModelPart body() {
        return body;
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6, -2, 5, 12, 1, 14)                 // floor
                .texOffs(0, 15).addBox(-7, -7, 5, 1, 6, 14)                 // sides
                .texOffs(0, 15).mirror().addBox(6, -7, 5, 1, 6, 14).mirror(false)
                .texOffs(30, 15).addBox(-6, -7, 4, 12, 6, 1)                // front board
                .texOffs(30, 15).addBox(-6, -7, 19, 12, 6, 1)               // back board
                .texOffs(0, 36).addBox(-5, -1, 0, 1, 1, 26)                 // rails, running on as the handles
                .texOffs(0, 36).mirror().addBox(4, -1, 0, 1, 1, 26).mirror(false)
                .texOffs(56, 0).addBox(-5, 0, 16, 1, 4, 1)                  // legs
                .texOffs(56, 0).addBox(4, 0, 16, 1, 4, 1),
                PartPose.offset(0, AXLE_Y, AXLE_Z));
        PartDefinition wheel = root.addOrReplaceChild("wheel", CubeListBuilder.create()
                .texOffs(30, 22).addBox(-4, -1, -1, 8, 2, 2),               // axle and hub
                PartPose.offset(0, AXLE_Y, AXLE_Z));
        for (int i = 0; i < 8; i++) {
            wheel.addOrReplaceChild("rim_" + i, CubeListBuilder.create().texOffs(56, 8).addBox(-1, -1.5F, RADIUS - 1, 2, 3, 1),
                    PartPose.rotation(i * (float) Math.PI / 4.0F, 0, 0));
        }
        for (int i = 0; i < 4; i++) {
            wheel.addOrReplaceChild("spoke_" + i, CubeListBuilder.create().texOffs(56, 14).addBox(-0.5F, 1, -0.5F, 1, 2, 1),
                    PartPose.rotation(i * (float) Math.PI / 2.0F, 0, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(WheelbarrowEntity barrow, float delta, float unused, float unused2, float unused3, float pitch) {
        body.xRot = barrow.getPulling() != null ? LIFT : 0.0F;
        wheel.xRot = (float) (barrow.getWheelRotation(0) + barrow.getWheelRotationIncrement(0) * delta);
        float hit = barrow.getTimeSinceHit() - delta;
        wheel.zRot = hit > 0 ? (float) Math.toRadians(Math.sin(hit) * hit * Math.max(barrow.getDamageTaken() - delta, 0) * 0.5 / 40.0
                * -barrow.getForwardDirection()) : 0.0F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour) {
        body.render(pose, buffer, light, overlay, colour);
        wheel.render(pose, buffer, light, overlay, colour);
    }
}

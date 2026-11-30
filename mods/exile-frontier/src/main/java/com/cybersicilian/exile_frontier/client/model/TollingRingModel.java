package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.TollingRingBells;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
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
 * The Tolling Ring: eight cracked bronze bells hung on yokes from a riveted octagonal hoop, four spokes to a
 * Resonance-lit hub. About 4 blocks across. The hoop turns slowly; bells sway in a ripple, swing together for a
 * toll, and drop away when they break off ({@link TollingRingEntity#bellShown}). Geometry and texture from the art
 * workspace's batch 05b.
 */
public class TollingRingModel extends HierarchicalModel<TollingRingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ExileFrontier.id("tolling_ring"), "main");
    private static final float BELL_RADIUS = 28.0F;
    private static final float HOOP_RADIUS = 26.0F;
    private static final float HOOP_HEIGHT = -3.0F;

    private final ModelPart root;
    private final ModelPart ring;
    private final ModelPart[] bells = new ModelPart[TollingRingBells.COUNT];

    public TollingRingModel(ModelPart root) {
        this.root = root;
        this.ring = root.getChild("ring");
        for (int i = 0; i < bells.length; i++) {
            bells[i] = ring.getChild(bellName(i));
        }
    }

    public static String bellName(int index) {
        return "bell_" + index;
    }

    /** One bell: yoke, crown, shoulder, waist, a flared lip in four bars, and the clapper below. */
    private static CubeListBuilder bell() {
        return CubeListBuilder.create()
                .texOffs(0, 13).addBox(-3, -4, -1, 2, 4, 2)
                .texOffs(0, 13).addBox(1, -4, -1, 2, 4, 2)
                .texOffs(9, 13).addBox(-3, -5, -1, 6, 2, 2)
                .texOffs(0, 0).addBox(-2, 0, -2, 4, 2, 4)
                .texOffs(17, 0).addBox(-3, 2, -3, 6, 3, 6)
                .texOffs(42, 0).addBox(-4, 5, -4, 8, 4, 8)
                .texOffs(75, 0).addBox(-5, 9, -5, 10, 2, 2)
                .texOffs(75, 0).addBox(-5, 9, 3, 10, 2, 2)
                .texOffs(100, 0).addBox(-5, 9, -3, 2, 2, 6)
                .texOffs(100, 0).addBox(3, 9, -3, 2, 2, 6)
                .texOffs(117, 0).addBox(-1, 9, -1, 2, 3, 2);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        // The ring's lowest point (the clappers) sits at the feet; the hoop is about a block up.
        PartDefinition ring = mesh.getRoot().addOrReplaceChild("ring", CubeListBuilder.create(),
                PartPose.offset(0, 12, 0));
        float step = Mth.TWO_PI / TollingRingBells.COUNT;
        float side = 2.0F * HOOP_RADIUS * Mth.sin(step / 2.0F) + 2.0F;
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            float at = i * step;
            ring.addOrReplaceChild(bellName(i), bell(),
                    PartPose.offset(BELL_RADIUS * Mth.cos(at), 0, BELL_RADIUS * Mth.sin(at)));
            float mid = at + step / 2.0F;
            ring.addOrReplaceChild("hoop_" + i,
                    CubeListBuilder.create().texOffs(26, 13).addBox(-side / 2.0F, -1.5F, -1.5F, side, 3, 3),
                    PartPose.offsetAndRotation(HOOP_RADIUS * Mth.cos(mid), HOOP_HEIGHT, HOOP_RADIUS * Mth.sin(mid),
                            0, -mid - Mth.HALF_PI, 0));
        }
        for (int i = 0; i < 4; i++) {
            ring.addOrReplaceChild("spoke_" + i, CubeListBuilder.create().texOffs(77, 13).addBox(3, -1, -1, 22, 2, 2),
                    PartPose.offsetAndRotation(0, HOOP_HEIGHT, 0, 0, i * Mth.HALF_PI, 0));
        }
        ring.addOrReplaceChild("hub", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-3, -2, -3, 6, 4, 6)
                .texOffs(25, 20).addBox(-4, -3, -4, 2, 2, 2)
                .texOffs(25, 20).addBox(2, -3, -4, 2, 2, 2)
                .texOffs(25, 20).addBox(-4, -3, 2, 2, 2, 2)
                .texOffs(25, 20).addBox(2, -3, 2, 2, 2, 2), PartPose.offset(0, HOOP_HEIGHT, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(TollingRingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
            float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        animate(entity.idleAnimation, TollingRingAnimations.IDLE, ageInTicks);
        animate(entity.tollAnimation, TollingRingAnimations.TOLL, ageInTicks);
        animate(entity.breakAnimation, TollingRingAnimations.breakOff(entity.phase()), ageInTicks);
        ring.yRot = ageInTicks * 0.02F;
        for (int i = 0; i < bells.length; i++) {
            bells[i].visible = entity.bellShown(i);
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }
}

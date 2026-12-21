package com.cybersicilian.exile_tinkers.artefact.summon.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** Cuboid silhouettes use the same 64x64 texture layout as the companion texture generator. */
final class SummonModel<T extends Mob> extends HierarchicalModel<T> {
    static final ModelLayerLocation DRAGON = new ModelLayerLocation(ExileTinkers.id("wyrmling"), "main");
    static final ModelLayerLocation SERPENT = new ModelLayerLocation(ExileTinkers.id("bead_serpent"), "main");
    private final ModelPart root;
    private final boolean dragon;

    SummonModel(ModelPart root, boolean dragon) {
        this.root = root;
        this.dragon = dragon;
    }

    static LayerDefinition dragon() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -5, 6, 6, 10), PartPose.offset(0, 18, 0));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 16).addBox(-2.5F, -2, -5, 5, 4, 5)
                .texOffs(20, 16).addBox(-1.5F, 0, -8, 3, 2, 3)
                .texOffs(32, 16).addBox(-2, -4, -1, 1, 2, 2).addBox(1, -4, -1, 1, 2, 2), PartPose.offset(0, 17, -5));
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 26).addBox(-1.5F, -1.5F, 0, 3, 3, 9)
                .texOffs(24, 26).addBox(-2, -2, 7, 4, 1, 3), PartPose.offset(0, 18, 5));
        root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 38).addBox(0, -0.5F, -3, 10, 1, 7), PartPose.offset(3, 17, 0));
        root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 38).mirror().addBox(-10, -0.5F, -3, 10, 1, 7), PartPose.offset(-3, 17, 0));
        root.addOrReplaceChild("feet", CubeListBuilder.create().texOffs(38, 0).addBox(-3, 0, -3, 2, 3, 2)
                .addBox(1, 0, -3, 2, 3, 2).addBox(-3, 0, 2, 2, 3, 2).addBox(1, 0, 2, 2, 3, 2), PartPose.offset(0, 20, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    static LayerDefinition serpent() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int i = 0; i < 6; i++) {
            float size = i == 0 ? 4 : Math.max(2, 4 - i * 0.35F);
            root.addOrReplaceChild("bead" + i, CubeListBuilder.create().texOffs(i == 0 ? 0 : 16, 0)
                    .addBox(-size / 2, -size / 2, -size / 2, size, size, size),
                    PartPose.offset(0, 21.5F, -5 + i * 2));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        if (dragon) {
            float flap = Mth.cos(age * 0.35F) * 0.45F;
            root.getChild("left_wing").zRot = flap;
            root.getChild("right_wing").zRot = -flap;
            root.getChild("tail").yRot = Mth.sin(age * 0.15F) * 0.18F;
            root.getChild("head").xRot = pitch * Mth.DEG_TO_RAD * 0.5F;
        } else {
            for (int i = 0; i < 6; i++) root.getChild("bead" + i).x = Mth.sin(age * 0.25F - i * 0.7F) * i * 0.25F;
        }
    }

    @Override public ModelPart root() { return root; }
}

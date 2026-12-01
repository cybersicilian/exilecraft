package net.saksolm.monsterexpansion.item.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public class RimescourgeModel<T extends Entity> extends EntityModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "rimescourgemodel"), "main");
   private final ModelPart bb_main;

   public RimescourgeModel(ModelPart root) {
      this.bb_main = root.getChild("bb_main");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition bb_main = partdefinition.addOrReplaceChild(
         "bb_main",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-2.0F, -72.0F, -2.0F, 4.0F, 51.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(17, 24)
            .addBox(-2.0F, -18.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 31)
            .addBox(-2.0F, -16.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 24)
            .addBox(-2.0F, -14.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 31)
            .addBox(-2.0F, -12.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 24)
            .addBox(-2.0F, -10.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 31)
            .addBox(-2.0F, -8.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 24)
            .addBox(-2.0F, -6.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(17, 31)
            .addBox(-2.0F, -4.1F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .texOffs(55, 36)
            .addBox(-6.0F, -58.0F, -6.0F, 12.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(80, 0)
            .addBox(-6.0F, -68.0F, -6.0F, 12.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(60, 0)
            .addBox(-10.1005F, -69.0F, 6.1005F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 9)
            .addBox(-10.1005F, -64.0F, 6.1005F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 18)
            .addBox(-10.1005F, -59.0F, 6.1005F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(17, 0)
            .addBox(-3.0F, -51.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(17, 0)
            .addBox(-3.0F, -21.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(0, 56)
            .addBox(-2.0F, -20.25F, -2.0F, 4.0F, 20.0F, 4.0F, new CubeDeformation(-0.25F))
            .texOffs(17, 0)
            .addBox(-3.0F, -1.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      PartDefinition cube_r1 = bb_main.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(17, 14).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(2.4F, -45.0F, 0.0F, 2.3562F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r2 = bb_main.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(17, 19).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(2.4F, -40.0F, 0.0F, 2.3562F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r3 = bb_main.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(17, 9).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(0.0F, -49.0F, 2.4F, 0.0F, 1.5708F, 0.7854F)
      );
      PartDefinition cube_r4 = bb_main.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(17, 9).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(2.4F, -49.0F, 0.0F, 2.3562F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r5 = bb_main.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(17, 9).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(-2.4F, -49.0F, 0.0F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition cube_r6 = bb_main.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(17, 9).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(0.0F, -49.0F, -2.4F, 0.0F, -1.5708F, -0.7854F)
      );
      PartDefinition cube_r7 = bb_main.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(17, 19).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(0.0F, -40.0F, 2.4F, 0.0F, 1.5708F, 0.7854F)
      );
      PartDefinition cube_r8 = bb_main.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(17, 19).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(-2.4F, -40.0F, 0.0F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition cube_r9 = bb_main.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(17, 19).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)),
         PartPose.offsetAndRotation(0.0F, -40.0F, -2.4F, 0.0F, -1.5708F, -0.7854F)
      );
      PartDefinition cube_r10 = bb_main.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(43, 9)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(92, 15)
            .addBox(-1.0F, 3.0F, -8.0F, 2.0F, 16.0F, 16.0F, new CubeDeformation(0.0F))
            .texOffs(26, 9)
            .addBox(-2.0F, 23.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -73.0F, 0.0F, 0.0F, -0.7854F, 0.0F)
      );
      PartDefinition cube_r11 = bb_main.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(43, 0).addBox(-2.1F, -2.1F, -1.9F, 4.0F, 4.0F, 4.0F, new CubeDeformation(-0.1F)),
         PartPose.offsetAndRotation(0.0F, -73.5F, 0.0F, 0.0F, 0.0F, 0.7854F)
      );
      PartDefinition cube_r12 = bb_main.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create()
            .texOffs(60, 18)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 9)
            .addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 0)
            .addBox(-2.0F, -7.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.1005F, -62.0F, -8.1008F, 0.0F, -1.5708F, 0.0F)
      );
      PartDefinition cube_r13 = bb_main.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create()
            .texOffs(60, 18)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 9)
            .addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 0)
            .addBox(-2.0F, -7.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.1008F, -62.0F, 8.1005F, 0.0F, 1.5708F, 0.0F)
      );
      PartDefinition cube_r14 = bb_main.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create()
            .texOffs(60, 0)
            .addBox(-2.0F, -7.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 9)
            .addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(60, 18)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.1008F, -62.0F, -8.1008F, 0.0F, 3.1416F, 0.0F)
      );
      PartDefinition cube_r15 = bb_main.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(43, 16).addBox(-2.0F, -8.0F, -2.0F, 4.0F, 16.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.0711F, -62.0F, -7.0711F, 0.0F, -2.3562F, 0.0F)
      );
      PartDefinition cube_r16 = bb_main.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(43, 16).addBox(-2.0F, -8.0F, -2.0F, 4.0F, 16.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.0711F, -62.0F, 7.0711F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r17 = bb_main.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create().texOffs(43, 16).addBox(-2.0F, -8.0F, -2.0F, 4.0F, 16.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.0711F, -62.0F, -7.0711F, 0.0F, -0.7854F, 0.0F)
      );
      PartDefinition cube_r18 = bb_main.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(43, 16).addBox(-2.0F, -8.0F, -2.0F, 4.0F, 16.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.0711F, -62.0F, 7.0711F, 0.0F, 2.3562F, 0.0F)
      );
      PartDefinition cube_r19 = bb_main.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create().texOffs(92, 15).addBox(-1.0F, -8.0F, -8.0F, 2.0F, 16.0F, 16.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -62.0F, 0.0F, 0.0F, 0.7854F, 0.0F)
      );
      PartDefinition cube_r20 = bb_main.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create().texOffs(17, 14).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.4F, -45.0F, 0.0F, -0.7854F, 0.0F, 0.0F)
      );
      PartDefinition cube_r21 = bb_main.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create().texOffs(17, 14).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -45.0F, -2.4F, 0.0F, -1.5708F, -0.7854F)
      );
      PartDefinition cube_r22 = bb_main.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create().texOffs(17, 14).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -45.0F, 2.4F, 0.0F, 1.5708F, 0.7854F)
      );
      PartDefinition cube_r23 = bb_main.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create().texOffs(17, 38).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, 2.5261F, -0.5236F, 0.9553F)
      );
      return LayerDefinition.create(meshdefinition, 128, 128);
   }

   public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.bb_main.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}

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

public class DuskrendModel<T extends Entity> extends EntityModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "duskrendmodel"), "main");
   private final ModelPart bb_main;

   public DuskrendModel(ModelPart root) {
      this.bb_main = root.getChild("bb_main");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition bb_main = partdefinition.addOrReplaceChild("bb_main", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
      PartDefinition cube_r1 = bb_main.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(0, 2).addBox(0.0F, -17.5153F, 0.0132F, 0.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, -3.098F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r2 = bb_main.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(24, 25)
            .mirror()
            .addBox(-15.5757F, 10.1942F, -1.977F, 3.0F, 2.0F, 2.0F, new CubeDeformation(-0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 3.1416F, 0.0F, -2.3126F)
      );
      PartDefinition cube_r3 = bb_main.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(51, 5)
            .mirror()
            .addBox(-2.9996F, 2.635F, 9.1421F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 2.2611F, -0.2048F, -3.0659F)
      );
      PartDefinition cube_r4 = bb_main.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create()
            .texOffs(51, 0)
            .mirror()
            .addBox(-0.1231F, 5.4228F, 4.904F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, -0.0337F, -0.1932F, -0.102F)
      );
      PartDefinition cube_r5 = bb_main.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create()
            .texOffs(34, 0)
            .addBox(-1.5F, 6.8531F, -2.9075F, 3.0F, 1.0F, 10.0F, new CubeDeformation(0.0F))
            .texOffs(20, 19)
            .addBox(-1.5F, 9.8531F, 0.6925F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(24, 0)
            .addBox(-0.5F, -2.1469F, 4.2925F, 1.0F, 9.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 22)
            .addBox(0.0F, -2.1469F, -1.9075F, 0.0F, 9.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(20, 14)
            .addBox(-1.5F, 7.8531F, 0.6925F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(33, 14)
            .addBox(-1.0F, 7.8531F, 1.0925F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 2.7925F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r6 = bb_main.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(42, 12).mirror().addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(0.0F, -16.2071F, 1.954F, 2.3562F, 0.7854F, -3.1416F)
      );
      PartDefinition cube_r7 = bb_main.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create()
            .texOffs(33, 20)
            .mirror()
            .addBox(-1.0F, 12.4147F, -6.1066F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(20, 19)
            .mirror()
            .addBox(-1.5F, 13.2147F, -6.7066F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, -2.8798F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r8 = bb_main.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create()
            .texOffs(20, 19)
            .mirror()
            .addBox(-1.5F, 12.0722F, -3.2853F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(33, 14)
            .mirror()
            .addBox(-1.0F, 10.5722F, -2.6853F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 3.1416F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r9 = bb_main.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(17, 0)
            .mirror()
            .addBox(-0.5F, -9.7774F, 4.6128F, 1.0F, 9.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 3.0107F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r10 = bb_main.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create()
            .texOffs(32, 27)
            .mirror()
            .addBox(-1.0F, 9.4739F, -16.2358F, 2.0F, 2.0F, 3.0F, new CubeDeformation(-0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, -2.3126F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r11 = bb_main.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(0, -8).addBox(0.0F, -4.5F, -4.0F, 0.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -56.661F, -0.9667F, -2.7925F, -2.0E-4F, 3.1416F)
      );
      PartDefinition cube_r12 = bb_main.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(0, 12).addBox(0.0F, -9.7774F, -1.5872F, 0.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 3.0107F, -2.0E-4F, 3.1416F)
      );
      PartDefinition cube_r13 = bb_main.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(21, 2).addBox(-5.1802F, 4.7044F, -2.9075F, 1.0F, 1.0F, 10.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 2.8897F, 0.2443F, -2.3873F)
      );
      PartDefinition cube_r14 = bb_main.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(51, 0).addBox(-1.8769F, 5.4228F, 4.904F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, -0.0337F, 0.1932F, 0.102F)
      );
      PartDefinition cube_r15 = bb_main.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(51, 5).addBox(0.9996F, 2.635F, 9.1421F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 2.2611F, 0.2048F, 3.0659F)
      );
      PartDefinition cube_r16 = bb_main.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(21, 2).addBox(4.1802F, 4.7044F, -2.9075F, 1.0F, 1.0F, 10.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 2.8897F, -0.2443F, 2.3873F)
      );
      PartDefinition cube_r17 = bb_main.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create().texOffs(32, 27).addBox(-1.0F, -1.0F, -2.0F, 2.0F, 2.0F, 3.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, -18.3806F, 1.0356F, 0.829F, 0.0F, 0.0F)
      );
      PartDefinition cube_r18 = bb_main.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(24, 25).addBox(12.5757F, 10.1942F, -1.977F, 3.0F, 2.0F, 2.0F, new CubeDeformation(-0.01F)),
         PartPose.offsetAndRotation(0.0F, -35.9524F, 0.977F, 3.1416F, 0.0F, 2.3126F)
      );
      return LayerDefinition.create(meshdefinition, 64, 64);
   }

   public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.bb_main.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}

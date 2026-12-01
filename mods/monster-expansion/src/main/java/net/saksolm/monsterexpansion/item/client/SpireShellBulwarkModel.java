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

public class SpireShellBulwarkModel<T extends Entity> extends EntityModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "spireshellbulwarkmodel"), "main");
   private final ModelPart bb_main;

   public SpireShellBulwarkModel(ModelPart root) {
      this.bb_main = root.getChild("bb_main");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition bb_main = partdefinition.addOrReplaceChild(
         "bb_main",
         CubeListBuilder.create()
            .texOffs(108, 122)
            .addBox(4.9F, -43.0F, -13.0F, 5.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 122)
            .addBox(4.9F, -43.0F, 2.0F, 5.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 122)
            .addBox(4.9F, -46.0F, -5.5F, 5.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 110)
            .addBox(4.8F, -38.0F, -5.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 110)
            .addBox(4.8F, -35.25F, 1.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 110)
            .addBox(4.8F, -35.25F, -12.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(106, 36)
            .addBox(-4.0F, -32.5F, -5.5F, 6.0F, 6.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(0, 0)
            .addBox(2.0F, -48.0F, -14.0F, 3.0F, 37.0F, 20.0F, new CubeDeformation(0.0F))
            .texOffs(57, 77)
            .addBox(1.0F, -50.0F, -14.0F, 5.0F, 3.0F, 20.0F, new CubeDeformation(0.0F))
            .texOffs(57, 101)
            .addBox(1.0F, -12.0F, -14.0F, 5.0F, 3.0F, 20.0F, new CubeDeformation(0.0F))
            .texOffs(104, 46)
            .addBox(1.4F, -45.0F, -14.5F, 1.0F, 3.0F, 21.0F, new CubeDeformation(0.0F))
            .texOffs(47, 46)
            .addBox(1.4F, -37.0F, -17.5F, 1.0F, 3.0F, 27.0F, new CubeDeformation(0.0F))
            .texOffs(0, 77)
            .addBox(1.4F, -25.0F, -17.5F, 1.0F, 3.0F, 27.0F, new CubeDeformation(0.0F))
            .texOffs(106, 0)
            .addBox(1.4F, -17.0F, -14.5F, 1.0F, 3.0F, 21.0F, new CubeDeformation(0.0F))
            .texOffs(47, 0)
            .addBox(2.0F, -39.0F, -17.0F, 3.0F, 19.0F, 26.0F, new CubeDeformation(0.0F))
            .texOffs(43, 108)
            .addBox(4.8F, -30.4F, -5.5F, 3.0F, 2.0F, 3.0F, new CubeDeformation(-0.01F)),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      PartDefinition cube_r1 = bb_main.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(0, 58).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -49.0F, -13.5F, -2.1863F, -0.5236F, 2.5261F)
      );
      PartDefinition cube_r2 = bb_main.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(0, 58).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -10.0F, -13.5F, 2.5261F, -0.5236F, -0.6155F)
      );
      PartDefinition cube_r3 = bb_main.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(0, 58).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -10.0F, 5.5F, -0.9553F, 0.5236F, -0.6155F)
      );
      PartDefinition cube_r4 = bb_main.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(0, 58).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -49.0F, 5.5F, 0.9553F, 0.5236F, 0.6155F)
      );
      PartDefinition cube_r5 = bb_main.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create()
            .texOffs(108, 122)
            .addBox(-2.4091F, 2.7136F, -9.0F, 5.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 122)
            .addBox(-2.4091F, 2.7136F, 6.0F, 5.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 122)
            .addBox(-2.4091F, -0.2864F, -1.5F, 5.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 110)
            .addBox(-2.5091F, 7.7136F, -1.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(7.3091F, -13.2886F, -4.0F, 3.1416F, 0.0F, 0.0F)
      );
      PartDefinition cube_r6 = bb_main.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create()
            .texOffs(108, 104)
            .addBox(-5.6964F, 3.4798F, -9.0F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 104)
            .addBox(-5.6964F, 3.4798F, 6.0F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 104)
            .addBox(-4.5483F, 0.7082F, -1.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.3091F, -13.2886F, -4.0F, 3.1416F, 0.0F, 0.3927F)
      );
      PartDefinition cube_r7 = bb_main.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create()
            .texOffs(108, 116)
            .addBox(-3.984F, 8.7141F, -1.5F, 6.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(43, 114)
            .addBox(-5.984F, 7.7141F, -1.5F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.3091F, -13.2886F, -4.0F, 3.1416F, 0.0F, 0.3054F)
      );
      PartDefinition cube_r8 = bb_main.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create()
            .texOffs(43, 114)
            .addBox(-6.8861F, 10.5753F, 5.5F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 116)
            .addBox(-4.8862F, 11.5753F, 5.5F, 6.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 116)
            .addBox(-4.8862F, 11.5753F, -8.5F, 6.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(43, 114)
            .addBox(-6.8861F, 10.5753F, -8.5F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(7.3091F, -13.0386F, -4.0F, 3.1416F, 0.0F, 0.3054F)
      );
      PartDefinition cube_r9 = bb_main.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(108, 110)
            .addBox(-2.5091F, 10.7136F, 5.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.01F))
            .texOffs(108, 110)
            .addBox(-2.5091F, 10.7136F, -8.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(7.3091F, -13.0386F, -4.0F, 3.1416F, 0.0F, 0.0F)
      );
      PartDefinition cube_r10 = bb_main.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(0, 69).addBox(-0.5F, -1.0F, -1.5F, 8.0F, 2.0F, 3.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(5.0F, -31.0F, -4.0F, 0.0F, 0.0F, 0.1745F)
      );
      PartDefinition cube_r11 = bb_main.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create()
            .texOffs(43, 114)
            .addBox(-0.5F, -2.0F, -1.5F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 116)
            .addBox(1.5F, -1.0F, -1.5F, 6.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 116)
            .addBox(1.5F, -1.0F, 12.5F, 6.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(43, 114)
            .addBox(-0.5F, -2.0F, 12.5F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(5.0F, -32.05F, -11.0F, 0.0F, 0.0F, -0.3054F)
      );
      PartDefinition cube_r12 = bb_main.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(108, 71).addBox(-1.5F, -1.5F, -9.0F, 3.0F, 3.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -50.0F, -4.0F, 0.0F, 0.0F, -0.7854F)
      );
      PartDefinition cube_r13 = bb_main.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(0, 108).addBox(-1.5F, -1.5F, -9.0F, 3.0F, 3.0F, 18.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(3.5F, -9.0F, -4.0F, 0.0F, 0.0F, 2.3562F)
      );
      PartDefinition cube_r14 = bb_main.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(0, 69).addBox(-4.0F, -1.0F, -1.5F, 8.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(8.4468F, -28.6078F, -4.0F, 3.1416F, 0.0F, -0.1745F)
      );
      PartDefinition cube_r15 = bb_main.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create()
            .texOffs(43, 114)
            .addBox(-0.5F, -2.0F, -1.5F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 116)
            .addBox(1.5F, -1.0F, -1.5F, 6.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(5.0F, -34.8F, -4.0F, 0.0F, 0.0F, -0.3054F)
      );
      PartDefinition cube_r16 = bb_main.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(108, 104).addBox(-1.3F, -1.1F, -1.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(5.0F, -42.8F, -4.0F, 0.0F, 0.0F, -0.3927F)
      );
      PartDefinition cube_r17 = bb_main.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(108, 104)
            .addBox(-1.3F, -1.1F, -1.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(108, 104)
            .addBox(-1.3F, -1.1F, -16.5F, 7.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(5.0F, -39.8F, 3.5F, 0.0F, 0.0F, -0.3927F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.bb_main.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}

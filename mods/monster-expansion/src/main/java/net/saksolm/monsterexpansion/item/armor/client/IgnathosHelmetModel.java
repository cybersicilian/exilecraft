package net.saksolm.monsterexpansion.item.armor.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class IgnathosHelmetModel<T extends LivingEntity> extends HumanoidModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "ignathos_helmet"), "main");

   public IgnathosHelmetModel(ModelPart root) {
      super(root);
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = meshdefinition.getRoot();
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition hat = root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition head_custom = head.addOrReplaceChild(
         "head_custom",
         CubeListBuilder.create().texOffs(35, 19).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.6F)),
         PartPose.ZERO
      );
      head_custom.addOrReplaceChild(
         "Head_r1",
         CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -1.0F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.5F, -9.0F, 0.6F, -0.2618F, 0.0F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "Head_r2",
         CubeListBuilder.create().texOffs(60, 41).addBox(-3.0F, -2.0F, 0.0F, 12.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.1F, -12.7F, 7.0F, 0.0F, -1.0472F, -1.5708F)
      );
      head_custom.addOrReplaceChild(
         "Head_r3",
         CubeListBuilder.create().texOffs(0, 58).addBox(-10.0F, -2.0F, 0.0F, 12.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.1F, 0.0F, 5.0F, -0.0476F, 0.9482F, -0.2255F)
      );
      head_custom.addOrReplaceChild(
         "Head_r4",
         CubeListBuilder.create().texOffs(60, 36).addBox(-10.0F, -2.0F, 0.0F, 12.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.1F, -4.0F, 5.0F, 0.0F, 0.9163F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "Head_r5",
         CubeListBuilder.create().texOffs(37, 13).addBox(-10.0F, -2.0F, 0.0F, 13.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.1F, -8.0F, 5.0F, 0.1131F, 0.9165F, 0.4223F)
      );
      head_custom.addOrReplaceChild(
         "Head_r6",
         CubeListBuilder.create().texOffs(60, 46).addBox(-8.0F, -2.0F, 0.0F, 11.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.1F, -12.0F, 7.0F, -0.4281F, 0.9898F, 0.6702F)
      );
      head_custom.addOrReplaceChild(
         "Head_r7",
         CubeListBuilder.create().texOffs(37, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -8.0F, -11.0F, -0.4597F, 0.4176F, 0.6863F)
      );
      head_custom.addOrReplaceChild(
         "Head_r8",
         CubeListBuilder.create().texOffs(0, 19).addBox(0.0F, -5.0F, -14.0F, 5.0F, 5.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.9F, -5.0F, 2.0F, 0.0F, -0.1745F, -0.0017F)
      );
      head_custom.addOrReplaceChild(
         "Head_r9",
         CubeListBuilder.create().texOffs(60, 46).mirror().addBox(-3.0F, -2.0F, 0.0F, 11.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(4.1F, -12.0F, 7.0F, -0.4281F, -0.9898F, -0.6702F)
      );
      head_custom.addOrReplaceChild(
         "Head_r10",
         CubeListBuilder.create().texOffs(37, 13).mirror().addBox(-3.0F, -2.0F, 0.0F, 13.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(5.1F, -8.0F, 5.0F, 0.1131F, -0.9165F, -0.4223F)
      );
      head_custom.addOrReplaceChild(
         "Head_r11",
         CubeListBuilder.create().texOffs(60, 36).mirror().addBox(-2.0F, -2.0F, 0.0F, 12.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(5.1F, -4.0F, 5.0F, 0.0F, -0.9163F, 0.0F)
      );
      head_custom.addOrReplaceChild(
         "Head_r12",
         CubeListBuilder.create().texOffs(0, 58).mirror().addBox(-2.0F, -2.0F, 0.0F, 12.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false),
         PartPose.offsetAndRotation(5.1F, 0.0F, 5.0F, -0.0476F, -0.9482F, 0.2255F)
      );
      head_custom.addOrReplaceChild(
         "Head_r13",
         CubeListBuilder.create()
            .texOffs(0, 19)
            .mirror()
            .addBox(-5.0F, -5.0F, -14.0F, 5.0F, 5.0F, 12.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.9F, -5.0F, 2.0F, 0.0F, 0.1745F, 0.0017F)
      );
      return LayerDefinition.create(meshdefinition, 128, 128);
   }

   public void copyFromDefault(HumanoidModel<?> defaultModel) {
      this.head.copyFrom(defaultModel.head);
      this.body.copyFrom(defaultModel.body);
      this.rightArm.copyFrom(defaultModel.rightArm);
      this.leftArm.copyFrom(defaultModel.leftArm);
      this.rightLeg.copyFrom(defaultModel.rightLeg);
      this.leftLeg.copyFrom(defaultModel.leftLeg);
   }
}

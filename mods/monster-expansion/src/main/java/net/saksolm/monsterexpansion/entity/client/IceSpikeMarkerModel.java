package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.entity.animations.IceSpikeMarkerModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.projectile.IceSpikeMarkerEntity;

public class IceSpikeMarkerModel<T extends IceSpikeMarkerEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "icespikemarkermodel"), "main");
   private final ModelPart IceSpike;
   private final ModelPart ground;
   private final ModelPart spike;

   public IceSpikeMarkerModel(ModelPart root) {
      this.IceSpike = root.getChild("IceSpike");
      this.ground = this.IceSpike.getChild("ground");
      this.spike = this.IceSpike.getChild("spike");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition IceSpike = partdefinition.addOrReplaceChild("IceSpike", CubeListBuilder.create(), PartPose.offset(1.0F, 24.0F, 0.0F));
      PartDefinition ground = IceSpike.addOrReplaceChild(
         "ground",
         CubeListBuilder.create().texOffs(0, 0).addBox(-21.0F, 0.0F, -20.0F, 40.0F, 0.0F, 40.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition spike = IceSpike.addOrReplaceChild(
         "spike",
         CubeListBuilder.create()
            .texOffs(13, 65)
            .addBox(-6.75F, -15.2882F, -7.8758F, 13.0F, 11.0F, 14.0F, new CubeDeformation(0.01F))
            .texOffs(13, 41)
            .addBox(-7.75F, -4.25F, -8.75F, 15.0F, 7.0F, 16.0F, new CubeDeformation(0.015F))
            .texOffs(68, 65)
            .addBox(-5.75F, -23.8263F, -7.0017F, 11.0F, 9.0F, 12.0F, new CubeDeformation(0.015F))
            .texOffs(76, 41)
            .addBox(-4.75F, -34.6145F, -6.1275F, 9.0F, 11.0F, 11.0F, new CubeDeformation(0.01F))
            .texOffs(81, 87)
            .addBox(-4.25F, -45.0763F, -5.2517F, 8.0F, 11.0F, 9.0F, new CubeDeformation(0.015F))
            .texOffs(28, 91)
            .addBox(-3.25F, -55.5382F, -4.3758F, 6.0F, 11.0F, 7.0F, new CubeDeformation(0.01F))
            .texOffs(81, 108)
            .addBox(-2.25F, -64.0F, -3.5F, 4.0F, 9.0F, 5.0F, new CubeDeformation(0.015F))
            .texOffs(100, 108)
            .addBox(-2.25F, -74.75F, -2.625F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.01F))
            .texOffs(37, 110)
            .addBox(-2.25F, -78.625F, -1.75F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.015F))
            .texOffs(50, 110)
            .addBox(-1.125F, -85.625F, -1.75F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offset(-0.725F, 0.124F, 0.7836F)
      );
      PartDefinition cube_r1 = spike.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(28, 110)
            .addBox(-0.249F, -10.75F, 0.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(0, 41)
            .addBox(-1.375F, 4.75F, 0.0F, 4.0F, 80.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.875F, -84.05F, -2.625F, -0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r2 = spike.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(55, 91)
            .addBox(-0.25F, -10.4F, -1.75F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(68, 87)
            .addBox(-1.375F, 4.75F, -1.75F, 4.0F, 46.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(13, 91)
            .addBox(-1.875F, 50.75F, -1.75F, 5.0F, 35.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.875F, -84.05F, 0.875F, 0.0873F, 0.0F, 0.0F)
      );
      return LayerDefinition.create(meshdefinition, 256, 256);
   }

   public void setupAnim(IceSpikeMarkerEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(entity.spawnAnimation, IceSpikeMarkerModelAnimations.spawn, ageInTicks, 1.0F);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.IceSpike.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.IceSpike;
   }
}

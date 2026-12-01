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
import net.saksolm.monsterexpansion.entity.animations.LeivekilthTailModelAnimations;
import net.saksolm.monsterexpansion.entity.custom.LeivekilthTailEntity;

public class LeivekilthTailModel<T extends LeivekilthTailEntity> extends HierarchicalModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "leivekilthtailmodel"), "main");
   private final ModelPart root;
   private final ModelPart tail5;
   private final ModelPart tail6;
   private final ModelPart tail6_anchor;
   private final ModelPart tail5_anchor;

   public LeivekilthTailModel(ModelPart root) {
      this.root = root.getChild("root");
      this.tail5 = this.root.getChild("tail5");
      this.tail6 = this.tail5.getChild("tail6");
      this.tail6_anchor = this.tail6.getChild("tail6_anchor");
      this.tail5_anchor = this.tail5.getChild("tail5_anchor");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, -52.25F, -66.0F));
      PartDefinition tail5 = root.addOrReplaceChild(
         "tail5",
         CubeListBuilder.create().texOffs(503, 241).addBox(-9.0F, -5.0092F, -48.575F, 18.0F, 10.0F, 42.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, 69.0F, 65.0F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition tail6 = tail5.addOrReplaceChild(
         "tail6",
         CubeListBuilder.create()
            .texOffs(472, 215)
            .addBox(-3.0F, -4.0F, 39.0F, 6.0F, 8.0F, 30.0F, new CubeDeformation(0.0F))
            .texOffs(446, 254)
            .addBox(-4.0F, -5.0F, -1.0F, 8.0F, 10.0F, 40.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -0.0092F, -5.575F, 0.0873F, 0.0F, 0.0F)
      );
      PartDefinition cube_r1 = tail6.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create().texOffs(783, 10).addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F)),
         PartPose.offsetAndRotation(-18.3432F, 6.9645F, 29.8688F, -2.0977F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r2 = tail6.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create().texOffs(792, 10).addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-19.3915F, 6.9219F, 29.0224F, -1.9232F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r3 = tail6.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create().texOffs(804, 44).addBox(-1.0F, -3.5F, -1.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-17.0045F, 6.3671F, 25.4857F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r4 = tail6.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create().texOffs(786, 29).addBox(-2.0F, -3.5F, -1.0F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-14.0646F, 5.5773F, 19.181F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r5 = tail6.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create().texOffs(772, 28).addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-8.4083F, 4.4879F, 12.688F, -2.0977F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r6 = tail6.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create().texOffs(801, 0).addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-12.7347F, 4.4907F, 10.6944F, -1.9232F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r7 = tail6.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create().texOffs(799, 28).addBox(-2.0F, -5.5F, -2.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F)),
         PartPose.offsetAndRotation(-11.7162F, 4.8105F, 13.8492F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r8 = tail6.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create().texOffs(785, 39).addBox(-2.0F, -5.5F, -2.5F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-7.3394F, 2.8399F, 4.4038F, -2.0104F, 0.1186F, 1.5152F)
      );
      PartDefinition cube_r9 = tail6.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create().texOffs(689, 38).addBox(-0.5F, -5.5F, -0.5F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.4581F, 9.6853F, 12.8581F, -1.9917F, 0.3681F, 1.4471F)
      );
      PartDefinition cube_r10 = tail6.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(694, 40).addBox(-0.5F, -3.5F, -1.5F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-7.1734F, 6.2981F, 5.1941F, -1.9917F, 0.3681F, 1.4471F)
      );
      PartDefinition cube_r11 = tail6.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(627, 40).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-10.7268F, 5.154F, 4.6559F, -2.2947F, 0.3197F, 1.5447F)
      );
      PartDefinition cube_r12 = tail6.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(636, 37).addBox(-0.5F, -8.5F, -0.5F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-20.238F, 8.8172F, 14.9695F, -2.2947F, 0.3197F, 1.5447F)
      );
      PartDefinition cube_r13 = tail6.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(743, 28).addBox(-0.5F, -12.0F, -1.5F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-14.7565F, 2.078F, 8.9371F, -2.3197F, 0.1731F, 1.5559F)
      );
      PartDefinition cube_r14 = tail6.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(752, 33).addBox(-0.5F, -10.5F, -0.5F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-30.0321F, 5.1447F, 25.1698F, -2.3197F, 0.1731F, 1.5559F)
      );
      PartDefinition cube_r15 = tail6.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create()
            .texOffs(681, 12)
            .mirror()
            .addBox(-0.5F, -6.5F, -0.5F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(6.6702F, 15.5197F, 17.2727F, -1.8345F, -0.5965F, -1.4396F)
      );
      PartDefinition cube_r16 = tail6.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create()
            .texOffs(672, 11)
            .mirror()
            .addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(4.3272F, 8.3724F, 7.289F, -1.8345F, -0.5965F, -1.4396F)
      );
      PartDefinition cube_r17 = tail6.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create()
            .texOffs(617, 32)
            .addBox(-7.0F, 0.001F, -1.0F, 14.0F, 5.0F, 24.0F, new CubeDeformation(0.01F))
            .texOffs(673, 11)
            .addBox(-5.0F, 1.0F, 23.0F, 10.0F, 4.0F, 22.0F, new CubeDeformation(0.01F))
            .texOffs(670, 41)
            .addBox(-2.0F, 1.0F, 68.0F, 4.0F, 4.0F, 10.0F, new CubeDeformation(0.01F))
            .texOffs(694, 45)
            .addBox(-1.0F, 2.0F, 78.0F, 2.0F, 2.0F, 11.0F, new CubeDeformation(0.01F))
            .texOffs(636, 4)
            .addBox(-3.0F, 1.0F, 45.0F, 6.0F, 4.0F, 23.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.1601F, 0.1F, 0.0F, -0.1309F, 0.0F, 0.0F)
      );
      PartDefinition cube_r18 = tail6.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(681, 12).addBox(-0.5F, -6.5F, -0.5F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-6.6702F, 15.5197F, 17.2727F, -1.8345F, 0.5965F, 1.4396F)
      );
      PartDefinition cube_r19 = tail6.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create().texOffs(672, 11).addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-4.3272F, 8.3724F, 7.289F, -1.8345F, 0.5965F, 1.4396F)
      );
      PartDefinition cube_r20 = tail6.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(801, 0)
            .mirror()
            .addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(12.7347F, 4.4907F, 10.6944F, -1.9232F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r21 = tail6.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(792, 10)
            .mirror()
            .addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(19.3915F, 6.9219F, 29.0224F, -1.9232F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r22 = tail6.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create()
            .texOffs(786, 29)
            .mirror()
            .addBox(-2.0F, -3.5F, -1.0F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(14.0646F, 5.5773F, 19.181F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r23 = tail6.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create()
            .texOffs(804, 44)
            .mirror()
            .addBox(-1.0F, -3.5F, -1.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(17.0045F, 6.3671F, 25.4857F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r24 = tail6.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(799, 28)
            .mirror()
            .addBox(-2.0F, -5.5F, -2.0F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .mirror(false),
         PartPose.offsetAndRotation(11.7162F, 4.8105F, 13.8492F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r25 = tail6.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create()
            .texOffs(785, 39)
            .mirror()
            .addBox(-2.0F, -5.5F, -2.5F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(7.3394F, 2.8399F, 4.4038F, -2.0104F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r26 = tail6.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create()
            .texOffs(772, 28)
            .mirror()
            .addBox(-2.0F, -12.5F, -1.0F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(8.4083F, 4.4879F, 12.688F, -2.0977F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r27 = tail6.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create()
            .texOffs(783, 10)
            .mirror()
            .addBox(-1.0F, -8.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F))
            .mirror(false),
         PartPose.offsetAndRotation(18.3432F, 6.9645F, 29.8688F, -2.0977F, -0.1186F, -1.5152F)
      );
      PartDefinition cube_r28 = tail6.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create()
            .texOffs(743, 28)
            .mirror()
            .addBox(-0.5F, -12.0F, -1.5F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(14.7565F, 2.078F, 8.9371F, -2.3197F, -0.1731F, -1.5559F)
      );
      PartDefinition cube_r29 = tail6.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create()
            .texOffs(636, 37)
            .mirror()
            .addBox(-0.5F, -8.5F, -0.5F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(20.238F, 8.8172F, 14.9695F, -2.2947F, -0.3197F, -1.5447F)
      );
      PartDefinition cube_r30 = tail6.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create()
            .texOffs(694, 40)
            .mirror()
            .addBox(-0.5F, -3.5F, -1.5F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(7.1734F, 6.2981F, 5.1941F, -1.9917F, -0.3681F, -1.4471F)
      );
      PartDefinition cube_r31 = tail6.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create()
            .texOffs(752, 33)
            .mirror()
            .addBox(-0.5F, -10.5F, -0.5F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(30.0321F, 5.1447F, 25.1698F, -2.3197F, -0.1731F, -1.5559F)
      );
      PartDefinition cube_r32 = tail6.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create()
            .texOffs(627, 40)
            .mirror()
            .addBox(-0.5F, -6.0F, -1.5F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.7268F, 5.154F, 4.6559F, -2.2947F, -0.3197F, -1.5447F)
      );
      PartDefinition cube_r33 = tail6.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create()
            .texOffs(689, 38)
            .mirror()
            .addBox(-0.5F, -5.5F, -0.5F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(10.4581F, 9.6853F, 12.8581F, -1.9917F, -0.3681F, -1.4471F)
      );
      PartDefinition cube_r34 = tail6.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create()
            .texOffs(716, 8)
            .mirror()
            .addBox(-0.5F, -10.5F, -1.5F, 1.0F, 21.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(-0.1528F, 9.0172F, 12.1219F, 1.5708F, -2.7489F, 1.5708F)
      );
      PartDefinition cube_r35 = tail6.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create()
            .texOffs(630, 12)
            .addBox(5.0F, 2.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(557, 7)
            .addBox(5.0F, 1.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(559, 32)
            .addBox(5.0F, 0.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.8399F, 0.1F, 0.0F, -0.1314F, -0.0865F, 0.0114F)
      );
      PartDefinition cube_r36 = tail6.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create()
            .texOffs(709, 47)
            .addBox(-7.0F, 2.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(683, 7)
            .addBox(-7.0F, 1.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(743, 32)
            .addBox(-7.0F, 0.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.1601F, 0.1F, 0.0F, -0.1314F, 0.0865F, -0.0114F)
      );
      PartDefinition cube_r37 = tail6.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create().texOffs(725, 10).addBox(-0.5F, -10.5F, -0.5F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-0.1524F, 17.0535F, 31.5234F, -1.5708F, 0.3927F, 1.5708F)
      );
      PartDefinition cube_r38 = tail6.addOrReplaceChild(
         "cube_r38",
         CubeListBuilder.create()
            .texOffs(681, 12)
            .addBox(-17.0949F, 12.0782F, -0.166F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(672, 11)
            .addBox(-17.0949F, 25.0782F, -1.166F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -1.8345F, -0.5965F, 1.702F)
      );
      PartDefinition cube_r39 = tail6.addOrReplaceChild(
         "cube_r39",
         CubeListBuilder.create()
            .texOffs(689, 38)
            .addBox(-8.3025F, 20.3936F, 9.4407F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
            .texOffs(694, 40)
            .addBox(-8.3025F, 31.3936F, 8.4407F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -1.9917F, -0.3681F, 1.6945F)
      );
      PartDefinition cube_r40 = tail6.addOrReplaceChild(
         "cube_r40",
         CubeListBuilder.create()
            .texOffs(783, 10)
            .addBox(-0.9375F, -21.8673F, -2.8543F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F))
            .texOffs(772, 28)
            .addBox(-2.0625F, -6.3673F, -2.8543F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0625F, -5.1022F, 17.0331F, -2.0977F, -0.1186F, 1.6264F)
      );
      PartDefinition cube_r41 = tail6.addOrReplaceChild(
         "cube_r41",
         CubeListBuilder.create()
            .texOffs(792, 10)
            .addBox(-0.9375F, -21.539F, 0.8562F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(801, 0)
            .addBox(-2.0625F, -6.389F, 0.8562F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-13.0625F, -5.1022F, 17.0331F, -1.9232F, -0.1186F, 1.6264F)
      );
      PartDefinition cube_r42 = tail6.addOrReplaceChild(
         "cube_r42",
         CubeListBuilder.create()
            .texOffs(804, 44)
            .addBox(-0.9375F, -12.8988F, -0.9995F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(786, 29)
            .addBox(-2.0625F, -5.8988F, -0.9995F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .texOffs(785, 39)
            .addBox(-2.0625F, 8.4762F, -2.3495F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .texOffs(799, 28)
            .addBox(-2.0625F, -2.0238F, -1.8745F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F)),
         PartPose.offsetAndRotation(-13.0625F, -5.1022F, 17.0331F, -2.0104F, -0.1186F, 1.6264F)
      );
      PartDefinition cube_r43 = tail6.addOrReplaceChild(
         "cube_r43",
         CubeListBuilder.create()
            .texOffs(627, 40)
            .addBox(-5.0952F, 22.6633F, 22.3857F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(636, 37)
            .addBox(-5.0952F, 5.6633F, 23.3857F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -2.2947F, -0.3197F, 1.5969F)
      );
      PartDefinition cube_r44 = tail6.addOrReplaceChild(
         "cube_r44",
         CubeListBuilder.create()
            .texOffs(743, 28)
            .addBox(4.2378F, 10.7947F, 23.7567F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F))
            .texOffs(752, 33)
            .addBox(4.2378F, -10.2053F, 24.7567F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.6224F, -12.4379F, 41.5057F, -2.3197F, -0.1731F, 1.5857F)
      );
      PartDefinition cube_r45 = tail6.addOrReplaceChild(
         "cube_r45",
         CubeListBuilder.create()
            .texOffs(801, 0)
            .mirror()
            .addBox(-1.9375F, -6.389F, 0.8562F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(792, 10)
            .mirror()
            .addBox(-1.0625F, -21.539F, 0.8562F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0625F, -5.1022F, 17.0331F, -1.9232F, 0.1186F, -1.6264F)
      );
      PartDefinition cube_r46 = tail6.addOrReplaceChild(
         "cube_r46",
         CubeListBuilder.create()
            .texOffs(786, 29)
            .mirror()
            .addBox(-1.9375F, -5.8988F, -0.9995F, 4.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(804, 44)
            .mirror()
            .addBox(-1.0625F, -12.8988F, -0.9995F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.01F))
            .mirror(false)
            .texOffs(799, 28)
            .mirror()
            .addBox(-1.9375F, -2.0238F, -1.8745F, 4.0F, 11.0F, 4.0F, new CubeDeformation(0.015F))
            .mirror(false)
            .texOffs(785, 39)
            .mirror()
            .addBox(-1.9375F, 8.4762F, -2.3495F, 4.0F, 11.0F, 5.0F, new CubeDeformation(0.01F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0625F, -5.1022F, 17.0331F, -2.0104F, 0.1186F, -1.6264F)
      );
      PartDefinition cube_r47 = tail6.addOrReplaceChild(
         "cube_r47",
         CubeListBuilder.create()
            .texOffs(772, 28)
            .mirror()
            .addBox(-1.9375F, -6.3673F, -2.8543F, 4.0F, 25.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(783, 10)
            .mirror()
            .addBox(-1.0625F, -21.8673F, -2.8543F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.005F))
            .mirror(false),
         PartPose.offsetAndRotation(13.0625F, -5.1022F, 17.0331F, -2.0977F, 0.1186F, -1.6264F)
      );
      PartDefinition cube_r48 = tail6.addOrReplaceChild(
         "cube_r48",
         CubeListBuilder.create()
            .texOffs(354, 230)
            .mirror()
            .addBox(-3.0F, -4.0F, 36.0F, 6.0F, 8.0F, 32.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(394, 234)
            .mirror()
            .addBox(-4.0F, -4.999F, -1.0F, 8.0F, 10.0F, 37.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(5.0F, 0.0F, 0.0F, 0.0F, 0.4363F, 0.0F)
      );
      PartDefinition cube_r49 = tail6.addOrReplaceChild(
         "cube_r49",
         CubeListBuilder.create()
            .texOffs(743, 28)
            .mirror()
            .addBox(-5.2378F, 10.7947F, 23.7567F, 1.0F, 24.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(752, 33)
            .mirror()
            .addBox(-5.2378F, -10.2053F, 24.7567F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -2.3197F, 0.1731F, -1.5857F)
      );
      PartDefinition cube_r50 = tail6.addOrReplaceChild(
         "cube_r50",
         CubeListBuilder.create()
            .texOffs(636, 37)
            .mirror()
            .addBox(4.0952F, 5.6633F, 23.3857F, 1.0F, 17.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(627, 40)
            .mirror()
            .addBox(4.0952F, 22.6633F, 22.3857F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -2.2947F, 0.3197F, -1.5969F)
      );
      PartDefinition cube_r51 = tail6.addOrReplaceChild(
         "cube_r51",
         CubeListBuilder.create()
            .texOffs(694, 40)
            .mirror()
            .addBox(7.3025F, 31.3936F, 8.4407F, 1.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(689, 38)
            .mirror()
            .addBox(7.3025F, 20.3936F, 9.4407F, 1.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -1.9917F, 0.3681F, -1.6945F)
      );
      PartDefinition cube_r52 = tail6.addOrReplaceChild(
         "cube_r52",
         CubeListBuilder.create()
            .texOffs(672, 11)
            .mirror()
            .addBox(16.0949F, 25.0782F, -1.166F, 1.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(681, 12)
            .mirror()
            .addBox(16.0949F, 12.0782F, -0.166F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6224F, -12.4379F, 41.5057F, -1.8345F, 0.5965F, -1.702F)
      );
      PartDefinition cube_r53 = tail6.addOrReplaceChild(
         "cube_r53",
         CubeListBuilder.create()
            .texOffs(716, 8)
            .mirror()
            .addBox(7.4919F, 17.9944F, -13.2737F, 1.0F, 21.0F, 3.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(11.6209F, -12.4379F, 41.5057F, -1.5708F, 0.3927F, -1.5708F)
      );
      PartDefinition cube_r54 = tail6.addOrReplaceChild(
         "cube_r54",
         CubeListBuilder.create()
            .texOffs(415, 174)
            .mirror()
            .addBox(-4.0F, -2.0F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.384F, 0.0F)
      );
      PartDefinition cube_r55 = tail6.addOrReplaceChild(
         "cube_r55",
         CubeListBuilder.create()
            .texOffs(398, 174)
            .mirror()
            .addBox(-4.0F, -1.999F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.2356F, 0.0F)
      );
      PartDefinition cube_r56 = tail6.addOrReplaceChild(
         "cube_r56",
         CubeListBuilder.create()
            .texOffs(381, 174)
            .mirror()
            .addBox(-4.0F, -2.001F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(1.0F, 0.0F, 0.0F, 0.0F, 0.0873F, 0.0F)
      );
      PartDefinition cube_r57 = tail6.addOrReplaceChild(
         "cube_r57",
         CubeListBuilder.create()
            .texOffs(630, 12)
            .addBox(5.0F, -4.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(557, 7)
            .addBox(5.0F, -5.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(559, 32)
            .addBox(5.0F, -5.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(1.8399F, 0.0F, 0.0F, 0.1314F, -0.0865F, -0.0114F)
      );
      PartDefinition cube_r58 = tail6.addOrReplaceChild(
         "cube_r58",
         CubeListBuilder.create()
            .texOffs(709, 47)
            .addBox(-7.0F, -4.0F, 78.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(683, 7)
            .addBox(-7.0F, -5.0F, 23.0F, 2.0F, 4.0F, 55.0F, new CubeDeformation(0.0F))
            .texOffs(743, 32)
            .addBox(-7.0F, -5.0F, -1.0F, 2.0F, 5.0F, 24.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-2.1601F, 0.0F, 0.0F, 0.1314F, 0.0865F, 0.0114F)
      );
      PartDefinition cube_r59 = tail6.addOrReplaceChild(
         "cube_r59",
         CubeListBuilder.create()
            .texOffs(617, 32)
            .addBox(-7.0F, -5.001F, -1.0F, 14.0F, 5.0F, 24.0F, new CubeDeformation(0.01F))
            .texOffs(673, 11)
            .addBox(-5.0F, -5.0F, 23.0F, 10.0F, 4.0F, 22.0F, new CubeDeformation(0.01F))
            .texOffs(670, 41)
            .addBox(-2.0F, -5.0F, 68.0F, 4.0F, 4.0F, 10.0F, new CubeDeformation(0.01F))
            .texOffs(694, 45)
            .addBox(-1.0F, -4.0F, 78.0F, 2.0F, 2.0F, 11.0F, new CubeDeformation(0.01F))
            .texOffs(636, 4)
            .addBox(-3.0F, -5.0F, 45.0F, 6.0F, 4.0F, 23.0F, new CubeDeformation(0.01F)),
         PartPose.offsetAndRotation(-0.1601F, 0.0F, 0.0F, 0.1309F, 0.0F, 0.0F)
      );
      PartDefinition cube_r60 = tail6.addOrReplaceChild(
         "cube_r60",
         CubeListBuilder.create()
            .texOffs(354, 230)
            .addBox(-3.0F, -4.0F, 36.0F, 6.0F, 8.0F, 32.0F, new CubeDeformation(0.0F))
            .texOffs(394, 234)
            .addBox(-4.0F, -4.999F, -1.0F, 8.0F, 10.0F, 37.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-5.0F, 0.0F, 0.0F, 0.0F, -0.4363F, 0.0F)
      );
      PartDefinition cube_r61 = tail6.addOrReplaceChild(
         "cube_r61",
         CubeListBuilder.create().texOffs(725, 10).addBox(-8.4919F, -3.0056F, -12.2737F, 1.0F, 21.0F, 1.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-11.926F, -12.4379F, 41.5057F, -1.5708F, -0.3927F, 1.5708F)
      );
      PartDefinition cube_r62 = tail6.addOrReplaceChild(
         "cube_r62",
         CubeListBuilder.create().texOffs(415, 174).addBox(-4.0F, -2.0F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, -0.384F, 0.0F)
      );
      PartDefinition cube_r63 = tail6.addOrReplaceChild(
         "cube_r63",
         CubeListBuilder.create().texOffs(398, 174).addBox(-4.0F, -1.999F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, -0.2356F, 0.0F)
      );
      PartDefinition cube_r64 = tail6.addOrReplaceChild(
         "cube_r64",
         CubeListBuilder.create().texOffs(381, 174).addBox(-4.0F, -2.001F, -1.0F, 8.0F, 0.0F, 70.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(-1.0F, 0.0F, 0.0F, 0.0F, -0.0873F, 0.0F)
      );
      PartDefinition tail6_anchor = tail6.addOrReplaceChild("tail6_anchor", CubeListBuilder.create(), PartPose.offset(-0.0183F, -1.6025F, 32.1003F));
      PartDefinition tail5_anchor = tail5.addOrReplaceChild("tail5_anchor", CubeListBuilder.create(), PartPose.offset(-0.0194F, -0.7988F, -27.6675F));
      return LayerDefinition.create(meshdefinition, 1024, 1024);
   }

   public void setupAnim(LeivekilthTailEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.root().getAllParts().forEach(ModelPart::resetPose);
      this.animate(entity.fallAnimation, LeivekilthTailModelAnimations.fall, ageInTicks, 1.0F);
      this.animate(entity.flingAnimation, LeivekilthTailModelAnimations.fling, ageInTicks, 1.0F);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }

   public ModelPart root() {
      return this.root;
   }
}

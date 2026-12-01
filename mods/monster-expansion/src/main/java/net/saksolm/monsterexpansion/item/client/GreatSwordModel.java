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

public class GreatSwordModel<T extends Entity> extends EntityModel<T> {
   public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("monsterexpansion", "greatswordmodel"), "main");
   private final ModelPart bb_main;

   public GreatSwordModel(ModelPart root) {
      this.bb_main = root.getChild("bb_main");
   }

   public static LayerDefinition createBodyLayer() {
      MeshDefinition meshdefinition = new MeshDefinition();
      PartDefinition partdefinition = meshdefinition.getRoot();
      PartDefinition bb_main = partdefinition.addOrReplaceChild(
         "bb_main",
         CubeListBuilder.create().texOffs(-6, -6).addBox(-1.0F, -49.0F, -4.0F, 2.0F, 32.0F, 8.0F, new CubeDeformation(0.0F)),
         PartPose.offset(0.0F, 24.0F, 0.0F)
      );
      PartDefinition cube_r1 = bb_main.addOrReplaceChild(
         "cube_r1",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(-0.4631F, 5.1257F, -7.8592F, 4.0F, 6.0F, 4.0F, new CubeDeformation(-0.15F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -1.5708F, 0.48F, -3.1416F)
      );
      PartDefinition cube_r2 = bb_main.addOrReplaceChild(
         "cube_r2",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(-0.061F, 6.9579F, -5.6603F, 4.0F, 6.0F, 4.0F, new CubeDeformation(-0.1F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.0922F, 0.3843F, 2.9295F)
      );
      PartDefinition cube_r3 = bb_main.addOrReplaceChild(
         "cube_r3",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(0.352F, 6.8435F, -1.9864F, 3.0F, 7.0F, 4.0F, new CubeDeformation(-0.15F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.618F, 0.2291F, 2.7669F)
      );
      PartDefinition cube_r4 = bb_main.addOrReplaceChild(
         "cube_r4",
         CubeListBuilder.create()
            .texOffs(3, 3)
            .mirror()
            .addBox(-0.6219F, 5.4812F, 1.2812F, 4.0F, 8.0F, 5.0F, new CubeDeformation(-0.1F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.1416F, 0.0F, 2.7489F)
      );
      PartDefinition cube_r5 = bb_main.addOrReplaceChild(
         "cube_r5",
         CubeListBuilder.create()
            .texOffs(4, 4)
            .mirror()
            .addBox(-3.809F, 8.7228F, -1.7188F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 3.1416F, 0.0F, 3.0543F)
      );
      PartDefinition cube_r6 = bb_main.addOrReplaceChild(
         "cube_r6",
         CubeListBuilder.create()
            .texOffs(4, 4)
            .mirror()
            .addBox(-8.442F, 10.7414F, -5.7188F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 3.1416F, 0.0F, -2.9234F)
      );
      PartDefinition cube_r7 = bb_main.addOrReplaceChild(
         "cube_r7",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(-8.7826F, 7.2924F, -13.7059F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.7704F, -0.1313F, -2.8172F)
      );
      PartDefinition cube_r8 = bb_main.addOrReplaceChild(
         "cube_r8",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(-5.0338F, -1.938F, -20.0959F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.2474F, -0.5392F, -2.7505F)
      );
      PartDefinition cube_r9 = bb_main.addOrReplaceChild(
         "cube_r9",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .mirror()
            .addBox(1.4527F, -10.3914F, -20.4608F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -1.5708F, -0.6545F, -3.1416F)
      );
      PartDefinition cube_r10 = bb_main.addOrReplaceChild(
         "cube_r10",
         CubeListBuilder.create().texOffs(0, 0).addBox(-3.5369F, 5.1257F, -7.8592F, 4.0F, 6.0F, 4.0F, new CubeDeformation(-0.15F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -1.5708F, -0.48F, 3.1416F)
      );
      PartDefinition cube_r11 = bb_main.addOrReplaceChild(
         "cube_r11",
         CubeListBuilder.create().texOffs(0, 0).addBox(-3.939F, 6.9579F, -5.6603F, 4.0F, 6.0F, 4.0F, new CubeDeformation(-0.1F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.0922F, -0.3843F, -2.9295F)
      );
      PartDefinition cube_r12 = bb_main.addOrReplaceChild(
         "cube_r12",
         CubeListBuilder.create().texOffs(0, 0).addBox(-3.352F, 6.8435F, -1.9864F, 3.0F, 7.0F, 4.0F, new CubeDeformation(-0.15F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.618F, -0.2291F, -2.7669F)
      );
      PartDefinition cube_r13 = bb_main.addOrReplaceChild(
         "cube_r13",
         CubeListBuilder.create().texOffs(3, 3).addBox(-3.3781F, 5.4812F, 1.2812F, 4.0F, 8.0F, 5.0F, new CubeDeformation(-0.1F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 3.1416F, 0.0F, -2.7489F)
      );
      PartDefinition cube_r14 = bb_main.addOrReplaceChild(
         "cube_r14",
         CubeListBuilder.create().texOffs(4, 4).addBox(0.809F, 8.7228F, -1.7188F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.1416F, 0.0F, -3.0543F)
      );
      PartDefinition cube_r15 = bb_main.addOrReplaceChild(
         "cube_r15",
         CubeListBuilder.create().texOffs(4, 4).addBox(4.442F, 10.7414F, -5.7188F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.1416F, 0.0F, 2.9234F)
      );
      PartDefinition cube_r16 = bb_main.addOrReplaceChild(
         "cube_r16",
         CubeListBuilder.create().texOffs(0, 0).addBox(4.7826F, 7.2924F, -13.7059F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.7704F, 0.1313F, 2.8172F)
      );
      PartDefinition cube_r17 = bb_main.addOrReplaceChild(
         "cube_r17",
         CubeListBuilder.create().texOffs(0, 0).addBox(1.0338F, -1.938F, -20.0959F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.2474F, 0.5392F, 2.7505F)
      );
      PartDefinition cube_r18 = bb_main.addOrReplaceChild(
         "cube_r18",
         CubeListBuilder.create().texOffs(0, 0).addBox(-5.4527F, -10.3914F, -20.4608F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.1F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -1.5708F, 0.6545F, 3.1416F)
      );
      PartDefinition cube_r19 = bb_main.addOrReplaceChild(
         "cube_r19",
         CubeListBuilder.create()
            .texOffs(-1, 0)
            .addBox(-4.0F, 4.5415F, -24.5868F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(-1, 0)
            .addBox(-4.0F, 8.6744F, 1.9869F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.3126F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r20 = bb_main.addOrReplaceChild(
         "cube_r20",
         CubeListBuilder.create()
            .texOffs(-2, -2)
            .addBox(-0.95F, -39.7783F, -4.2062F, 2.0F, 14.0F, 8.0F, new CubeDeformation(-0.25F))
            .texOffs(-4, -4)
            .addBox(-1.0F, -39.5283F, -14.4562F, 2.0F, 14.0F, 12.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 2.8798F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r21 = bb_main.addOrReplaceChild(
         "cube_r21",
         CubeListBuilder.create()
            .texOffs(-2, -2)
            .addBox(-0.95F, -28.4026F, -0.8189F, 2.0F, 14.0F, 8.0F, new CubeDeformation(-0.25F))
            .texOffs(-2, -2)
            .addBox(-1.0F, -28.1526F, -7.0689F, 2.0F, 14.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-2.0F, 15.3353F, 1.0925F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-2.0F, 21.284F, 1.8757F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-2.0F, 27.2327F, 2.6588F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-2.0F, 33.1813F, 3.442F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 3.0107F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r22 = bb_main.addOrReplaceChild(
         "cube_r22",
         CubeListBuilder.create()
            .texOffs(-2, -2)
            .addBox(-0.95F, -16.6162F, 0.4263F, 2.0F, 16.0F, 8.0F, new CubeDeformation(-0.25F))
            .texOffs(-1, -1)
            .addBox(-1.0F, -14.3662F, -3.8237F, 2.0F, 14.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 3.098F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r23 = bb_main.addOrReplaceChild(
         "cube_r23",
         CubeListBuilder.create()
            .texOffs(-2, -2)
            .addBox(-0.95F, -2.3749F, 0.8307F, 2.0F, 12.0F, 8.0F, new CubeDeformation(-0.25F))
            .texOffs(-1, -1)
            .addBox(-1.0F, -2.1249F, -3.4193F, 2.0F, 12.0F, 6.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .mirror()
            .addBox(-2.0F, 32.7327F, -8.8501F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(1, 1)
            .mirror()
            .addBox(-2.0F, 26.784F, -8.0669F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(1, 1)
            .mirror()
            .addBox(-2.0F, 20.8353F, -7.2838F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(1, 1)
            .mirror()
            .addBox(-2.0F, 14.8867F, -6.5006F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.0107F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r24 = bb_main.addOrReplaceChild(
         "cube_r24",
         CubeListBuilder.create()
            .texOffs(-3, -2)
            .addBox(-3.0F, 1.7565F, 2.8812F, 6.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(-5, -4)
            .addBox(-3.0F, 3.7565F, -7.1188F, 6.0F, 8.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(-2, -2)
            .addBox(-1.0F, -52.2435F, -9.1188F, 2.0F, 62.0F, 8.0F, new CubeDeformation(0.0F))
            .texOffs(-4, -4)
            .addBox(-2.0F, 11.5565F, -5.7188F, 4.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
            .texOffs(0, 0)
            .addBox(-2.15F, 39.4065F, -3.5688F, 4.0F, 2.0F, 4.0F, new CubeDeformation(-0.15F))
            .texOffs(0, 0)
            .addBox(-2.0F, 13.5565F, -3.7188F, 4.0F, 28.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.1416F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r25 = bb_main.addOrReplaceChild(
         "cube_r25",
         CubeListBuilder.create().texOffs(-5, -5).addBox(-1.0F, -46.8371F, -23.0749F, 2.0F, 10.0F, 14.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 2.7053F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r26 = bb_main.addOrReplaceChild(
         "cube_r26",
         CubeListBuilder.create().texOffs(-1, 0).addBox(-7.458F, -52.4435F, -7.458F, 4.0F, 66.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.1416F, 0.7854F, 3.1416F)
      );
      PartDefinition cube_r27 = bb_main.addOrReplaceChild(
         "cube_r27",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-2.0F, 9.5018F, -7.8592F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(0, 0)
            .addBox(-2.0F, -11.5635F, -20.4608F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -1.5708F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r28 = bb_main.addOrReplaceChild(
         "cube_r28",
         CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, 11.8312F, -5.6603F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.0508F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r29 = bb_main.addOrReplaceChild(
         "cube_r29",
         CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -0.9082F, -20.0959F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.138F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r30 = bb_main.addOrReplaceChild(
         "cube_r30",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-2.0F, 8.4883F, -13.7059F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .mirror()
            .addBox(-2.0F, 38.5008F, -17.6431F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.7489F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r31 = bb_main.addOrReplaceChild(
         "cube_r31",
         CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, 12.8083F, -1.9864F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -2.5744F, 0.0F, -3.1416F)
      );
      PartDefinition cube_r32 = bb_main.addOrReplaceChild(
         "cube_r32",
         CubeListBuilder.create().texOffs(-2, -1).addBox(-1.7847F, 41.5565F, -4.2154F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, -3.1416F, -0.7854F, 3.1416F)
      );
      PartDefinition cube_r33 = bb_main.addOrReplaceChild(
         "cube_r33",
         CubeListBuilder.create()
            .texOffs(1, 1)
            .mirror()
            .addBox(-0.2812F, 39.1585F, 14.0552F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 0.0F, -1.5708F, -0.3927F)
      );
      PartDefinition cube_r34 = bb_main.addOrReplaceChild(
         "cube_r34",
         CubeListBuilder.create().texOffs(1, 1).addBox(-3.7188F, 39.1585F, 14.0552F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 0.0F, 1.5708F, 0.3927F)
      );
      PartDefinition cube_r35 = bb_main.addOrReplaceChild(
         "cube_r35",
         CubeListBuilder.create().texOffs(1, 1).addBox(-2.0F, 39.8163F, 12.4673F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 2.7489F, 0.0F, 3.1416F)
      );
      PartDefinition cube_r36 = bb_main.addOrReplaceChild(
         "cube_r36",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-3.7188F, 36.9228F, -7.6681F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-3.7188F, 30.9741F, -6.885F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-3.7188F, 25.0254F, -6.1018F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .texOffs(1, 1)
            .addBox(-3.7188F, 19.0768F, -5.3187F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 0.0F, 1.5708F, -0.1309F)
      );
      PartDefinition cube_r37 = bb_main.addOrReplaceChild(
         "cube_r37",
         CubeListBuilder.create()
            .texOffs(1, 1)
            .mirror()
            .addBox(-0.2812F, 19.0768F, -5.3187F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(1, 1)
            .mirror()
            .addBox(-0.2812F, 25.0254F, -6.1018F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(1, 1)
            .mirror()
            .addBox(-0.2812F, 30.9741F, -6.885F, 4.0F, 6.0F, 2.0F, new CubeDeformation(0.0F))
            .mirror(false)
            .texOffs(0, 0)
            .mirror()
            .addBox(-0.2812F, 36.9228F, -7.6681F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
            .mirror(false),
         PartPose.offsetAndRotation(0.0F, -47.5565F, -1.2812F, 0.0F, -1.5708F, 0.1309F)
      );
      return LayerDefinition.create(meshdefinition, 16, 16);
   }

   public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.bb_main.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}

package net.saksolm.monsterexpansion.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixRoyalCosmeticChestModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixRoyalCosmeticHeadModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixRoyalCosmeticTailModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixSkullCosmeticHeadModel;
import net.saksolm.monsterexpansion.entity.client.cosmetics.ArborixTophatCosmeticHeadModel;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.item.ModItems;

public class ArborixRoyalCosmeticLayer extends RenderLayer<ArborixEntity, ArborixModel<ArborixEntity>> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/cosmetic/arborix_royal_cosmetic.png");
   private static final ResourceLocation TOPHAT_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/cosmetic/arborix_tophat_cosmetic.png");
   private static final ResourceLocation SKULL_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/cosmetic/arborix_skull_cosmetic.png");
   private final Map<Item, ArborixRoyalCosmeticLayer.CosmeticModelInfo> cosmeticModels = new HashMap<>();

   public ArborixRoyalCosmeticLayer(RenderLayerParent<ArborixEntity, ArborixModel<ArborixEntity>> pRenderer, Context context) {
      super(pRenderer);
      this.cosmeticModels
         .put(
            (Item)ModItems.ARBORIX_ROYAL_COSMETIC_HEAD.get(),
            new ArborixRoyalCosmeticLayer.CosmeticModelInfo(
               new ArborixRoyalCosmeticHeadModel<>(context.bakeLayer(ArborixRoyalCosmeticHeadModel.LAYER_LOCATION)), TEXTURE
            )
         );
      this.cosmeticModels
         .put(
            (Item)ModItems.ARBORIX_ROYAL_COSMETIC_CHEST.get(),
            new ArborixRoyalCosmeticLayer.CosmeticModelInfo(
               new ArborixRoyalCosmeticChestModel<>(context.bakeLayer(ArborixRoyalCosmeticChestModel.LAYER_LOCATION)), TEXTURE
            )
         );
      this.cosmeticModels
         .put(
            (Item)ModItems.ARBORIX_ROYAL_COSMETIC_TAIL.get(),
            new ArborixRoyalCosmeticLayer.CosmeticModelInfo(
               new ArborixRoyalCosmeticTailModel<>(context.bakeLayer(ArborixRoyalCosmeticTailModel.LAYER_LOCATION)), TEXTURE
            )
         );
      this.cosmeticModels
         .put(
            (Item)ModItems.ARBORIX_TOPHAT_COSMETIC_HEAD.get(),
            new ArborixRoyalCosmeticLayer.CosmeticModelInfo(
               new ArborixTophatCosmeticHeadModel<>(context.bakeLayer(ArborixTophatCosmeticHeadModel.LAYER_LOCATION)), TOPHAT_TEXTURE
            )
         );
      this.cosmeticModels
         .put(
            (Item)ModItems.ARBORIX_SKULL_COSMETIC_HEAD.get(),
            new ArborixRoyalCosmeticLayer.CosmeticModelInfo(
               new ArborixSkullCosmeticHeadModel<>(context.bakeLayer(ArborixSkullCosmeticHeadModel.LAYER_LOCATION)), SKULL_TEXTURE
            )
         );
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      ArborixEntity entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      this.renderCosmeticPiece(poseStack, buffer, packedLight, entity, entity.getHeadCosmeticStack());
      this.renderCosmeticPiece(poseStack, buffer, packedLight, entity, entity.getChestCosmeticStack());
      this.renderCosmeticPiece(poseStack, buffer, packedLight, entity, entity.getTailCosmeticStack());
   }

   private void renderCosmeticPiece(PoseStack poseStack, MultiBufferSource buffer, int packedLight, ArborixEntity entity, ItemStack stack) {
      if (!stack.isEmpty()) {
         ArborixRoyalCosmeticLayer.CosmeticModelInfo info = this.cosmeticModels.get(stack.getItem());
         if (info != null) {
            this.copyBoneAnimations((ArborixModel<ArborixEntity>)this.getParentModel(), info.model());
            renderColoredCutoutModel(info.model(), info.texture(), poseStack, buffer, packedLight, entity, -1);
         }
      }
   }

   private void copyBoneAnimations(ArborixModel<ArborixEntity> from, ArborixModel<ArborixEntity> to) {
      to.torso.copyFrom(from.torso);
      to.body.copyFrom(from.body);
      to.root.copyFrom(from.root);
      to.stomach.copyFrom(from.stomach);
      to.chest.copyFrom(from.chest);
      to.hip.copyFrom(from.hip);
      to.head.copyFrom(from.head);
      to.jaw.copyFrom(from.jaw);
      to.neck1.copyFrom(from.neck1);
      to.neck2.copyFrom(from.neck2);
      to.right_arm.copyFrom(from.right_arm);
      to.left_arm.copyFrom(from.left_arm);
      to.right_leg.copyFrom(from.right_leg);
      to.left_leg.copyFrom(from.left_leg);
      to.tail1.copyFrom(from.tail1);
      to.tail2.copyFrom(from.tail2);
      to.tail3.copyFrom(from.tail3);
      to.tail4.copyFrom(from.tail4);
      to.tail5.copyFrom(from.tail5);
   }

   private static record CosmeticModelInfo(ArborixModel<ArborixEntity> model, ResourceLocation texture) {
   }
}

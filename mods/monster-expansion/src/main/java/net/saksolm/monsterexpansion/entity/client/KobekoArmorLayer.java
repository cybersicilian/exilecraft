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
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.OreKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.OreKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaKobekoHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheKobekoChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheKobekoHelmetModel;

public class KobekoArmorLayer extends RenderLayer<KobekoEntity, KobekoModel<KobekoEntity>> {
   private final Map<Item, KobekoArmorLayer.ArmorModelInfo> armorModels = new HashMap<>();

   public KobekoArmorLayer(RenderLayerParent<KobekoEntity, KobekoModel<KobekoEntity>> pRenderer, Context context) {
      super(pRenderer);
      this.loadArmorModels(context);
   }

   private void loadArmorModels(Context context) {
      this.armorModels
         .put(
            (Item)ModItems.IRON_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoHelmetModel<>(context.bakeLayer(OreKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/iron_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.IRON_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoChestplateModel<>(context.bakeLayer(OreKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/iron_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.GOLD_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoHelmetModel<>(context.bakeLayer(OreKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/gold_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.GOLD_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoChestplateModel<>(context.bakeLayer(OreKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/gold_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.DIAMOND_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoHelmetModel<>(context.bakeLayer(OreKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/diamond_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.DIAMOND_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoChestplateModel<>(context.bakeLayer(OreKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/diamond_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.NETHERITE_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoHelmetModel<>(context.bakeLayer(OreKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/netherite_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.NETHERITE_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new OreKobekoChestplateModel<>(context.bakeLayer(OreKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/netherite_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.RHYZA_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new RhyzaKobekoHelmetModel<>(context.bakeLayer(RhyzaKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/rhyza_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.RHYZA_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new RhyzaKobekoChestplateModel<>(context.bakeLayer(RhyzaKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/rhyza_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.SKRYTHE_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new SkrytheKobekoChestplateModel<>(context.bakeLayer(SkrytheKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/skrythe_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.SKRYTHE_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new SkrytheKobekoHelmetModel<>(context.bakeLayer(SkrytheKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/skrythe_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.LEIVEKILTH_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new LeivekilthKobekoChestplateModel<>(context.bakeLayer(LeivekilthKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/leivekilth_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.LEIVEKILTH_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new LeivekilthKobekoHelmetModel<>(context.bakeLayer(LeivekilthKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/leivekilth_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.RAKOTH_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new RakothKobekoChestplateModel<>(context.bakeLayer(RakothKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/rakoth_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.RAKOTH_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new RakothKobekoHelmetModel<>(context.bakeLayer(RakothKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/rakoth_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.IGNATHOS_KOBEKO_CHESTPLATE.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new IgnathosKobekoChestplateModel<>(context.bakeLayer(IgnathosKobekoChestplateModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/ignathos_kobeko_armor.png")
            )
         );
      this.armorModels
         .put(
            (Item)ModItems.IGNATHOS_KOBEKO_HELMET.get(),
            new KobekoArmorLayer.ArmorModelInfo(
               new IgnathosKobekoHelmetModel<>(context.bakeLayer(IgnathosKobekoHelmetModel.LAYER_LOCATION)),
               ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/entity/armor/ignathos_kobeko_armor.png")
            )
         );
   }

   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      KobekoEntity entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      this.renderArmorPiece(poseStack, buffer, packedLight, entity, entity.getHelmetStack());
      this.renderArmorPiece(poseStack, buffer, packedLight, entity, entity.getChestplateStack());
   }

   private void renderArmorPiece(PoseStack poseStack, MultiBufferSource buffer, int packedLight, KobekoEntity entity, ItemStack stack) {
      if (!stack.isEmpty()) {
         KobekoArmorLayer.ArmorModelInfo info = this.armorModels.get(stack.getItem());
         if (info != null) {
            KobekoModel<KobekoEntity> armorModel = info.model();
            KobekoModel<KobekoEntity> parentModel = (KobekoModel<KobekoEntity>)this.getParentModel();
            this.copyBoneAnimations(parentModel, armorModel);
            renderColoredCutoutModel(armorModel, info.texture(), poseStack, buffer, packedLight, entity, -1);
         }
      }
   }

   private void copyBoneAnimations(KobekoModel<KobekoEntity> from, KobekoModel<KobekoEntity> to) {
      to.torso.copyFrom(from.torso);
      to.upper.copyFrom(from.upper);
      to.lower.copyFrom(from.lower);
      to.head.copyFrom(from.head);
      to.jaw.copyFrom(from.jaw);
      to.right_arm.copyFrom(from.right_arm);
      to.left_arm.copyFrom(from.left_arm);
      to.right_leg.copyFrom(from.right_leg);
      to.left_leg.copyFrom(from.left_leg);
      to.tail.copyFrom(from.tail);
   }

   private static record ArmorModelInfo(KobekoModel<KobekoEntity> model, ResourceLocation texture) {
   }
}

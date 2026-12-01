package net.saksolm.monsterexpansion.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.IgnathosLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.LeivekilthLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RakothLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.RhyzaLeggingsModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheBootsModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheChestplateModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheHelmetModel;
import net.saksolm.monsterexpansion.item.armor.client.SkrytheLeggingsModel;
import org.jetbrains.annotations.NotNull;

public final class ModRenderProperties implements IClientItemExtensions {
   private static final Map<Item, HumanoidModel<?>> ARMOR_MODELS = new ConcurrentHashMap<>();
   private static boolean isInitialized = false;

   public static void initializeModels() {
      if (!isInitialized) {
         EntityModelSet modelSet = Minecraft.getInstance().getEntityModels();
         ARMOR_MODELS.put((Item)ModItems.SKRYTHE_HELMET.get(), new SkrytheHelmetModel(modelSet.bakeLayer(SkrytheHelmetModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.SKRYTHE_CHESTPLATE.get(), new SkrytheChestplateModel(modelSet.bakeLayer(SkrytheChestplateModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.SKRYTHE_LEGGINGS.get(), new SkrytheLeggingsModel(modelSet.bakeLayer(SkrytheLeggingsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.SKRYTHE_BOOTS.get(), new SkrytheBootsModel(modelSet.bakeLayer(SkrytheBootsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RHYZA_CHESTPLATE.get(), new RhyzaChestplateModel(modelSet.bakeLayer(RhyzaChestplateModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RHYZA_LEGGINGS.get(), new RhyzaLeggingsModel(modelSet.bakeLayer(RhyzaLeggingsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RHYZA_HELMET.get(), new RhyzaHelmetModel(modelSet.bakeLayer(RhyzaHelmetModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RHYZA_BOOTS.get(), new RhyzaBootsModel(modelSet.bakeLayer(RhyzaBootsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put(
            (Item)ModItems.LEIVEKILTH_CHESTPLATE.get(), new LeivekilthChestplateModel(modelSet.bakeLayer(LeivekilthChestplateModel.LAYER_LOCATION))
         );
         ARMOR_MODELS.put((Item)ModItems.LEIVEKILTH_LEGGINGS.get(), new LeivekilthLeggingsModel(modelSet.bakeLayer(LeivekilthLeggingsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.LEIVEKILTH_HELMET.get(), new LeivekilthHelmetModel(modelSet.bakeLayer(LeivekilthHelmetModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.LEIVEKILTH_BOOTS.get(), new LeivekilthBootsModel(modelSet.bakeLayer(LeivekilthBootsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RAKOTH_HELMET.get(), new RakothHelmetModel(modelSet.bakeLayer(RakothHelmetModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RAKOTH_CHESTPLATE.get(), new RakothChestplateModel(modelSet.bakeLayer(RakothChestplateModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RAKOTH_LEGGINGS.get(), new RakothLeggingsModel(modelSet.bakeLayer(RakothLeggingsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.RAKOTH_BOOTS.get(), new RakothBootsModel(modelSet.bakeLayer(RakothBootsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.IGNATHOS_HELMET.get(), new IgnathosHelmetModel(modelSet.bakeLayer(IgnathosHelmetModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.IGNATHOS_CHESTPLATE.get(), new IgnathosChestplateModel(modelSet.bakeLayer(IgnathosChestplateModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.IGNATHOS_LEGGINGS.get(), new IgnathosLeggingsModel(modelSet.bakeLayer(IgnathosLeggingsModel.LAYER_LOCATION)));
         ARMOR_MODELS.put((Item)ModItems.IGNATHOS_BOOTS.get(), new IgnathosBootsModel(modelSet.bakeLayer(IgnathosBootsModel.LAYER_LOCATION)));
         isInitialized = true;
      }
   }

   @NotNull
   public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack itemStack, EquipmentSlot slot, HumanoidModel<?> original) {
      if (!isInitialized) {
         initializeModels();
      }

      return ARMOR_MODELS.get(itemStack.getItem());
   }
}

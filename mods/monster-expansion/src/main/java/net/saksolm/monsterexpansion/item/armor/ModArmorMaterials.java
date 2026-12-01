package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.saksolm.monsterexpansion.item.ModItems;

public class ModArmorMaterials {
   public static final ArmorMaterial SKRYTHE = new ArmorMaterial() {
      public int getDurabilityForType(Type pType) {
         return new int[]{33, 48, 48, 39}[pType.getSlot().getIndex()] * 90;
      }

      public int getDefenseForType(Type pType) {
         return new int[]{3, 7, 9, 3}[pType.getSlot().getIndex()];
      }

      public int getEnchantmentValue() {
         return 10;
      }

      public SoundEvent getEquipSound() {
         return SoundEvents.ARMOR_EQUIP_NETHERITE;
      }

      public Ingredient getRepairIngredient() {
         return Ingredient.of(new ItemLike[]{(ItemLike)ModItems.SKRYTHE_ARMORPLATE.get()});
      }

      public String getName() {
         return "skrythe";
      }

      public float getToughness() {
         return 3.0F;
      }

      public float getKnockbackResistance() {
         return 0.05F;
      }
   };
   public static final ArmorMaterial RAKOTH = new ArmorMaterial() {
      public int getDurabilityForType(Type pType) {
         return new int[]{33, 48, 48, 39}[pType.getSlot().getIndex()] * 90;
      }

      public int getDefenseForType(Type pType) {
         return new int[]{3, 7, 9, 3}[pType.getSlot().getIndex()];
      }

      public int getEnchantmentValue() {
         return 10;
      }

      public SoundEvent getEquipSound() {
         return SoundEvents.ARMOR_EQUIP_NETHERITE;
      }

      public Ingredient getRepairIngredient() {
         return Ingredient.of(new ItemLike[]{(ItemLike)ModItems.RAKOTH_CARAPACE.get()});
      }

      public String getName() {
         return "rakoth";
      }

      public float getToughness() {
         return 3.0F;
      }

      public float getKnockbackResistance() {
         return 0.05F;
      }
   };
   public static final ArmorMaterial RHYZA = new ArmorMaterial() {
      public int getDurabilityForType(Type pType) {
         return new int[]{33, 48, 48, 39}[pType.getSlot().getIndex()] * 90;
      }

      public int getDefenseForType(Type pType) {
         return new int[]{3, 6, 8, 3}[pType.getSlot().getIndex()];
      }

      public int getEnchantmentValue() {
         return 10;
      }

      public SoundEvent getEquipSound() {
         return SoundEvents.ARMOR_EQUIP_NETHERITE;
      }

      public Ingredient getRepairIngredient() {
         return Ingredient.of(new ItemLike[]{(ItemLike)ModItems.RHYZA_FUR.get()});
      }

      public String getName() {
         return "rhyza";
      }

      public float getToughness() {
         return 2.0F;
      }

      public float getKnockbackResistance() {
         return 0.001F;
      }
   };
   public static final ArmorMaterial LEIVEKILTH = new ArmorMaterial() {
      public int getDurabilityForType(Type pType) {
         return new int[]{33, 48, 48, 39}[pType.getSlot().getIndex()] * 90;
      }

      public int getDefenseForType(Type pType) {
         return new int[]{4, 7, 9, 4}[pType.getSlot().getIndex()];
      }

      public int getEnchantmentValue() {
         return 10;
      }

      public SoundEvent getEquipSound() {
         return SoundEvents.ARMOR_EQUIP_NETHERITE;
      }

      public Ingredient getRepairIngredient() {
         return Ingredient.of(new ItemLike[]{(ItemLike)ModItems.LEIVEKILTH_ARMORPLATE.get()});
      }

      public String getName() {
         return "leivekilth";
      }

      public float getToughness() {
         return 4.5F;
      }

      public float getKnockbackResistance() {
         return 0.2F;
      }
   };
   public static final ArmorMaterial IGNATHOS = new ArmorMaterial() {
      public int getDurabilityForType(Type pType) {
         return new int[]{33, 48, 48, 39}[pType.getSlot().getIndex()] * 90;
      }

      public int getDefenseForType(Type pType) {
         return new int[]{3, 7, 9, 3}[pType.getSlot().getIndex()];
      }

      public int getEnchantmentValue() {
         return 10;
      }

      public SoundEvent getEquipSound() {
         return SoundEvents.ARMOR_EQUIP_NETHERITE;
      }

      public Ingredient getRepairIngredient() {
         return Ingredient.of(new ItemLike[]{(ItemLike)ModItems.IGNATHOS_HIDE.get()});
      }

      public String getName() {
         return "ignathos";
      }

      public float getToughness() {
         return 3.0F;
      }

      public float getKnockbackResistance() {
         return 0.05F;
      }
   };
}

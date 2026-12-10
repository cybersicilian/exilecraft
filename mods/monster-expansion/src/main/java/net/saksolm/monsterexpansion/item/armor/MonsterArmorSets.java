package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/**
 * The five armour sets as item tags, {@code monsterexpansion:armor_sets/<set>} (exilecraft #1470). A set bonus holds
 * while every armour slot wears a piece of its tag. Upstream compared each slot to its own item; the tag lets another
 * mod's pieces carry the bonus too: Exile Tinkers' prefab sets join these tags, so a Tinkers-built Skrythe set falls
 * into a shockwave as the Foundry's did.
 */
public final class MonsterArmorSets {
   public static final TagKey<Item> SKRYTHE = tag("skrythe");
   public static final TagKey<Item> IGNATHOS = tag("ignathos");
   public static final TagKey<Item> RAKOTH = tag("rakoth");
   public static final TagKey<Item> LEIVEKILTH = tag("leivekilth");
   public static final TagKey<Item> RHYZA = tag("rhyza");
   private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

   private MonsterArmorSets() {
   }

   /** Whether {@code entity} wears a piece of {@code set} in every armour slot. */
   public static boolean worn(LivingEntity entity, TagKey<Item> set) {
      for (EquipmentSlot slot : ARMOR) {
         if (!entity.getItemBySlot(slot).is(set)) {
            return false;
         }
      }
      return true;
   }

   private static TagKey<Item> tag(String set) {
      return ItemTags.create(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "armor_sets/" + set));
   }
}

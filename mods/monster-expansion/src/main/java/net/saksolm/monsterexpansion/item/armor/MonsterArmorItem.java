package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.saksolm.monsterexpansion.item.ItemModifiers;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;

public abstract class MonsterArmorItem extends ArmorItem {
   /** Upstream's per-slot defense modifier UUIDs became ids, by slot index (feet, legs, chest, head). */
   private static final String[] DEFENSE_IDS = new String[]{"armor.feet.defense", "armor.legs.defense", "armor.chest.defense", "armor.head.defense"};
   private final int defenseValue;

   public MonsterArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties, int defenseValue) {
      super(material, type, properties);
      this.defenseValue = defenseValue;
   }

   public int getDefenseValue() {
      return this.defenseValue;
   }

   /** Upstream replaced vanilla armour and toughness with the mod's Defense attribute in the piece's own slot. */
   @Override
   public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
      EquipmentSlot slot = this.getType().getSlot();
      EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
      return ItemModifiers.from(super.getDefaultAttributeModifiers(stack))
         .removeIf(entry -> entry.slot() == group && (entry.attribute().is(Attributes.ARMOR) || entry.attribute().is(Attributes.ARMOR_TOUGHNESS)))
         .put(
            ModAttributes.DEFENSE,
            new AttributeModifier(ItemModifiers.id(DEFENSE_IDS[slot.getIndex() % DEFENSE_IDS.length]), (double)this.defenseValue, Operation.ADD_VALUE),
            group
         )
         .build();
   }
}

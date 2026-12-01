package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.core.Holder;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.Item.Properties;

public abstract class MonsterArmorItem extends ArmorItem {
   private static final UUID[] DEFENSE_UUIDS = new UUID[]{
      UUID.fromString("7a4f2e1d-8c3b-4f6a-9e0d-1b2c3d4e5f60"),
      UUID.fromString("7a4f2e1d-8c3b-4f6a-9e0d-1b2c3d4e5f61"),
      UUID.fromString("7a4f2e1d-8c3b-4f6a-9e0d-1b2c3d4e5f62"),
      UUID.fromString("7a4f2e1d-8c3b-4f6a-9e0d-1b2c3d4e5f63")
   };
   private final int defenseValue;

   public MonsterArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties, int defenseValue) {
      super(material, type, properties);
      this.defenseValue = defenseValue;
   }

   public int getDefenseValue() {
      return this.defenseValue;
   }

   public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
      if (slot != this.getType().getSlot()) {
         return super.getAttributeModifiers(slot, stack);
      } else {
         Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();

         for (Entry<Attribute, AttributeModifier> entry : super.getAttributeModifiers(slot, stack).entries()) {
            Attribute attr = entry.getKey();
            if (attr != Attributes.ARMOR && attr != Attributes.ARMOR_TOUGHNESS) {
               builder.put(attr, entry.getValue());
            }
         }

         int slotIndex = slot.getIndex();
         builder.put(
            ModAttributes.DEFENSE, new AttributeModifier(DEFENSE_UUIDS[slotIndex], "Defense", (double)this.defenseValue, Operation.ADD_VALUE)
         );
         return builder.build();
      }
   }
}

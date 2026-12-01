package net.saksolm.monsterexpansion.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Builds 1.21 item attribute modifiers the way upstream's Forge getAttributeModifiers(slot, stack) overrides did:
 * start from the inherited modifiers and put the item's own on top. A put replaces an earlier modifier with the same
 * attribute and id, as Forge's per-UUID application did.
 */
public final class ItemModifiers {
   private final List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();

   private ItemModifiers() {
   }

   public static ItemModifiers from(ItemAttributeModifiers base) {
      ItemModifiers modifiers = new ItemModifiers();
      modifiers.entries.addAll(base.modifiers());
      return modifiers;
   }

   /** Upstream's standard weapon: base attack damage and speed on the main hand. */
   public static ItemModifiers weapon(ItemAttributeModifiers base, double attackDamage, double attackSpeed) {
      return from(base)
         .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, attackDamage, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
         .put(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, attackSpeed, Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
   }

   public static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath("monsterexpansion", path);
   }

   public ItemModifiers put(Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
      this.entries.removeIf(entry -> entry.attribute().equals(attribute) && entry.modifier().id().equals(modifier.id()));
      this.entries.add(new ItemAttributeModifiers.Entry(attribute, modifier, slot));
      return this;
   }

   public ItemModifiers removeIf(Predicate<ItemAttributeModifiers.Entry> filter) {
      this.entries.removeIf(filter);
      return this;
   }

   public ItemAttributeModifiers build() {
      return new ItemAttributeModifiers(List.copyOf(this.entries), true);
   }
}

package net.saksolm.monsterexpansion.item;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The weapon a stack wields (exilecraft #1470). Upstream asked each held stack for its own item ({@code instanceof
 * DuskrendItem} and the like); another mod's item can now wield one of the five weapons too, by joining the item tag
 * {@code monsterexpansion:wielded_as/<weapon>}. Exile Tinkers' prefab weapons do: each is a Tinkers tool that lends
 * its use, ticks and blows to the Monster Expansion item it is drawn as, so the parry, the shield charge and the
 * Duskrend pair's counter see a Tinkers-built weapon as theirs. Every {@code instanceof} on a held weapon goes through
 * {@link #of}.
 */
public final class MonsterWeapons {
   private record Wielded(TagKey<Item> tag, Supplier<Item> weapon) {
   }

   private static final List<Wielded> WIELDED = List.of(
      wielded("horn_of_the_shattercry", ModItems.HORN_OF_THE_SHATTERCRY::get),
      wielded("charcraw", ModItems.CHARCRAW::get),
      wielded("spire_shell_bulwark", ModItems.SPIRE_SHELL_BULWARK::get),
      wielded("rimescourge", ModItems.RIMESCOURGE::get),
      wielded("duskrend", ModItems.DUSKREND::get)
   );

   private MonsterWeapons() {
   }

   /** The Monster Expansion weapon {@code stack} wields: the item whose tag it carries, else its own item. */
   public static Item of(ItemStack stack) {
      Item own = stack.getItem();
      if (own instanceof ActionWeaponItem || stack.isEmpty()) {
         return own;
      }
      for (Wielded w : WIELDED) {
         if (stack.is(w.tag())) {
            return w.weapon().get();
         }
      }
      return own;
   }

   private static Wielded wielded(String weapon, Supplier<Item> item) {
      return new Wielded(ItemTags.create(ResourceLocation.fromNamespaceAndPath("monsterexpansion", "wielded_as/" + weapon)), item);
   }
}

package net.saksolm.monsterexpansion.item.armor;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.saksolm.monsterexpansion.item.ModItems;

/**
 * Upstream's five armour materials, registered as 1.21 armour materials. Values are upstream's, indexed as upstream
 * indexed them (by equipment slot index: feet, legs, chest, head). Durability moved to the item properties
 * ({@link #properties(Type)}), since 1.21 materials no longer carry it.
 */
public class ModArmorMaterials {
   public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, "monsterexpansion");
   private static final int[] DURABILITY = new int[]{33, 48, 48, 39};
   private static final int DURABILITY_MULTIPLIER = 90;

   public static final Holder<ArmorMaterial> SKRYTHE = register("skrythe", new int[]{3, 7, 9, 3}, 3.0F, 0.05F, () -> ModItems.SKRYTHE_ARMORPLATE.get());
   public static final Holder<ArmorMaterial> RAKOTH = register("rakoth", new int[]{3, 7, 9, 3}, 3.0F, 0.05F, () -> ModItems.RAKOTH_CARAPACE.get());
   public static final Holder<ArmorMaterial> RHYZA = register("rhyza", new int[]{3, 6, 8, 3}, 2.0F, 0.001F, () -> ModItems.RHYZA_FUR.get());
   public static final Holder<ArmorMaterial> LEIVEKILTH = register(
      "leivekilth", new int[]{4, 7, 9, 4}, 4.5F, 0.2F, () -> ModItems.LEIVEKILTH_ARMORPLATE.get()
   );
   public static final Holder<ArmorMaterial> IGNATHOS = register("ignathos", new int[]{3, 7, 9, 3}, 3.0F, 0.05F, () -> ModItems.IGNATHOS_HIDE.get());

   public static void register(IEventBus eventBus) {
      ARMOR_MATERIALS.register(eventBus);
   }

   /** Item properties with upstream's durability for that armour piece. */
   public static Item.Properties properties(Type type) {
      return new Item.Properties().durability(DURABILITY[type.getSlot().getIndex()] * DURABILITY_MULTIPLIER);
   }

   private static DeferredHolder<ArmorMaterial, ArmorMaterial> register(
      String name, int[] defense, float toughness, float knockbackResistance, Supplier<Item> repairItem
   ) {
      return ARMOR_MATERIALS.register(name, () -> {
         EnumMap<Type, Integer> defenseByType = new EnumMap<>(Type.class);
         for (Type type : Type.values()) {
            defenseByType.put(type, type == Type.BODY ? defense[2] : defense[type.getSlot().getIndex()]);
         }
         return new ArmorMaterial(
            defenseByType,
            10,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            () -> Ingredient.of(repairItem.get()),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath("monsterexpansion", name))),
            toughness,
            knockbackResistance
         );
      });
   }
}

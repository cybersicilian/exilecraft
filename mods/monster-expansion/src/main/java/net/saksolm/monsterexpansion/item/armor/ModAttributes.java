package net.saksolm.monsterexpansion.item.armor;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModAttributes {
   public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, "monsterexpansion");
   public static final DeferredHolder<Attribute, Attribute> DEFENSE = ATTRIBUTES.register(
      "defense", () -> new RangedAttribute("attribute.name.monsterexpansion.defense", 0.0, 0.0, 10000.0).setSyncable(true)
   );

   public static void register(IEventBus eventBus) {
      ATTRIBUTES.register(eventBus);
   }
}

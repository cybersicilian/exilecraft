package net.saksolm.monsterexpansion.recipe;

import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.neoforge.registries.DeferredRegister;

public class FoundryTriggers {
   public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, "monsterexpansion");
   public static final FoundryCraftedTrigger FOUNDRY_CRAFTED = new FoundryCraftedTrigger();

   static {
      TRIGGERS.register("foundry_crafted", () -> FOUNDRY_CRAFTED);
   }

   public static void register(IEventBus modEventBus) {
      TRIGGERS.register(modEventBus);
   }

   /** Upstream's no-argument entry point, kept for the mod constructor: registers on the loading mod's bus. */
   public static void register() {
      register(ModLoadingContext.get().getActiveContainer().getEventBus());
   }
}

package net.saksolm.monsterexpansion.recipe;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public class FoundryTriggers {
   public static final FoundryCraftedTrigger FOUNDRY_CRAFTED = new FoundryCraftedTrigger();

   public static void register() {
      IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
      bus.addListener(FoundryTriggers::commonSetup);
   }

   private static void commonSetup(FMLCommonSetupEvent event) {
      CriteriaTriggers.register(FOUNDRY_CRAFTED);
   }
}

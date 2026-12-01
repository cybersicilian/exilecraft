package net.saksolm.monsterexpansion.commands;

import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
)
public class CommandRegistrationHandler {
   @SubscribeEvent
   public static void onRegisterCommands(RegisterCommandsEvent event) {
      EnrageCommand.register(event.getDispatcher());
      SetAbilityCommand.register(event.getDispatcher());
      ArborixCommand.register(event.getDispatcher());
      KobekoCommand.register(event.getDispatcher());
   }
}

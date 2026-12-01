package net.saksolm.monsterexpansion.commands;

import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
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

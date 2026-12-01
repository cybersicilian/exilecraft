package net.saksolm.monsterexpansion.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.world.entity.Entity;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class EnrageCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("enrage").requires(source -> source.hasPermission(2)))
            .then(Commands.argument("targets", EntityArgument.entities()).executes(context -> {
               for (Entity entity : EntityArgument.getEntities(context, "targets")) {
                  if (entity instanceof AbstractLargeMonster<?, ?> largeMonster) {
                     largeMonster.setWantsToEnrage(true);
                  }
               }

               return 1;
            }))
      );
   }
}

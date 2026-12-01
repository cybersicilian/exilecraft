package net.saksolm.monsterexpansion.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.IMonsterAbilities;

public class SetAbilityCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("monsterability").requires(source -> source.hasPermission(2)))
            .then(
               Commands.argument("targets", EntityArgument.entities())
                  .then(Commands.argument("abilityName", StringArgumentType.word()).executes(SetAbilityCommand::execute))
            )
      );
   }

   /**
    * Rewritten by hand from the bytecode (Vineflower could not decompile it). For each target that is a large
    * monster, finds the ability constant whose name matches (ignoring case), sets it and reports success;
    * otherwise reports "Ability '<name>' not found for <entity type description id>". Returns the count set.
    */
   private static int execute(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
      Collection<? extends Entity> targets = EntityArgument.getEntities(context, "targets");
      String abilityName = StringArgumentType.getString(context, "abilityName");
      int count = 0;

      for (Entity entity : targets) {
         if (entity instanceof AbstractLargeMonster<?, ?> monster) {
            if (setAbility(context.getSource(), entity, monster, abilityName)) {
               count++;
            } else {
               context.getSource().sendFailure(Component.literal("Ability '" + abilityName + "' not found for " + entity.getType().getDescriptionId()));
            }
         }
      }

      return count;
   }

   private static <T extends Enum<T> & IMonsterAbilities<T>> boolean setAbility(
      CommandSourceStack source, Entity entity, AbstractLargeMonster<T, ?> monster, String abilityName
   ) {
      for (T ability : monster.getNoneAbility().getDeclaringClass().getEnumConstants()) {
         if (ability.name().equalsIgnoreCase(abilityName)) {
            monster.setCurrentAbility(ability);
            source.sendSuccess(() -> Component.literal("Set " + entity.getName().getString() + "'s ability to " + ability.name()), true);
            return true;
         }
      }
      return false;
   }
}

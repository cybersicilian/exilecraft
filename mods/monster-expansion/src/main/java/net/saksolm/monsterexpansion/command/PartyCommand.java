package net.saksolm.monsterexpansion.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.saksolm.monsterexpansion.quest.Party;
import net.saksolm.monsterexpansion.quest.PartyManager;

public class PartyCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("party")
                     .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(PartyCommand::invite))))
                  .then(Commands.literal("accept").executes(PartyCommand::accept)))
               .then(Commands.literal("leave").executes(PartyCommand::leave)))
            .then(Commands.literal("info").executes(PartyCommand::info))
      );
   }

   private static int invite(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer leader = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
      return PartyManager.invite(leader, target, leader.getServer().getTickCount()) ? 1 : 0;
   }

   private static int accept(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      return PartyManager.accept(player, player.getServer().getTickCount()) ? 1 : 0;
   }

   private static int leave(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      PartyManager.leave(player, player.getServer());
      return 1;
   }

   private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      Party party = PartyManager.getParty(player.getUUID());
      if (party == null) {
         ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("You are not in a party."));
         return 0;
      } else {
         StringBuilder sb = new StringBuilder("Party [" + party.size() + "/4]:");

         for (UUID memberId : party.getMemberIds()) {
            ServerPlayer member = player.getServer().getPlayerList().getPlayer(memberId);
            String name = member != null ? member.getDisplayName().getString() : "(offline)";
            sb.append("\n  ").append(name);
            if (party.isLeader(memberId)) {
               sb.append(" (leader)");
            }
         }

         ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal(sb.toString()), false);
         return 1;
      }
   }
}

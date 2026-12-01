package net.saksolm.monsterexpansion.command;

import net.minecraft.advancements.AdvancementHolder;
import java.util.Optional;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.event.CapabilityEvents;
import net.saksolm.monsterexpansion.network.ClientboundQuestDataPacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.quest.Party;
import net.saksolm.monsterexpansion.quest.PartyManager;
import net.saksolm.monsterexpansion.quest.QuestManager;

public class QuestCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("quest")
                  .then(Commands.literal("abandon").executes(QuestCommand::abandon)))
               .then(
                  ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("party")
                              .then(
                                 Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(QuestCommand::partyInvite))
                              ))
                           .then(Commands.literal("accept").executes(QuestCommand::partyAccept)))
                        .then(Commands.literal("leave").executes(QuestCommand::partyLeave)))
                     .then(Commands.literal("info").executes(QuestCommand::partyInfo))
               ))
            .then(
               ((LiteralArgumentBuilder)Commands.literal("debug").requires(source -> source.hasPermission(2)))
                  .then(Commands.literal("complete").then(Commands.argument("quest_id", StringArgumentType.word()).executes(QuestCommand::debugComplete)))
            )
      );
   }

   private static int abandon(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      return QuestManager.abandonQuest(player) ? 1 : 0;
   }

   private static int debugComplete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      String questId = StringArgumentType.getString(ctx, "quest_id");
      Optional.ofNullable(player.getCapability(ModCapabilities.PLAYER_QUEST_DATA)).ifPresent(data -> {
         data.markCompleted(questId);
         CapabilityEvents.persistQuestCompletion(player, questId);
         Set<String> completedAdv = new HashSet<>();

         for (AdvancementHolder adv : player.getServer().getAdvancements().getAllAdvancements()) {
            if (player.getAdvancements().getOrStartProgress(adv).isDone()) {
               completedAdv.add(adv.id().toString());
            }
         }

         ModNetwork.sendToPlayer(new ClientboundQuestDataPacket(data.getCompletedIds(), completedAdv), player);
      });
      ((CommandSourceStack)ctx.getSource())
         .sendSuccess(() -> Component.literal("Marked quest '" + questId + "' as completed for " + player.getName().getString() + "."), true);
      return 1;
   }

   private static int partyInvite(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer leader = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
      return PartyManager.invite(leader, target, leader.getServer().getTickCount()) ? 1 : 0;
   }

   private static int partyAccept(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      return PartyManager.accept(player, player.getServer().getTickCount()) ? 1 : 0;
   }

   private static int partyLeave(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      PartyManager.leave(player, player.getServer());
      return 1;
   }

   private static int partyInfo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      Party party = PartyManager.getParty(player.getUUID());
      if (party == null) {
         ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("You are not in a party."));
         return 0;
      } else {
         StringBuilder sb = new StringBuilder("Party [" + party.size() + "/4]:");

         for (UUID memberId : party.getMemberIds()) {
            ServerPlayer member = player.getServer().getPlayerList().getPlayer(memberId);
            String name = member != null ? member.getName().getString() : "(offline)";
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

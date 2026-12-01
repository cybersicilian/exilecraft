package net.saksolm.monsterexpansion.commands;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.saksolm.monsterexpansion.data.PetOwnershipSavedData;

public class KobekoCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)Commands.literal("kobeko")
            .then(
               ((LiteralArgumentBuilder)Commands.literal("unclaim").requires(source -> source.hasPermission(2)))
                  .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(KobekoCommand::executeUnclaim))
            )
      );
   }

   private static int executeUnclaim(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
      Collection<GameProfile> profiles = GameProfileArgument.getGameProfiles(context, "player");
      MinecraftServer server = ((CommandSourceStack)context.getSource()).getServer();
      PetOwnershipSavedData data = PetOwnershipSavedData.get(server);
      int cleared = 0;

      for (GameProfile profile : profiles) {
         UUID playerUUID = profile.getId();
         if (data.forceClearOwnedKobeko(playerUUID)) {
            cleared++;
            ((CommandSourceStack)context.getSource())
               .sendSuccess(() -> Component.literal("§aCleared " + profile.getName() + "'s Kobeko ownership record."), true);
         } else {
            ((CommandSourceStack)context.getSource()).sendSuccess(() -> Component.literal("§e" + profile.getName() + " has no Kobeko ownership record."), true);
         }
      }

      return cleared;
   }
}

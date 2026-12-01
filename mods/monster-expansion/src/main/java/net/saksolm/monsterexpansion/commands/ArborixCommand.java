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
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.data.PetOwnershipSavedData;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("arborix")
                  .then(Commands.literal("goto").then(Commands.argument("target", Vec3Argument.vec3()).executes(ArborixCommand::executeGoto))))
               .then(Commands.literal("stop").executes(ArborixCommand::executeStop)))
            .then(
               ((LiteralArgumentBuilder)Commands.literal("unclaim").requires(source -> source.hasPermission(2)))
                  .then(Commands.argument("player", GameProfileArgument.gameProfile()).executes(ArborixCommand::executeUnclaim))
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
         if (data.forceClearOwnedArborix(playerUUID)) {
            cleared++;
            ((CommandSourceStack)context.getSource())
               .sendSuccess(() -> Component.literal("§aCleared " + profile.getName() + "'s Arborix ownership record."), true);
         } else {
            ((CommandSourceStack)context.getSource())
               .sendSuccess(() -> Component.literal("§e" + profile.getName() + " has no Arborix ownership record."), true);
         }
      }

      return cleared;
   }

   private static int executeGoto(CommandContext<CommandSourceStack> context) {
      try {
         if (((CommandSourceStack)context.getSource()).getEntity().getVehicle() instanceof ArborixEntity arborix) {
            Vec3 targetVec = Vec3Argument.getVec3(context, "target");
            BlockPos targetPos = BlockPos.containing(targetVec);
            double dist = Math.sqrt(arborix.distanceToSqr(targetVec));
            arborix.setFarAutoPilotTarget(targetPos);
            ((CommandSourceStack)context.getSource())
               .sendSuccess(
                  () -> Component.literal(
                        String.format(
                           "§aArborix pathing to [%d, %d, %d] (%.1f blocks away)...", targetPos.getX(), targetPos.getY(), targetPos.getZ(), dist
                        )
                     ),
                  true
               );
            return 1;
         } else {
            ((CommandSourceStack)context.getSource()).sendFailure(Component.literal("§cYou must be riding an Arborix to use this command!"));
            return 0;
         }
      } catch (Exception var7) {
         ((CommandSourceStack)context.getSource()).sendFailure(Component.literal("§cError executing command: " + var7.getMessage()));
         return 0;
      }
   }

   private static int executeStop(CommandContext<CommandSourceStack> context) {
      if (((CommandSourceStack)context.getSource()).getEntity().getVehicle() instanceof ArborixEntity arborix) {
         arborix.cancelAutoPilot();
         arborix.stopMovement();
         ((CommandSourceStack)context.getSource()).sendSuccess(() -> Component.literal("§eArborix autopilot cancelled."), true);
         return 1;
      } else {
         return 0;
      }
   }
}

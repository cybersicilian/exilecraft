package net.saksolm.monsterexpansion.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.ai.control.PathfindingCore;
import net.saksolm.monsterexpansion.quest.QuestManager;
import net.saksolm.monsterexpansion.quest.SlayQuest;

public class TestLongHuntCommand {
   private static final int DESTINATION_DISTANCE = 200;
   private static final int BIOME_SEARCH_RADIUS = 3000;

   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("testlonghunt").requires(src -> src.hasPermission(2)))
               .executes(TestLongHuntCommand::execute))
            .then(Commands.argument("biome", ResourceLocationArgument.id()).executes(TestLongHuntCommand::executeWithBiome))
      );
   }

   private static int execute(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      ServerLevel level = (ServerLevel)player.level();
      BlockPos destination = getForwardDestination(player, level);
      if (destination == null) {
         ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("Look horizontally to pick a direction."));
         return 0;
      } else {
         SlayQuest quest = new SlayQuest(EntityType.ZOMBIE, "Zombie", destination);
         return startQuest(ctx, player, level, quest, destination);
      }
   }

   private static int executeWithBiome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      ServerLevel level = (ServerLevel)player.level();
      ResourceLocation biomeId = ResourceLocationArgument.getId(ctx, "biome");
      ResourceKey<Biome> biomeKey = ResourceKey.create(Registries.BIOME, biomeId);
      ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Searching for biome " + biomeId + " within 3000 blocks..."), false);
      SlayQuest quest = SlayQuest.createWithBiomeRestriction(EntityType.ZOMBIE, "Zombie", level, player.blockPosition(), 3000, 200, List.of(biomeKey));
      if (quest == null) {
         ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("Biome '" + biomeId + "' not found within 3000 blocks."));
         return 0;
      } else {
         return startQuest(ctx, player, level, quest, quest.getDestination());
      }
   }

   private static int startQuest(CommandContext<CommandSourceStack> ctx, ServerPlayer player, ServerLevel level, SlayQuest quest, BlockPos destination) {
      syncChunks(level, player.blockPosition(), destination);
      if (!QuestManager.startTrackingQuest(player, quest)) {
         return 0;
      } else {
         BlockPos startPos = player.blockPosition();
         PathfindingCore.getInstance().requestPath(startPos, destination, result -> {
            if (result.success) {
               quest.setActivePath(result.path);
            }
         });
         ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Tracking quest started → " + destination.toShortString()), false);
         return 1;
      }
   }

   private static BlockPos getForwardDestination(ServerPlayer player, ServerLevel level) {
      Vec3 look = player.getLookAngle();
      double xzLen = Math.sqrt(look.x * look.x + look.z * look.z);
      if (xzLen < 1.0E-6) {
         return null;
      } else {
         double scale = 200.0 / xzLen;
         int destX = (int)Math.floor(player.getX() + look.x * scale);
         int destZ = (int)Math.floor(player.getZ() + look.z * scale);
         return new BlockPos(destX, 64, destZ);
      }
   }

   private static void syncChunks(ServerLevel level, BlockPos from, BlockPos to) {
      ChunkPos startChunk = new ChunkPos(from);
      ChunkPos endChunk = new ChunkPos(to);
      int minCX = Math.min(startChunk.x, endChunk.x) - 2;
      int maxCX = Math.max(startChunk.x, endChunk.x) + 2;
      int minCZ = Math.min(startChunk.z, endChunk.z) - 2;
      int maxCZ = Math.max(startChunk.z, endChunk.z) + 2;

      for (int cx = minCX; cx <= maxCX; cx++) {
         for (int cz = minCZ; cz <= maxCZ; cz++) {
            if (level.hasChunk(cx, cz)) {
               PathfindingCore.getInstance().updateChunkSynchronous(level.getChunk(cx, cz));
            }
         }
      }
   }
}

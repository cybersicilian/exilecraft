package net.saksolm.monsterexpansion.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.quest.QuestManager;

public class TestHuntCommand {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("testhunt").requires(src -> src.hasPermission(2))).executes(TestHuntCommand::execute)
      );
   }

   private static int execute(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
      Vec3 eye = player.getEyePosition(1.0F);
      Vec3 look = player.getLookAngle();
      Vec3 end = eye.add(look.scale(10.0));
      AABB searchBox = player.getBoundingBox().expandTowards(look.scale(10.0)).inflate(1.0);
      EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, searchBox, e -> e instanceof LivingEntity && e != player, 100.0);
      if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
         ((CommandSourceStack)ctx.getSource()).sendFailure(Component.literal("Look at a living entity within 10 blocks."));
         return 0;
      } else if (!QuestManager.startQuest(player, target)) {
         return 0;
      } else {
         ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Hunt started: Slay " + target.getName().getString()), false);
         return 1;
      }
   }
}

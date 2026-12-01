package net.saksolm.monsterexpansion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.item.SpireShellBulwarkItem;

@EventBusSubscriber(
   bus = Bus.FORGE
)
public class SpireShellEvents {
   private static final float MAX_BLOCK_SIZE_H = 3.5F;
   private static final float MAX_BLOCK_SIZE_W = 2.0F;
   private static final double REPEL_FORCE = 1.0;

   @SubscribeEvent
   public static void onLivingAttack(LivingAttackEvent event) {
      if (event.getEntity() instanceof Player player && player.isBlocking()) {
         ItemStack activeItem = player.getUseItem();
         if (activeItem.getItem() instanceof SpireShellBulwarkItem) {
            DamageSource source = event.getSource();
            String msgId = source.getMsgId();
            LivingEntity attacker = null;
            if (source.getEntity() instanceof LivingEntity living) {
               attacker = living;
            }

            boolean isSonicBoom = "sonic_boom".equals(msgId);
            boolean isMagic = source.is(DamageTypes.MAGIC) || "magic".equals(msgId) || "dragonBreath".equals(msgId);
            boolean isSmallAttacker = attacker != null && attacker.getBbHeight() <= 3.5F && attacker.getBbWidth() <= 2.0F;
            if ((isSonicBoom || isMagic || isSmallAttacker) && !(attacker instanceof AbstractLargeMonster) && canBlockDamageSource(player, source)) {
               if (isSmallAttacker) {
                  Vec3 pushDir = attacker.position().subtract(player.position()).normalize();
                  if (pushDir.lengthSqr() < 0.01) {
                     pushDir = player.getLookAngle().reverse();
                  }

                  attacker.push(pushDir.x * 1.0, 0.4, pushDir.z * 1.0);
                  attacker.hurtMarked = true;
               }

               player.level()
                  .playSound(
                     null,
                     player.getX(),
                     player.getY(),
                     player.getZ(),
                     SoundEvents.SHIELD_BLOCK,
                     SoundSource.PLAYERS,
                     1.0F,
                     0.8F + player.level().random.nextFloat() * 0.4F
                  );
               activeItem.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
               event.setCanceled(true);
            }
         }
      }
   }

   private static boolean canBlockDamageSource(Player player, DamageSource source) {
      Vec3 sourcePos = source.getSourcePosition();
      if (sourcePos != null) {
         Vec3 viewVec = player.getViewVector(1.0F);
         Vec3 toSourceVec = sourcePos.subtract(player.position()).normalize();
         return viewVec.dot(toSourceVec) > 0.0;
      } else {
         return true;
      }
   }

   @EventBusSubscriber(
      value = {Dist.CLIENT},
      bus = Bus.FORGE
   )
   public static class ClientEvents {
      @SubscribeEvent
      public static void onClientTick(PlayerTickEvent event) {
         if (event.phase == Phase.END && event.side.isClient()) {
            Player player = event.player;
            if (player.isUsingItem() && player.getUseItem().getItem() instanceof SpireShellBulwarkItem && Minecraft.getInstance().options.keySprint.isDown()) {
               player.setSprinting(true);
            }
         }
      }
   }
}

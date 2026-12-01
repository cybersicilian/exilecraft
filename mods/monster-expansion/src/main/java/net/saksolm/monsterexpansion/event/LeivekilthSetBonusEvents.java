package net.saksolm.monsterexpansion.event;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.FrostWalkerEnchantment;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
)
public class LeivekilthSetBonusEvents {
   @SubscribeEvent
   public static void onPlayerHurt(LivingHurtEvent event) {
      if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
         return;
      }

      if (isFullSetWorn(player)) {
         if (player.getRandom().nextInt(5) == 0) {
            int particleCount = 30;

            for (int i = 0; i < 30; i++) {
               double motionX = (player.getRandom().nextDouble() - 0.5) * 0.3;
               double motionY = player.getRandom().nextDouble() * 0.5;
               double motionZ = (player.getRandom().nextDouble() - 0.5) * 0.3;
               ColorParticleOptions options = new ColorParticleOptions(
                  (ParticleType<ColorParticleOptions>)ModParticles.ICE_SHARD.get(), 1.0F, 1.0F, 1.0F, 0.3F, -1
               );
               Vec3 velocity = new Vec3(motionX, motionY, motionZ);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, player.position().add(new Vec3(0.0, 0.5, 0.0)), velocity, true), player);
               ModNetwork.sendToPlayer(
                  new GenericParticlePacket(options, player.position().add(new Vec3(0.0, 0.5, 0.0)), velocity, true), (ServerPlayer)player
               );
            }

            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, player.getSoundSource(), 1.0F, 1.0F);
            Vec3 center = player.position();
            AABB damageArea = new AABB(center.subtract(2.0, 0.0, 2.0), center.add(2.0, 2.5, 2.0));
            List<LivingEntity> targets = player.level().getEntitiesOfClass(LivingEntity.class, damageArea);
            DamageSource damageSource = player.damageSources().mobAttack(player);

            for (LivingEntity target : targets) {
               if (target != player) {
                  target.hurt(damageSource, 30.0F);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.END && !event.player.level().isClientSide()) {
         Player player = event.player;
         if (isFullSetWorn(player)) {
            if (player.onGround() || player.isInWater()) {
               BlockPos playerPos = player.blockPosition();
               int frostWalkerLevel = 2;
               FrostWalkerEnchantment.onEntityMoved(player, player.level(), playerPos, frostWalkerLevel);
            }
         }
      }
   }

   public static boolean isFullSetWorn(Player player) {
      ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
      ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
      ItemStack leggings = player.getItemBySlot(EquipmentSlot.LEGS);
      ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
      return helmet.getItem() == ModItems.LEIVEKILTH_HELMET.get()
         && chestplate.getItem() == ModItems.LEIVEKILTH_CHESTPLATE.get()
         && leggings.getItem() == ModItems.LEIVEKILTH_LEGGINGS.get()
         && boots.getItem() == ModItems.LEIVEKILTH_BOOTS.get();
   }
}

package net.saksolm.monsterexpansion.event;

import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.custom.effect.ShockwaveEntity;
import net.saksolm.monsterexpansion.entity.custom.effect.SmashedGroundEffectEntity;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;
import net.saksolm.monsterexpansion.sounds.ModSounds;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class SkrytheSetBonusEvents {
   private static final ResourceLocation KNOCKBACK_RESISTANCE_UUID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "skrythe_set_bonus.knockback_resistance");

   @SubscribeEvent
   public static void onLivingFall(LivingFallEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && isFullSetWorn(player)) {
         float fallDistance = event.getDistance();
         float finalDistance = Mth.clamp(fallDistance, 0.0F, 100.0F);
         if (fallDistance > 10.0F) {
            spawnShockwave(player.position(), 0.0F, 180.0F, finalDistance / 5.0F + 5.0F, finalDistance * 1.2F, 10, player.level(), player);
            event.setDistance(4.0F);
            if (fallDistance > 50.0F) {
               player.level()
                  .playSound(
                     null,
                     player.getX(),
                     player.getY(),
                     player.getZ(),
                     (SoundEvent)ModSounds.GENERIC_LARGE_STOMP.get(),
                     player.getSoundSource(),
                     2.0F,
                     1.0F
                  );
               spawnSmashedGroundEffect(Vec3.ZERO, 5.0F, 100, player.level(), player);
               spawnGroundEffects(Vec3.ZERO, 5.0F, 10, 10, 5, player.level(), player);
               ModNetwork.sendToClientsTracking(new ScreenShakePacket(20, 5.0F), player);
               ModNetwork.sendToPlayer(new ScreenShakePacket(20, 5.0F), player);
            } else {
               player.level()
                  .playSound(
                     null, player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.SKRYTHE_LEG_STOMP.get(), player.getSoundSource(), 2.0F, 1.0F
                  );
               spawnSmashedGroundEffect(Vec3.ZERO, 2.0F, 100, player.level(), player);
               spawnGroundEffects(Vec3.ZERO, 2.0F, 5, 0, 1, player.level(), player);
            }
         } else {
            event.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public static void onLivingEquipmentChange(LivingEquipmentChangeEvent event) {
      if (event.getEntity() instanceof Player player) {
         AttributeInstance knockbackResistance = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
         if (knockbackResistance == null) {
            return;
         }

         if (isFullSetWorn(player)) {
            if (knockbackResistance.getModifier(KNOCKBACK_RESISTANCE_UUID) == null) {
               knockbackResistance.addTransientModifier(new AttributeModifier(KNOCKBACK_RESISTANCE_UUID, 4.0, Operation.ADD_VALUE));
            }
         } else {
            knockbackResistance.removeModifier(KNOCKBACK_RESISTANCE_UUID);
         }
      }
   }

   private static boolean isFullSetWorn(Player player) {
      ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
      ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
      ItemStack leggings = player.getItemBySlot(EquipmentSlot.LEGS);
      ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
      return helmet.getItem() == ModItems.SKRYTHE_HELMET.get()
         && chestplate.getItem() == ModItems.SKRYTHE_CHESTPLATE.get()
         && leggings.getItem() == ModItems.SKRYTHE_LEGGINGS.get()
         && boots.getItem() == ModItems.SKRYTHE_BOOTS.get();
   }

   public static void spawnShockwave(Vec3 spawnPos, float yaw, float pitch, float maxRadius, float damage, int lifetime, Level level, LivingEntity owner) {
      if (!level.isClientSide) {
         ShockwaveEntity shockwave = new ShockwaveEntity(level, spawnPos, owner, maxRadius, damage, lifetime);
         shockwave.setYRot(yaw);
         shockwave.setXRot(pitch);
         level.addFreshEntity(shockwave);
      }
   }

   public static void spawnSmashedGroundEffect(Vec3 offset, float radius, int duration, Level level, LivingEntity owner) {
      if (!level.isClientSide) {
         Vec3 rotatedOffset = offset.yRot(-owner.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = owner.position().add(rotatedOffset);
         List<BlockPos> blocks = new ArrayList<>();
         List<BlockState> states = new ArrayList<>();
         BlockPos center = BlockPos.containing(centerPos);

         for (BlockPos pos : BlockPos.betweenClosed(center.offset((int)(-radius), -3, (int)(-radius)), center.offset((int)radius, 3, (int)radius))) {
            if (pos.distSqr(center) <= (double)(radius * radius)) {
               MutableBlockPos groundPos = pos.mutable();

               while (level.getBlockState(groundPos).isAir() && groundPos.getY() > level.getMinBuildHeight()) {
                  groundPos.move(Direction.DOWN);
               }

               BlockState groundState = level.getBlockState(groundPos);
               if (groundState.isSolid() && !blocks.contains(groundPos)) {
                  blocks.add(groundPos.immutable());
                  states.add(groundState);
               }
            }
         }

         if (!blocks.isEmpty()) {
            SmashedGroundEffectEntity effect = new SmashedGroundEffectEntity(level, blocks, states, duration, radius);
            effect.setPos(centerPos);
            level.addFreshEntity(effect);
         }
      }
   }

   public static void spawnGroundEffects(Vec3 offset, float spawnRadius, int debrisCount, int dustCount, int bigDustCount, Level level, LivingEntity owner) {
      if (!level.isClientSide) {
         Vec3 rotatedOffset = offset.yRot(-owner.yBodyRot * (float) (Math.PI / 180.0));
         Vec3 centerPos = owner.position().add(rotatedOffset);

         for (int i = 0; i < debrisCount; i++) {
            double angle = owner.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = owner.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               DebrisParticleOptions options = new DebrisParticleOptions(groundState);
               double velX = (owner.getRandom().nextDouble() - 0.5) * 0.8;
               double velY = owner.getRandom().nextDouble() * 0.8;
               double velZ = (owner.getRandom().nextDouble() - 0.5) * 0.8;
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, new Vec3(velX, velY, velZ), true), owner);
               ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, Vec3.ZERO, true), (ServerPlayer)owner);
            }
         }

         for (int ix = 0; ix < dustCount; ix++) {
            double angle = owner.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = owner.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               DustParticleOptions options = new DustParticleOptions(groundState);
               double velX = (owner.getRandom().nextDouble() - 0.5) * 0.15;
               double velY = owner.getRandom().nextDouble() * 0.15;
               double velZ = (owner.getRandom().nextDouble() - 0.5) * 0.15;
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, new Vec3(velX, velY, velZ), true), owner);
               ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, Vec3.ZERO, true), (ServerPlayer)owner);
            }
         }

         for (int ixx = 0; ixx < bigDustCount; ixx++) {
            double angle = owner.getRandom().nextDouble() * 2.0 * Math.PI;
            double distance = owner.getRandom().nextDouble() * (double)spawnRadius;
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            Vec3 particleSpawnPos = centerPos.add(offsetX, 0.2, offsetZ);
            BlockPos groundPos = BlockPos.containing(particleSpawnPos).below();
            BlockState groundState = level.getBlockState(groundPos);
            if (!groundState.isAir()) {
               BigDustParticleOptions options = new BigDustParticleOptions(groundState);
               ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, particleSpawnPos, Vec3.ZERO, true), owner);
               ModNetwork.sendToPlayer(new GenericParticlePacket(options, particleSpawnPos, Vec3.ZERO, true), (ServerPlayer)owner);
            }
         }
      }
   }
}

package net.saksolm.monsterexpansion.event;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.item.ModItems;

@EventBusSubscriber(
   bus = Bus.FORGE
)
public class RakothSetBonusEvents {
   private static final String SPRINT_TAG = "RakothSprintTicks";
   private static final int ACTIVATION_TIME = 40;
   private static final UUID STEP_ASSIST_ID = UUID.fromString("a25d84d7-1337-4a0f-9024-0000000abcde");

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.END && !event.player.level().isClientSide()) {
         Player player = event.player;
         AttributeInstance stepAttribute = player.getAttribute((Attribute)ForgeMod.STEP_HEIGHT_ADDITION.get());
         if (hasFullRakothSet(player)) {
            if (stepAttribute != null && stepAttribute.getModifier(STEP_ASSIST_ID) == null) {
               stepAttribute.addTransientModifier(new AttributeModifier(STEP_ASSIST_ID, "Rakoth Step Assist", 0.6, Operation.ADDITION));
            }

            if (player.isSprinting()) {
               int currentTicks = player.getPersistentData().getInt("RakothSprintTicks");
               player.getPersistentData().putInt("RakothSprintTicks", currentTicks + 1);
               if (currentTicks == 40) {
                  player.level()
                     .playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.PLAYERS, 1.0F, 0.5F);
               }

               if (currentTicks >= 40) {
                  ((ServerLevel)player.level())
                     .sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.3, 0.5, 0.3, 0.05);
               }
            } else if (player.getPersistentData().getInt("RakothSprintTicks") > 0) {
               player.getPersistentData().putInt("RakothSprintTicks", 0);
            }
         } else {
            if (player.getPersistentData().getInt("RakothSprintTicks") > 0) {
               player.getPersistentData().putInt("RakothSprintTicks", 0);
            }

            if (stepAttribute != null && stepAttribute.getModifier(STEP_ASSIST_ID) != null) {
               stepAttribute.removeModifier(STEP_ASSIST_ID);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLivingAttack(LivingAttackEvent event) {
      if (event.getEntity() instanceof Player player
         && !player.level().isClientSide()
         && hasFullRakothSet(player)
         && player.getPersistentData().getInt("RakothSprintTicks") >= 40) {
         DamageSource source = event.getSource();
         if (source.isIndirect() || source.getDirectEntity() instanceof Projectile) {
            event.setCanceled(true);
            Entity projectile = source.getDirectEntity();
            if (projectile != null) {
               Vec3 motion = projectile.getDeltaMovement();
               projectile.setDeltaMovement(
                  motion.scale(-0.5).add((player.getRandom().nextDouble() - 0.5) * 0.2, 0.2, (player.getRandom().nextDouble() - 0.5) * 0.2)
               );
               projectile.setYRot(player.getYRot());
            }

            player.level()
               .playSound(
                  null,
                  player.getX(),
                  player.getY(),
                  player.getZ(),
                  SoundEvents.ANVIL_LAND,
                  SoundSource.PLAYERS,
                  0.5F,
                  1.5F + player.getRandom().nextFloat() * 0.5F
               );
         }
      }
   }

   private static boolean hasFullRakothSet(Player player) {
      return player.getItemBySlot(EquipmentSlot.HEAD).is((Item)ModItems.RAKOTH_HELMET.get())
         && player.getItemBySlot(EquipmentSlot.CHEST).is((Item)ModItems.RAKOTH_CHESTPLATE.get())
         && player.getItemBySlot(EquipmentSlot.LEGS).is((Item)ModItems.RAKOTH_LEGGINGS.get())
         && player.getItemBySlot(EquipmentSlot.FEET).is((Item)ModItems.RAKOTH_BOOTS.get());
   }
}

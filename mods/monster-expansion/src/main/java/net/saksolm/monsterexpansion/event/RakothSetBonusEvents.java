package net.saksolm.monsterexpansion.event;

import net.saksolm.monsterexpansion.item.armor.MonsterArmorSets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   bus = Bus.GAME
)
public class RakothSetBonusEvents {
   private static final String SPRINT_TAG = "RakothSprintTicks";
   private static final int ACTIVATION_TIME = 40;
   private static final ResourceLocation STEP_ASSIST_ID = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rakoth_set_bonus.step_assist");

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post event) {
      if (!event.getEntity().level().isClientSide()) {
         Player player = event.getEntity();
         AttributeInstance stepAttribute = player.getAttribute(Attributes.STEP_HEIGHT);
         if (hasFullRakothSet(player)) {
            if (stepAttribute != null && stepAttribute.getModifier(STEP_ASSIST_ID) == null) {
               stepAttribute.addTransientModifier(new AttributeModifier(STEP_ASSIST_ID, 0.6, Operation.ADD_VALUE));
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
   public static void onLivingAttack(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof Player player
         && !player.level().isClientSide()
         && hasFullRakothSet(player)
         && player.getPersistentData().getInt("RakothSprintTicks") >= 40) {
         DamageSource source = event.getSource();
         if (!source.isDirect() || source.getDirectEntity() instanceof Projectile) {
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

   /** Every armour slot wears a piece of the set (its tag, so Exile Tinkers' prefab pieces count too, exilecraft #1470). */
   private static boolean hasFullRakothSet(Player player) {
      return MonsterArmorSets.worn(player, MonsterArmorSets.RAKOTH);
   }
}

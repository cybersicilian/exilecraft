package net.saksolm.monsterexpansion.event;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.data.ArmorDataManager;
import net.saksolm.monsterexpansion.data.MonsterRefManager;
import net.saksolm.monsterexpansion.data.MonsterologyDataManager;
import net.saksolm.monsterexpansion.data.QuestDataManager;
import net.saksolm.monsterexpansion.data.WeaponDataManager;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.item.ActionWeaponItem;
import net.saksolm.monsterexpansion.item.MonsterWeapons;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class ForgeServerEvents {
   @SubscribeEvent
   public static void onServerPlayerTick(PlayerTickEvent.Post event) {
      if (!event.getEntity().level().isClientSide) {
         Optional.ofNullable(event.getEntity().getCapability(ModCapabilities.ACTION_ANIMATOR)).ifPresent(cap -> {
            if (cap.isPlaying()) {
               ResourceLocation animId = cap.getAnimationID();
               int maxTicks = cap.getLength();
               int currentTick = Math.max(0, maxTicks - cap.getTimer());
               float timeInSeconds = (float)currentTick / 20.0F;
               cap.updateServerAnimationState(animId, timeInSeconds);
            }
         });
      }
   }

   @SubscribeEvent
   public static void onPlayerHurt(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof ServerPlayer) {
         ServerPlayer player = (ServerPlayer)event.getEntity();
         if (MonsterWeapons.of(player.getMainHandItem()) instanceof ActionWeaponItem weapon) {
            Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> {
               if (state.getCurrentAction().equals("TACKLE") && state.getCustomData().getBoolean("TackleIframe")) {
                  state.getCustomData().putBoolean("TackleDodge", true);
                  event.setCanceled(true);
               }

               if (state.getCurrentAction().equals("COUNTERING") && state.getCustomData().getBoolean("CounterIframe")) {
                  event.setCanceled(true);
               }
            });
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void onAttackEntity(AttackEntityEvent event) {
      Player player = event.getEntity();
      ItemStack main = player.getMainHandItem();
      if (MonsterWeapons.of(main) instanceof ActionWeaponItem weapon) {
         Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> {
            if (weapon.shouldBlockInput(state.getCurrentAction())) {
               event.setCanceled(true);
            }
         });
      }

      if (!event.isCanceled()) {
         Optional.ofNullable(player.getCapability(ModCapabilities.ROLL_DATA)).ifPresent(cap -> {
            if (cap.isRolling()) {
               event.setCanceled(true);
            }
         });
         if (!event.isCanceled()) {
            if (player.hasEffect(ModEffects.DISCOMBOBULATED)) {
               event.setCanceled(true);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onAddReloadListeners(AddReloadListenerEvent event) {
      event.addListener(WeaponDataManager.INSTANCE);
      event.addListener(ArmorDataManager.INSTANCE);
      event.addListener(MonsterRefManager.INSTANCE);
      event.addListener(QuestDataManager.INSTANCE);
      event.addListener(MonsterologyDataManager.INSTANCE);
   }
}

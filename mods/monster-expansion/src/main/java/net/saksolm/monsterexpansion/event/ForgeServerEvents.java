package net.saksolm.monsterexpansion.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.data.ArmorDataManager;
import net.saksolm.monsterexpansion.data.MonsterRefManager;
import net.saksolm.monsterexpansion.data.MonsterologyDataManager;
import net.saksolm.monsterexpansion.data.QuestDataManager;
import net.saksolm.monsterexpansion.data.WeaponDataManager;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.item.ActionWeaponItem;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.FORGE
)
public class ForgeServerEvents {
   @SubscribeEvent
   public static void onServerPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.END && !event.player.level().isClientSide) {
         event.player.getCapability(ModCapabilities.ACTION_ANIMATOR).ifPresent(cap -> {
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
   public static void onPlayerHurt(LivingAttackEvent event) {
      if (event.getEntity() instanceof ServerPlayer) {
         ServerPlayer player = (ServerPlayer)event.getEntity();
         if (player.getMainHandItem().getItem() instanceof ActionWeaponItem weapon) {
            player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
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
      if (main.getItem() instanceof ActionWeaponItem weapon) {
         player.getCapability(ModCapabilities.WEAPON_ACTION_STATE).ifPresent(state -> {
            if (weapon.shouldBlockInput(state.getCurrentAction())) {
               event.setCanceled(true);
            }
         });
      }

      if (!event.isCanceled()) {
         player.getCapability(ModCapabilities.ROLL_DATA).ifPresent(cap -> {
            if (cap.isRolling()) {
               event.setCanceled(true);
            }
         });
         if (!event.isCanceled()) {
            if (player.hasEffect((MobEffect)ModEffects.DISCOMBOBULATED.get())) {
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

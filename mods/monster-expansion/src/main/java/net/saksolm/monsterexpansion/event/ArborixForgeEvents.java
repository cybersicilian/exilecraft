package net.saksolm.monsterexpansion.event;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.GAME
)
public class ArborixForgeEvents {
   @SubscribeEvent
   public static void onPlayerSuffocate(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof Player player && player.getVehicle() instanceof ArborixEntity && event.getSource().is(DamageTypes.IN_WALL)) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onLivingAttack(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof Player player && player.getVehicle() instanceof ArborixEntity arborix) {
         if (event.getSource().is(DamageTypeTags.BYPASSES_ARMOR) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
         }

         event.setCanceled(true);
         if (!player.level().isClientSide()) {
            arborix.absorbDamage(event.getAmount(), event.getSource());
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerClone(Clone event) {
      if (event.isWasDeath()) {
         CompoundTag originalData = event.getOriginal().getPersistentData();
         CompoundTag newData = event.getEntity().getPersistentData();
         if (originalData.contains("ArborixLastDim")) {
            newData.putString("ArborixLastDim", originalData.getString("ArborixLastDim"));
         }

         if (originalData.contains("ArborixLastPos")) {
            newData.putLong("ArborixLastPos", originalData.getLong("ArborixLastPos"));
         }

         if (originalData.contains("KobekoLastDim")) {
            newData.putString("KobekoLastDim", originalData.getString("KobekoLastDim"));
         }

         if (originalData.contains("KobekoLastPos")) {
            newData.putLong("KobekoLastPos", originalData.getLong("KobekoLastPos"));
         }
      }
   }
}

package net.saksolm.monsterexpansion.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.damagesource.EpicFightDamageTypeTags;

public class EpicFightCompat {
   private static final MobEffect STUN_IMMUNITY = (MobEffect)ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation("epicfight", "stun_immunity"));

   public static void registerCompat() {
      if (ModList.get().isLoaded("epicfight")) {
         MinecraftForge.EVENT_BUS.register(MixinPreventStun.class);
      }
   }

   @SubscribeEvent
   public static void onLivingTick(LivingTickEvent event) {
      if (STUN_IMMUNITY != null) {
         if (event.getEntity() instanceof SkrytheEntity skrythe && !skrythe.hasEffect(STUN_IMMUNITY)) {
            skrythe.addEffect(new MobEffectInstance(STUN_IMMUNITY, 40, 0, false, false, false));
         }
      }
   }

   public static DamageSource addGuardPuncture(DamageSource source) {
      EpicFightDamageSource epicFightSource;
      if (source instanceof EpicFightDamageSource efSource) {
         epicFightSource = efSource;
      } else {
         epicFightSource = new EpicFightDamageSource(source);
      }

      epicFightSource.addRuntimeTag(EpicFightDamageTypeTags.GUARD_PUNCTURE);
      return epicFightSource;
   }

   public static DamageSource addDodgeBypass(DamageSource source) {
      EpicFightDamageSource epicFightSource;
      if (source instanceof EpicFightDamageSource efSource) {
         epicFightSource = efSource;
      } else {
         epicFightSource = new EpicFightDamageSource(source);
      }

      epicFightSource.addRuntimeTag(EpicFightDamageTypeTags.BYPASS_DODGE);
      return epicFightSource;
   }

   public static DamageSource createGuardBreakDamageSource(LivingEntity attacker) {
      DamageSource vanillaSource = attacker.damageSources().mobAttack(attacker);
      EpicFightDamageSource epicFightSource = new EpicFightDamageSource(vanillaSource);
      float impact = 100.0F;
      epicFightSource.setBaseImpact(impact);
      return epicFightSource;
   }
}

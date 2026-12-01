package net.saksolm.monsterexpansion.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEffects {
   public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, "monsterexpansion");
   public static final RegistryObject<MobEffect> BLINDED = MOB_EFFECTS.register("blinded", () -> new BlindedEffect(MobEffectCategory.HARMFUL, 14544639));
   public static final RegistryObject<MobEffect> BLEEDING = MOB_EFFECTS.register("bleeding", () -> new BleedingEffect(MobEffectCategory.HARMFUL, 9506832));
   public static final RegistryObject<MobEffect> DISCOMBOBULATED = MOB_EFFECTS.register(
      "discombobulated", () -> new RoarStunEffect(MobEffectCategory.HARMFUL, 13619151)
   );
   public static final RegistryObject<MobEffect> STUNNED = MOB_EFFECTS.register("stunned", () -> new StunnedEffect(MobEffectCategory.HARMFUL, 16767557));
   public static final RegistryObject<MobEffect> FROSTVEIN = MOB_EFFECTS.register("frostvein", () -> new FrostveinEffect(MobEffectCategory.HARMFUL, 8507348));
   public static final RegistryObject<MobEffect> LETHARGY = MOB_EFFECTS.register("lethargy", () -> new LethargyEffect(MobEffectCategory.HARMFUL, 16766720));
   public static final RegistryObject<MobEffect> CLOAKED = MOB_EFFECTS.register("cloaked", () -> new CloakedEffect(MobEffectCategory.BENEFICIAL, 9989600));
   public static final RegistryObject<MobEffect> CLOAKED_COOLDOWN = MOB_EFFECTS.register(
      "cloaked_cooldown", () -> new CloakedCooldownEffect(MobEffectCategory.NEUTRAL, 4928622)
   );
   public static final RegistryObject<MobEffect> FLAREVEIN = MOB_EFFECTS.register("flarevein", () -> new FlareveinEffect(MobEffectCategory.HARMFUL, 16738816));

   public static void register(IEventBus eventBus) {
      MOB_EFFECTS.register(eventBus);
   }
}

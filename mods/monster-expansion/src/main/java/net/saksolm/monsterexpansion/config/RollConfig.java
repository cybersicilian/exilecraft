package net.saksolm.monsterexpansion.config;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.event.config.ModConfigEvent;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.MOD
)
public class RollConfig {
   private static final Builder BUILDER = new Builder();
   private static final BooleanValue ENABLE_ROLL_SPEC = BUILDER.comment("Whether the roll ability is enabled.").define("enable_roll", true);
   private static final IntValue ROLL_COOLDOWN_SPEC = BUILDER.comment("Cooldown in ticks (20 ticks = 1 second).").defineInRange("roll_cooldown", 40, 0, 1000);
   private static final DoubleValue ROLL_SPEED_SPEC = BUILDER.comment("Velocity strength of the roll.").defineInRange("roll_speed", 1.0, 0.1, 2.0);
   public static final ForgeConfigSpec SPEC = BUILDER.build();
   public static boolean enableRoll = true;
   public static int rollCooldown = 40;
   public static double rollSpeed = 1.0;

   @SubscribeEvent
   public static void onModConfigEvent(ModConfigEvent event) {
      if (event.getConfig().getSpec() == SPEC) {
         enableRoll = (Boolean)ENABLE_ROLL_SPEC.get();
         rollCooldown = (Integer)ROLL_COOLDOWN_SPEC.get();
         rollSpeed = (Double)ROLL_SPEED_SPEC.get();
      }
   }

   static {
      BUILDER.push("Roll Mechanics");
      BUILDER.pop();
   }
}

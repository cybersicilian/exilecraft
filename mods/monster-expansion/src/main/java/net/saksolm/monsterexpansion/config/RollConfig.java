package net.saksolm.monsterexpansion.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.config.ModConfigEvent;

@EventBusSubscriber(
   modid = "monsterexpansion",
   bus = Bus.MOD
)
public class RollConfig {
   private static final Builder BUILDER = new Builder();
   private static final BooleanValue ENABLE_ROLL_SPEC = BUILDER.comment("Whether the roll ability is enabled.").define("enable_roll", true);
   private static final IntValue ROLL_COOLDOWN_SPEC = BUILDER.comment("Cooldown in ticks (20 ticks = 1 second).").defineInRange("roll_cooldown", 40, 0, 1000);
   private static final DoubleValue ROLL_SPEED_SPEC = BUILDER.comment("Velocity strength of the roll.").defineInRange("roll_speed", 1.0, 0.1, 2.0);
   public static final ModConfigSpec SPEC = BUILDER.build();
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

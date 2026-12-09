package net.saksolm.monsterexpansion.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;

public class ModConfig {
   public static final ModConfigSpec SERVER_SPEC;
   public static final ModConfig.Server SERVER;
   public static final ModConfigSpec CLIENT_SPEC;
   public static final ModConfig.Client CLIENT;

   static {
      Builder builder = new Builder();
      SERVER = new ModConfig.Server(builder);
      SERVER_SPEC = builder.build();
      Builder clientBuilder = new Builder();
      CLIENT = new ModConfig.Client(clientBuilder);
      CLIENT_SPEC = clientBuilder.build();
   }

   public static class Client {
      public final BooleanValue QUEST_HUD_ON_RIGHT;
      public final BooleanValue SHOW_DAMAGE_INDICATORS;

      Client(Builder builder) {
         builder.comment("Client-side HUD settings.").push("hud");
         this.QUEST_HUD_ON_RIGHT = builder.comment("Ignored in Exilecraft: the quest HUD stays on the left, since the top right is the quest tracker's (#2711).")
            .define("questHudOnRight", false);
         this.SHOW_DAMAGE_INDICATORS = builder.comment("Show floating damage number indicators when you hit a monster.").define("showDamageIndicators", true);
         builder.pop();
      }
   }

   public static class GeneralConfig {
      public final DoubleValue MAX_HEALTH;
      public final DoubleValue ATTACK_DAMAGE;

      GeneralConfig(Builder builder) {
         builder.comment(
               "Settings for all the monsters. Changes done here affect all the monsters. These also stack with individual multipliers so keep that in mind."
            )
            .push("general");
         this.MAX_HEALTH = builder.comment("Maximum health multiplier. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("maxHealthMultiplier", 1.0, 0.0, 1000.0);
         this.ATTACK_DAMAGE = builder.comment("Attack damage multiplier. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("attackDamageMultiplier", 1.0, 0.0, 1000.0);
         builder.pop();
      }
   }

   public static class IgnathosConfig {
      public final DoubleValue MAX_HEALTH;
      public final DoubleValue ATTACK_DAMAGE;

      IgnathosConfig(Builder builder) {
         builder.comment("Settings for the Ignathos.").push("general");
         this.MAX_HEALTH = builder.comment("Maximum health multiplier for the Ignathos. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("maxHealthMultiplier", 1.0, 0.0, 1000.0);
         this.ATTACK_DAMAGE = builder.comment("Attack damage multiplier for the Ignathos. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("attackDamageMultiplier", 1.0, 0.0, 1000.0);
         builder.pop();
      }
   }

   public static class LeivekilthConfig {
      public final DoubleValue MAX_HEALTH;
      public final DoubleValue ATTACK_DAMAGE;

      LeivekilthConfig(Builder builder) {
         builder.comment("Settings for the Leivekilth.").push("general");
         this.MAX_HEALTH = builder.comment("Maximum health multiplier for the Leivekilth. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("maxHealthMultiplier", 1.0, 0.0, 1000.0);
         this.ATTACK_DAMAGE = builder.comment("Attack damage multiplier for the Leivekilth. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("attackDamageMultiplier", 1.0, 0.0, 1000.0);
         builder.pop();
      }
   }

   public static class RakothConfig {
      public final DoubleValue MAX_HEALTH;
      public final DoubleValue ATTACK_DAMAGE;

      RakothConfig(Builder builder) {
         builder.comment("Settings for the Rakoth.").push("general");
         this.MAX_HEALTH = builder.comment("Maximum health multiplier for the Rakoth. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("maxHealthMultiplier", 1.0, 0.0, 1000.0);
         this.ATTACK_DAMAGE = builder.comment("Attack damage multiplier for the Rakoth. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("attackDamageMultiplier", 1.0, 0.0, 1000.0);
         builder.pop();
      }
   }

   public static class RhyzaConfig {
      public final DoubleValue MAX_HEALTH;
      public final DoubleValue ATTACK_DAMAGE;

      RhyzaConfig(Builder builder) {
         builder.comment("Settings for the Rhyza.").push("general");
         this.MAX_HEALTH = builder.comment("Maximum health multiplier for the Rhyza. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("maxHealthMultiplier", 1.0, 0.0, 1000.0);
         this.ATTACK_DAMAGE = builder.comment("Attack damage multiplier for the Rhyza. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("attackDamageMultiplier", 1.0, 0.0, 1000.0);
         builder.pop();
      }
   }

   public static class Server {
      public final ModConfig.GeneralConfig GENERAL;
      public final ModConfig.IgnathosConfig IGNATHOS;
      public final ModConfig.SkrytheConfig SKRYTHE;
      public final ModConfig.RhyzaConfig RHYZA;
      public final ModConfig.LeivekilthConfig LEIVEKILTH;
      public final ModConfig.RakothConfig RAKOTH;

      Server(Builder builder) {
         builder.push("general_stats");
         this.GENERAL = new ModConfig.GeneralConfig(builder);
         builder.pop();
         builder.push("ignathos_stats");
         this.IGNATHOS = new ModConfig.IgnathosConfig(builder);
         builder.pop();
         builder.push("skrythe_stats");
         this.SKRYTHE = new ModConfig.SkrytheConfig(builder);
         builder.pop();
         builder.push("rhyza_stats");
         this.RHYZA = new ModConfig.RhyzaConfig(builder);
         builder.pop();
         builder.push("rakoth_stats");
         this.RAKOTH = new ModConfig.RakothConfig(builder);
         builder.pop();
         builder.push("leivekilth_stats");
         this.LEIVEKILTH = new ModConfig.LeivekilthConfig(builder);
         builder.pop();
      }
   }

   public static class SkrytheConfig {
      public final DoubleValue MAX_HEALTH;
      public final DoubleValue ATTACK_DAMAGE;

      SkrytheConfig(Builder builder) {
         builder.comment("Settings for the Skrythe.").push("general");
         this.MAX_HEALTH = builder.comment("Maximum health multiplier for the Skrythe. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("maxHealthMultiplier", 1.0, 0.0, 1000.0);
         this.ATTACK_DAMAGE = builder.comment("Attack damage multiplier for the Skrythe. (eg. 2 to double it, 0.5 to halve it)")
            .defineInRange("attackDamageMultiplier", 1.0, 0.0, 1000.0);
         builder.pop();
      }
   }
}

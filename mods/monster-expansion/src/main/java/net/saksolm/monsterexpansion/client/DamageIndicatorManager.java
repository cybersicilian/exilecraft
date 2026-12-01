package net.saksolm.monsterexpansion.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.config.ModConfig;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public class DamageIndicatorManager {
   public static final int LIFETIME_TICKS = 50;
   private static final int MAX_ENTRIES = 40;
   private static final List<DamageIndicatorManager.DamageIndicatorEntry> ENTRIES = new ArrayList<>();
   private static final Random RANDOM = new Random();

   public static void add(float rawDamage, float elemDamage, DamageTypes.ElementType elemType, float rawHz, Vec3 worldPos) {
      if ((Boolean)ModConfig.CLIENT.SHOW_DAMAGE_INDICATORS.get()) {
         if (ENTRIES.size() >= 40) {
            ENTRIES.remove(0);
         }

         float driftX = (RANDOM.nextFloat() - 0.5F) * 0.6F;
         ENTRIES.add(new DamageIndicatorManager.DamageIndicatorEntry(rawDamage, elemDamage, elemType, rawHz, worldPos, driftX));
      }
   }

   public static void tick() {
      Iterator<DamageIndicatorManager.DamageIndicatorEntry> iter = ENTRIES.iterator();

      while (iter.hasNext()) {
         DamageIndicatorManager.DamageIndicatorEntry e = iter.next();
         e.age++;
         if (e.age >= 50) {
            iter.remove();
         }
      }
   }

   public static List<DamageIndicatorManager.DamageIndicatorEntry> getEntries() {
      return ENTRIES;
   }

   public static class DamageIndicatorEntry {
      public final int rawDamage;
      public final int elemDamage;
      public final DamageTypes.ElementType elemType;
      public final float rawHz;
      public final Vec3 worldPos;
      public final float driftX;
      public int age;

      public DamageIndicatorEntry(float rawDamage, float elemDamage, DamageTypes.ElementType elemType, float rawHz, Vec3 worldPos, float driftX) {
         this.rawDamage = Math.round(rawDamage);
         this.elemDamage = Math.round(elemDamage);
         this.elemType = elemType;
         this.rawHz = rawHz;
         this.worldPos = worldPos;
         this.driftX = driftX;
      }
   }
}

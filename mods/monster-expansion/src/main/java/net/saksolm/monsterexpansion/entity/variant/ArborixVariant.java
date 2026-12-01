package net.saksolm.monsterexpansion.entity.variant;

import java.util.Arrays;
import java.util.Comparator;

public enum ArborixVariant {
   ORANGE(0),
   OCEAN(1),
   RED(2),
   TIGER(3),
   CANDY(4),
   PALE(5),
   GRIM(6),
   BERRY(7),
   ACID(8),
   LAVENDER(9);

   private static final ArborixVariant[] BY_ID = Arrays.stream(values()).sorted(Comparator.comparingInt(ArborixVariant::getId)).toArray(ArborixVariant[]::new);
   private final int id;

   private ArborixVariant(int id) {
      this.id = id;
   }

   public int getId() {
      return this.id;
   }

   public static ArborixVariant getById(int id) {
      return BY_ID[id % BY_ID.length];
   }
}

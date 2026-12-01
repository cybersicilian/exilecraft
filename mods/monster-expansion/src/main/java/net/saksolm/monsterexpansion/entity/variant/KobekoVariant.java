package net.saksolm.monsterexpansion.entity.variant;

import java.util.Arrays;
import java.util.Comparator;

public enum KobekoVariant {
   BLUE(0),
   LIME(1),
   STRAWBERRY(2),
   PALE(3),
   LEMON(4),
   DESERT(5),
   NIGHT(6),
   STRAY(7),
   OCEAN(8),
   LEAF(9);

   private static final KobekoVariant[] BY_ID = Arrays.stream(values()).sorted(Comparator.comparingInt(KobekoVariant::getId)).toArray(KobekoVariant[]::new);
   private final int id;

   private KobekoVariant(int id) {
      this.id = id;
   }

   public int getId() {
      return this.id;
   }

   public static KobekoVariant getById(int id) {
      return BY_ID[id % BY_ID.length];
   }
}

package net.saksolm.monsterexpansion.item;

public interface IArborixCosmetic {
   IArborixCosmetic.CosmeticSlot getCosmeticSlot();

   public static enum CosmeticSlot {
      HEAD,
      CHEST,
      TAIL;
   }
}

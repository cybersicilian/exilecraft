package net.saksolm.monsterexpansion.item;

public interface IKobekoArmor {
   IKobekoArmor.ArmorSlot getArmorType();

   int getDefense();

   public static enum ArmorSlot {
      HELMET,
      CHESTPLATE;
   }
}

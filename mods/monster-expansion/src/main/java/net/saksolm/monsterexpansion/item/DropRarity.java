package net.saksolm.monsterexpansion.item;

public enum DropRarity {
   COMMON(3881787, 3881787, -1, "tooltip.monsterexpansion.drop_rarity.common"),
   UNCOMMON(3881787, 3099190, -1, "tooltip.monsterexpansion.drop_rarity.uncommon"),
   RARE(3877186, 6500989, 6699133, "tooltip.monsterexpansion.drop_rarity.rare"),
   TAIL(3881787, 4278831, -1, "tooltip.monsterexpansion.drop_rarity.tail");

   private final int descriptionColor;
   private final int rarityColor;
   private final int nameColor;
   private final String translationKey;

   private DropRarity(int descriptionColor, int rarityColor, int nameColor, String translationKey) {
      this.descriptionColor = descriptionColor;
      this.rarityColor = rarityColor;
      this.nameColor = nameColor;
      this.translationKey = translationKey;
   }

   public int getDescriptionColor() {
      return this.descriptionColor;
   }

   public int getRarityColor() {
      return this.rarityColor;
   }

   public int getNameColor() {
      return this.nameColor;
   }

   public boolean hasNameColor() {
      return this.nameColor != -1;
   }

   public String getTranslationKey() {
      return this.translationKey;
   }
}

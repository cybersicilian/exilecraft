package net.saksolm.monsterexpansion.screen.entry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.saksolm.monsterexpansion.screen.page.DropsPage;
import net.saksolm.monsterexpansion.screen.page.EcologyPage;
import net.saksolm.monsterexpansion.screen.page.IPage;
import net.saksolm.monsterexpansion.screen.page.PhysiologyPage;

public class MonsterEntry {
   public final Component name;
   public final ResourceLocation entityId;
   public final ResourceLocation smallIcon;
   public final ResourceLocation largeIcon;
   public final List<IPage> detailPages;
   public int threatLevel;
   public boolean hasElementalEffectiveness;
   public boolean hasHitzones;
   public int iconX;
   public int iconY;
   public int iconSize;

   public MonsterEntry(Component name, ResourceLocation entityId, ResourceLocation smallIcon, ResourceLocation largeIcon) {
      this.name = name;
      this.entityId = entityId;
      this.smallIcon = smallIcon;
      this.largeIcon = largeIcon;
      this.detailPages = new ArrayList<>();
   }

   public void buildPages(
      Font font,
      Component lore,
      Component monsterName,
      Component monsterTitle,
      Component monsterType,
      int threatLevel,
      int loreWidth,
      int loreHeight,
      ResourceLocation biomeTag,
      EntityType<?> entityType,
      boolean hasElementalEffectiveness,
      boolean hasHitzones,
      ResourceLocation silhouetteTexture,
      ResourceLocation hitzoneTexture,
      int iceEffectiveness,
      int fireEffectiveness,
      List<DropEntry> drops,
      Component fightingTips
   ) {
      this.threatLevel = threatLevel;
      this.hasElementalEffectiveness = hasElementalEffectiveness;
      this.hasHitzones = hasHitzones;
      this.detailPages
         .add(new EcologyPage(lore, this.largeIcon, monsterName, monsterTitle, monsterType, threatLevel, font, loreWidth, loreHeight, biomeTag, entityType));
      this.detailPages.add(new PhysiologyPage(monsterName, monsterTitle, hasHitzones, silhouetteTexture, hitzoneTexture, iceEffectiveness, fireEffectiveness));
      this.detailPages.add(new DropsPage(drops, monsterName, monsterTitle, font, loreWidth, loreHeight, fightingTips));
   }

   public void setPosition(int x, int y, int size) {
      this.iconX = x;
      this.iconY = y;
      this.iconSize = size;
   }

   public boolean isMouseOverIcon(double pMouseX, double pMouseY) {
      return pMouseX >= (double)this.iconX
         && pMouseX <= (double)(this.iconX + this.iconSize)
         && pMouseY >= (double)this.iconY
         && pMouseY <= (double)(this.iconY + this.iconSize);
   }
}

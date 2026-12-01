package net.saksolm.monsterexpansion.screen.page;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public interface IPage {
   Component getTabName();

   ResourceLocation getTabTexture();

   int getTabTextureWidth();

   int getTabTextureHeight();

   int getTabOffsetX();

   int getTabOffsetY();

   default int getTabWidth() {
      return this.getTabTextureWidth();
   }

   default int getTabHeight() {
      return this.getTabTextureHeight() / 2;
   }

   default void renderTab(GuiGraphics guiGraphics, Font font, int x, int y, boolean isSelected, int mouseX, int mouseY) {
      ResourceLocation tex = this.getTabTexture();
      int tw = this.getTabTextureWidth();
      int th = this.getTabTextureHeight();
      int stateH = th / 2;
      int vOffset = isSelected ? 0 : stateH;
      guiGraphics.blit(tex, x, y, 0.0F, (float)vOffset, tw, stateH, tw, th);
   }

   void renderPage(GuiGraphics var1, Font var2, int var3, int var4, int var5, int var6);

   void mouseClicked(double var1, double var3, int var5);

   boolean mouseScrolled(double var1, double var3, double var5);
}

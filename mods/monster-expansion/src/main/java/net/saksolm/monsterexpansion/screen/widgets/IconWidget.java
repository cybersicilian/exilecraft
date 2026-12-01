package net.saksolm.monsterexpansion.screen.widgets;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class IconWidget extends ClickableWidget {
   private final ResourceLocation texture;
   private final Component tooltip;
   private final Runnable onClick;
   private final Font font;
   private final int u;
   private final int v;
   private final int textureWidth;
   private final int textureHeight;

   public IconWidget(int pX, int pY, int pWidth, int pHeight, ResourceLocation pTexture, Component pTooltip, Font pFont, Runnable pOnClick) {
      super(pX, pY, pWidth, pHeight);
      this.texture = pTexture;
      this.tooltip = pTooltip;
      this.font = pFont;
      this.onClick = pOnClick;
      this.u = 0;
      this.v = 0;
      this.textureWidth = pWidth;
      this.textureHeight = pHeight;
   }

   @Override
   public void render(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
      pGuiGraphics.blit(this.texture, this.x, this.y, (float)this.u, (float)this.v, this.width, this.height, this.textureWidth, this.textureHeight);
      boolean isHovering = this.isMouseOver((double)pMouseX, (double)pMouseY);
      if (isHovering) {
         pGuiGraphics.fill(this.x, this.y, this.x + this.width, this.y + this.height, -2130706433);
         pGuiGraphics.renderTooltip(this.font, this.tooltip, pMouseX, pMouseY);
      }
   }

   @Override
   public boolean mouseClicked(double pMouseX, double pMouseY, int pButton) {
      if (pButton == 0 && this.isMouseOver(pMouseX, pMouseY)) {
         this.onClick.run();
         return true;
      } else {
         return false;
      }
   }
}

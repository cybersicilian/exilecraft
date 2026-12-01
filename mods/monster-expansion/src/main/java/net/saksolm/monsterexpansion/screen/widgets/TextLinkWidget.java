package net.saksolm.monsterexpansion.screen.widgets;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class TextLinkWidget extends ClickableWidget {
   private final Font font;
   private final Component message;
   private final Runnable onClick;
   private final boolean isTab;
   private final BooleanSupplier isSelected;
   private final int LINK_COLOR = 255;
   private final int HOVER_COLOR = 8913151;
   private final int SELECTED_TAB_COLOR = 0;
   private final int TAB_COLOR = 5592405;

   public TextLinkWidget(int pX, int pY, Component pMessage, Font pFont, Runnable pOnClick) {
      super(pX, pY, pFont.width(pMessage), 9);
      this.font = pFont;
      this.message = pMessage;
      this.onClick = pOnClick;
      this.isSelected = () -> false;
      this.isTab = false;
   }

   public TextLinkWidget(int pX, int pY, Component pMessage, Font pFont, BooleanSupplier pIsSelected, Runnable pOnClick) {
      super(pX, pY, pFont.width(pMessage), 9);
      this.font = pFont;
      this.message = pMessage;
      this.onClick = pOnClick;
      this.isSelected = pIsSelected;
      this.isTab = true;
   }

   @Override
   public void render(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
      boolean isHovering = this.isMouseOver((double)pMouseX, (double)pMouseY);
      int color;
      if (this.isSelected.getAsBoolean()) {
         color = 0;
      } else if (isHovering) {
         color = 8913151;
      } else {
         color = this.isTab ? 5592405 : 255;
      }

      pGuiGraphics.drawString(this.font, this.message, this.x, this.y, color, false);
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

package net.saksolm.monsterexpansion.screen.widgets;

import net.minecraft.client.gui.GuiGraphics;

public abstract class ClickableWidget {
   protected int x;
   protected int y;
   protected int width;
   protected int height;

   public ClickableWidget(int pX, int pY, int pWidth, int pHeight) {
      this.x = pX;
      this.y = pY;
      this.width = pWidth;
      this.height = pHeight;
   }

   public abstract void render(GuiGraphics var1, int var2, int var3, float var4);

   public abstract boolean mouseClicked(double var1, double var3, int var5);

   public boolean isMouseOver(double pMouseX, double pMouseY) {
      return pMouseX >= (double)this.x && pMouseX <= (double)(this.x + this.width) && pMouseY >= (double)this.y && pMouseY <= (double)(this.y + this.height);
   }
}

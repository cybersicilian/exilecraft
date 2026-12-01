package net.saksolm.monsterexpansion.screen.page;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class ConsumablesPage implements IPage {
   private static final ResourceLocation TAB_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_consumables_button.png");
   private static final int TAB_TEX_W = 52;
   private static final int TAB_TEX_H = 16;
   private static final float TAB_SCALE = 1.0F;
   private static final int TAB_TOP_NORMAL = 8147758;
   private static final int TAB_BOT_NORMAL = 9857596;
   private static final int TAB_HI_NORMAL = 14924159;
   private static final int TAB_SH_NORMAL = 16771009;
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.consumables");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return TAB_TEXTURE;
   }

   @Override
   public int getTabTextureWidth() {
      return 52;
   }

   @Override
   public int getTabTextureHeight() {
      return 16;
   }

   @Override
   public int getTabOffsetX() {
      return 86;
   }

   @Override
   public int getTabOffsetY() {
      return 21;
   }

   @Override
   public void renderTab(GuiGraphics guiGraphics, Font font, int x, int y, boolean isSelected, int mouseX, int mouseY) {
      int w = this.getTabWidth();
      int h = this.getTabHeight();
      boolean lit = isSelected || mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
      int topColor = lit ? 10583368 : 8147758;
      int botColor = lit ? 12093780 : 9857596;
      int hiColor = lit ? 14924159 : 14924159;
      int shColor = lit ? 16771009 : 16771009;
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.consumables").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (52 - font.width(text)) / 2;
      int centeredY = y + (16 - 9) / 2 - 2;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(1.0F, 1.0F, 1.0F);
      TextEffects.drawBevelText(guiGraphics, font, text, (int)((float)centeredX / 1.0F), (int)((float)centeredY / 1.0F), topColor, botColor, hiColor, shColor);
      guiGraphics.pose().popPose();
   }

   @Override
   public void renderPage(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
   }

   @Override
   public void mouseClicked(double mouseX, double mouseY, int button) {
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      return false;
   }
}

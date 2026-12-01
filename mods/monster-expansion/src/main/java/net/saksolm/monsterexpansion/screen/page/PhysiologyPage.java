package net.saksolm.monsterexpansion.screen.page;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class PhysiologyPage implements IPage {
   private static final ResourceLocation TAB_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_physiology_button.png");
   private static final ResourceLocation GUIDEBOOK_STAR = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_star.png");
   private static final ResourceLocation GUIDEBOOK_CROSS = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_cross.png");
   private static final int TAB_TEX_W = 42;
   private static final int TAB_TEX_H = 18;
   private static final float TAB_SCALE = 1.0F;
   private static final int TAB_TOP_NORMAL = 8147758;
   private static final int TAB_BOT_NORMAL = 9857596;
   private static final int TAB_HI_NORMAL = 14924159;
   private static final int TAB_SH_NORMAL = 16771009;
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;
   private static final int STAR_SIZE = 7;
   private static final int STAR_GAP = 2;
   private final Component monsterName;
   private final Component monsterTitle;
   private final boolean hasHitzones;
   private final ResourceLocation silhouetteTexture;
   private final ResourceLocation hitzoneTexture;
   private final int iceEffectiveness;
   private final int fireEffectiveness;

   public PhysiologyPage(
      Component monsterName,
      Component monsterTitle,
      boolean hasHitzones,
      ResourceLocation silhouetteTexture,
      ResourceLocation hitzoneTexture,
      int iceEffectiveness,
      int fireEffectiveness
   ) {
      this.monsterName = monsterName;
      this.monsterTitle = monsterTitle;
      this.hasHitzones = hasHitzones;
      this.silhouetteTexture = silhouetteTexture;
      this.hitzoneTexture = hitzoneTexture;
      this.iceEffectiveness = iceEffectiveness;
      this.fireEffectiveness = fireEffectiveness;
   }

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.physiology");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return TAB_TEXTURE;
   }

   @Override
   public int getTabTextureWidth() {
      return 42;
   }

   @Override
   public int getTabTextureHeight() {
      return 18;
   }

   @Override
   public int getTabOffsetX() {
      return 90;
   }

   @Override
   public int getTabOffsetY() {
      return 20;
   }

   @Override
   public int getTabWidth() {
      return 42;
   }

   @Override
   public int getTabHeight() {
      return 18;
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
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.physiology").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (42 - font.width(text)) / 2;
      int centeredY = y + (18 - 9) / 2 - 2;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(1.0F, 1.0F, 1.0F);
      TextEffects.drawBevelText(guiGraphics, font, text, (int)((float)centeredX / 1.0F), (int)((float)centeredY / 1.0F), topColor, botColor, hiColor, shColor);
      guiGraphics.pose().popPose();
   }

   @Override
   public void renderPage(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
      int PANEL_WIDTH = 250;
      int nameX = leftPos + (284 - font.width(this.monsterName)) / 2;
      int nameY = topPos + 48;
      TextEffects.drawBevelText(guiGraphics, font, this.monsterName, nameX, nameY, 8019508, 10583368, 14924159, 16771009);
      int titleX = leftPos + (284 - font.width(this.monsterTitle)) / 2;
      int titleY = topPos + 50 + 9;
      TextEffects.drawBevelText(guiGraphics, font, this.monsterTitle, titleX, titleY, 8019508, 10583368, 14924159, 16771009);
      if (this.iceEffectiveness != 0 || this.fireEffectiveness != 0) {
         int starsLeft = leftPos + 95;
         int iceY = topPos + 240;
         int fireY = iceY + 7 + 5;
         Component elementLabel = Component.translatable("screen.monsterexpansion.guidebook.label.element_effectiveness")
            .copy()
            .withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(guiGraphics, font, elementLabel, leftPos + 66, iceY - 9 - 4, 10583368, 12093780, 14924159, 16771009);
         if (this.iceEffectiveness != 0) {
            Component iceLabel = Component.translatable("screen.monsterexpansion.guidebook.label.ice").copy().withStyle(TextEffects.guidebookFontStyle());
            TextEffects.drawBevelText(guiGraphics, font, iceLabel, starsLeft - 20, iceY, 10583368, 12093780, 14924159, 16771009);
         }

         if (this.fireEffectiveness != 0) {
            Component fireLabel = Component.translatable("screen.monsterexpansion.guidebook.label.fire").copy().withStyle(TextEffects.guidebookFontStyle());
            TextEffects.drawBevelText(guiGraphics, font, fireLabel, starsLeft - 20, fireY, 10583368, 12093780, 14924159, 16771009);
         }

         this.renderEffectivenessRow(guiGraphics, starsLeft, iceY, this.iceEffectiveness);
         this.renderEffectivenessRow(guiGraphics, starsLeft, fireY, this.fireEffectiveness);
      }

      if (this.hasHitzones && this.silhouetteTexture != null && this.hitzoneTexture != null) {
         guiGraphics.blit(this.silhouetteTexture, leftPos, topPos, 0.0F, 0.0F, 500, 300, 500, 300);
         guiGraphics.blit(this.hitzoneTexture, leftPos, topPos, 0.0F, 0.0F, 500, 300, 500, 300);
      }
   }

   private void renderEffectivenessRow(GuiGraphics guiGraphics, int startX, int y, int value) {
      if (value != 0) {
         ResourceLocation texture = value > 0 ? GUIDEBOOK_STAR : GUIDEBOOK_CROSS;
         int count = Math.abs(value);

         for (int i = 0; i < count; i++) {
            guiGraphics.blit(texture, startX + i * 9, y, 0.0F, 0.0F, 7, 7, 7, 7);
         }
      }
   }

   @Override
   public void mouseClicked(double mouseX, double mouseY, int button) {
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      return false;
   }
}

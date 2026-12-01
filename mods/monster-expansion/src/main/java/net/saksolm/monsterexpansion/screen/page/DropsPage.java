package net.saksolm.monsterexpansion.screen.page;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.screen.entry.DropEntry;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class DropsPage implements IPage {
   private static final ResourceLocation TAB_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_drops_button.png");
   private static final int TAB_TEX_W = 22;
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
   private static final ResourceLocation GUIDEBOOK_STAR = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_star.png");
   private static final int STAR_SIZE = 7;
   private static final int STAR_GAP = 2;
   private static final int BOX_LEFT = 58;
   private static final int BOX_TOP = 92;
   private static final int BOX_RIGHT = 225;
   private static final int BOX_BOTTOM = 194;
   private static final int BOX_WIDTH = 167;
   private static final int BOX_HEIGHT = 102;
   private static final int ROW_HEIGHT = 16;
   private static final int COL_ITEM = 3;
   private static final int COL_STARS_ZONE_START = 22;
   private static final int COL_STARS_ZONE_WIDTH = 52;
   private static final int COL_RANGE = 77;
   private static final int COL_CHANCE = 120;
   private static final float TEXT_SCALE = 1.0F;
   private static final int TEXT_COLOR = 8147758;
   private static final int TAIL_DROP_TEXT_COLOR = 4022288;
   private static final int TAIL_DROP_BG = 953874265;
   private final List<DropEntry> entries;
   private final Component monsterName;
   private final Component monsterTitle;
   private float scroll = 0.0F;
   private int boxAbsLeft;
   private int boxAbsTop;
   private List<FormattedCharSequence> wrappedFightingTips = new ArrayList<>();
   private float fightingTipsScroll = 0.0F;
   private int fightingTipsTotalHeight = 0;
   private int fightingTipsVisibleHeight = 0;
   private int fightingTipsTextWidth = 0;
   private int tipsAbsLeft;
   private int tipsAbsTop;
   private int tipsAbsRight;
   private int tipsAbsBottom;
   private static final int BEAM_STRIP_W = 5;
   private static final int[] BEAM_ALPHAS = new int[]{0, 21, 53, 88, 53, 21, 0};
   private static final long BEAM_PERIOD = 3500L;
   private static final long BEAM_SWEEP = 700L;
   private static final int LEGENDARY_BG_TOP = 1224719104;
   private static final int LEGENDARY_BG_BOT = 1086349336;

   public DropsPage(
      List<DropEntry> entries, Component monsterName, Component monsterTitle, Font font, int loreWidth, int loreHeight, Component fightingTipsText
   ) {
      List<DropEntry> sorted = new ArrayList<>(entries);
      sorted.sort(Comparator.comparingDouble(DropsPage::parseChance).reversed());
      this.entries = sorted;
      this.monsterName = monsterName;
      this.monsterTitle = monsterTitle;
      this.fightingTipsTextWidth = loreWidth;
      this.fightingTipsVisibleHeight = loreHeight;
      this.wrappedFightingTips = font.split(fightingTipsText, loreWidth);
      this.fightingTipsTotalHeight = this.wrappedFightingTips.size() * 9;
   }

   private static void renderShine(GuiGraphics g, int absLeft, int rowY, int boxWidth, int rowHeight, long period) {
      long phase = System.currentTimeMillis() % period;
      if (phase <= 700L) {
         float progress = (float)phase / 700.0F;
         int halfBeam = BEAM_ALPHAS.length / 2 * 5;
         int beamCenterX = absLeft - halfBeam + (int)(progress * (float)(boxWidth + halfBeam * 2));

         for (int i = 0; i < BEAM_ALPHAS.length; i++) {
            if (BEAM_ALPHAS[i] != 0) {
               int sx = beamCenterX - halfBeam + i * 5;
               g.fill(sx, rowY, sx + 5, rowY + rowHeight, BEAM_ALPHAS[i] << 24 | 16777215);
            }
         }
      }
   }

   private static int getRowBgColor(DropEntry entry) {
      if (entry.isTailDrop) {
         return 953874265;
      } else {
         return switch (entry.rarityStars) {
            case 1 -> 680036488;
            case 2 -> 676374608;
            case 3 -> 1084248272;
            default -> 0;
         };
      }
   }

   private static double parseChance(DropEntry e) {
      try {
         return Double.parseDouble(e.dropChance.replace("%", "").trim());
      } catch (NumberFormatException var2) {
         return 0.0;
      }
   }

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.drops");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return TAB_TEXTURE;
   }

   @Override
   public int getTabTextureWidth() {
      return 22;
   }

   @Override
   public int getTabTextureHeight() {
      return 16;
   }

   @Override
   public int getTabOffsetX() {
      return 150;
   }

   @Override
   public int getTabOffsetY() {
      return 21;
   }

   @Override
   public int getTabWidth() {
      return 22;
   }

   @Override
   public int getTabHeight() {
      return 16;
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
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.drops").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (22 - font.width(text)) / 2;
      int centeredY = y + (16 - 9) / 2 - 2;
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
      int absLeft = leftPos + 58;
      int absTop = topPos + 92;
      int absRight = leftPos + 225;
      int absBottom = topPos + 194;
      this.boxAbsLeft = absLeft;
      this.boxAbsTop = absTop;
      int[] headerCenters = new int[]{11, 48, 98, 143};
      String[] headerKeys = new String[]{
         "screen.monsterexpansion.guidebook.label.item",
         "screen.monsterexpansion.guidebook.label.rarity",
         "screen.monsterexpansion.guidebook.label.count",
         "screen.monsterexpansion.guidebook.label.chance"
      };

      for (int i = 0; i < headerKeys.length; i++) {
         Component label = Component.translatable(headerKeys[i]).copy().withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(
            guiGraphics, font, label, absLeft + headerCenters[i] - font.width(label) / 2, absTop - 9 - 6, 10583368, 12093780, 14924159, 16771009
         );
      }

      guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
      DropEntry hoveredEntry = null;
      int hoveredMouseX = mouseX;
      int hoveredMouseY = mouseY;
      int rowY = absTop - (int)this.scroll;

      for (DropEntry entry : this.entries) {
         if (rowY + 16 > absTop && rowY < absBottom) {
            if (entry.rarityStars >= 4) {
               int midY = rowY + 8;
               guiGraphics.fill(absLeft, rowY, absLeft + 167, midY, 1224719104);
               guiGraphics.fill(absLeft, midY, absLeft + 167, rowY + 16, 1086349336);
               guiGraphics.fillGradient(absLeft, rowY, absLeft + 167, midY, 419430399, 16777215);
               renderShine(guiGraphics, absLeft, rowY, 167, 16, 1750L);
            } else {
               int bgColor = getRowBgColor(entry);
               if (bgColor != 0) {
                  guiGraphics.fill(absLeft, rowY, absLeft + 167, rowY + 16, bgColor);
                  guiGraphics.fillGradient(absLeft, rowY, absLeft + 167, rowY + 8, 419430399, 16777215);
                  if (entry.rarityStars == 3) {
                     renderShine(guiGraphics, absLeft, rowY, 167, 16, 3500L);
                  }
               }
            }

            int itemX = absLeft + 3;
            int itemY = rowY + 0;
            guiGraphics.renderItem(entry.item, itemX, itemY);
            if (mouseX >= itemX && mouseX < itemX + 16 && mouseY >= Math.max(itemY, absTop) && mouseY < Math.min(itemY + 16, absBottom)) {
               hoveredEntry = entry;
               hoveredMouseX = mouseX;
               hoveredMouseY = mouseY;
            }

            int textY = rowY + (18 - 9) / 2;
            if (entry.isTailDrop) {
               String tailDropStr = Component.translatable("screen.monsterexpansion.guidebook.label.tail_drop").getString();
               int labelX = absLeft + 22 + (52 - font.width(tailDropStr)) / 2;
               TextEffects.drawSplitText(guiGraphics, font, tailDropStr, labelX, textY, 5273632, 2770952);
            } else {
               int starsWidth = entry.rarityStars * 7 + Math.max(0, entry.rarityStars - 1) * 2;
               int starsX = absLeft + 22 + (52 - starsWidth) / 2;
               int starsY = rowY + 4;

               for (int i = 0; i < entry.rarityStars; i++) {
                  guiGraphics.blit(GUIDEBOOK_STAR, starsX + i * 9, starsY, 0.0F, 0.0F, 7, 7, 7, 7);
               }

               int rangeX = absLeft + 98 - font.width(entry.dropRange) / 2;
               int chanceX = absLeft + 143 - font.width(entry.dropChance) / 2;
               TextEffects.drawSplitText(guiGraphics, font, entry.dropRange, rangeX, textY, 10250810, 5913116);
               TextEffects.drawSplitText(guiGraphics, font, entry.dropChance, chanceX, textY, 10250810, 5913116);
            }

            rowY += 16;
         } else {
            rowY += 16;
         }
      }

      guiGraphics.disableScissor();
      int tipsTextLeft = leftPos + 65;
      int tipsTextTop = topPos + 220;
      Component fightingTipsLabel = Component.translatable("screen.monsterexpansion.guidebook.label.fighting_tips")
         .copy()
         .withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(guiGraphics, font, fightingTipsLabel, tipsTextLeft, tipsTextTop - 9 - 6, 10583368, 12093780, 14924159, 16771009);
      int tipsTextBottom = topPos + 265;
      int tipsTextRight = tipsTextLeft + this.fightingTipsTextWidth;
      this.tipsAbsLeft = tipsTextLeft;
      this.tipsAbsTop = tipsTextTop;
      this.tipsAbsRight = tipsTextRight;
      this.tipsAbsBottom = tipsTextBottom;
      guiGraphics.enableScissor(tipsTextLeft - 4, tipsTextTop - 2, tipsTextRight, tipsTextBottom);
      float tipsScale = 0.7F;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(tipsScale, tipsScale, 1.0F);
      int tipsScaledLeft = (int)((float)tipsTextLeft / tipsScale);
      int tipsTextY = (int)((float)tipsTextTop / tipsScale) - (int)this.fightingTipsScroll;

      for (FormattedCharSequence line : this.wrappedFightingTips) {
         guiGraphics.drawString(font, line, tipsScaledLeft, tipsTextY, 8147758, false);
         tipsTextY += 9;
      }

      guiGraphics.pose().popPose();
      guiGraphics.disableScissor();
      if (hoveredEntry != null) {
         guiGraphics.renderTooltip(font, hoveredEntry.item, hoveredMouseX, hoveredMouseY);
      }
   }

   @Override
   public void mouseClicked(double mouseX, double mouseY, int button) {
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (mouseX >= (double)this.boxAbsLeft
         && mouseX < (double)(this.boxAbsLeft + 167)
         && mouseY >= (double)this.boxAbsTop
         && mouseY < (double)(this.boxAbsTop + 102)) {
         float maxScroll = Math.max(0.0F, (float)(this.entries.size() * 16 - 102));
         this.scroll -= (float)(delta * 9.0);
         this.scroll = Mth.clamp(this.scroll, 0.0F, maxScroll);
         return true;
      } else if (mouseX >= (double)this.tipsAbsLeft
         && mouseX < (double)this.tipsAbsRight
         && mouseY >= (double)this.tipsAbsTop
         && mouseY < (double)this.tipsAbsBottom) {
         int maxScroll = Math.max(0, this.fightingTipsTotalHeight - this.fightingTipsVisibleHeight);
         this.fightingTipsScroll -= (float)(delta * 9.0);
         this.fightingTipsScroll = Mth.clamp(this.fightingTipsScroll, 0.0F, (float)maxScroll);
         return true;
      } else {
         return false;
      }
   }
}

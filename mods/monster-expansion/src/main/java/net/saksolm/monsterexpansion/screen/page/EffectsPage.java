package net.saksolm.monsterexpansion.screen.page;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.screen.entry.EffectEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterEntry;
import net.saksolm.monsterexpansion.screen.entry.RemedyEntry;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class EffectsPage implements IPage {
   private static final ResourceLocation TAB_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_effects_button.png");
   private static final int TAB_TEX_W = 27;
   private static final int TAB_TEX_H = 14;
   private static final float TAB_SCALE = 1.0F;
   private static final int TAB_TOP_NORMAL = 8147758;
   private static final int TAB_BOT_NORMAL = 9857596;
   private static final int TAB_HI_NORMAL = 14924159;
   private static final int TAB_SH_NORMAL = 16771009;
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;
   private static final ResourceLocation ENTRY_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_effects_effect_button.png");
   private static final int ENTRY_W = 165;
   private static final int ENTRY_H = 50;
   private static final int ENTRY_STATE_H = 25;
   private static final int ENTRY_GAP = 5;
   private static final int BOX_LEFT = 55;
   private static final int BOX_TOP = 72;
   private static final int BOX_RIGHT = 220;
   private static final int BOX_BOTTOM = 235;
   private static final int BOX_WIDTH = 165;
   private static final int BOX_HEIGHT = 163;
   private static final int ICON_SLOT_X = 8;
   private static final int ICON_SLOT_W = 18;
   private static final int TEXT_OFFSET_X = 36;
   private static final int TEXT_TOP = 10250810;
   private static final int TEXT_BOTTOM = 5913116;
   private static final ResourceLocation STAR_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_star.png");
   private static final int STAR_SIZE = 7;
   private static final int STAR_GAP = 2;
   private static final int RIGHT_PAGE_CENTER = 375;
   private static final int REMEDY_BOX_LEFT = 372;
   private static final int REMEDY_BOX_TOP = 110;
   private static final int REMEDY_BOX_RIGHT = 440;
   private static final int REMEDY_BOX_BOTTOM = 150;
   private static final int REMEDY_BOX_WIDTH = 68;
   private static final int REMEDY_BOX_HEIGHT = 40;
   private static final int REMEDY_LINE_H = 16;
   private static final float REMEDY_SCALE = 0.7F;
   private static final int REMEDY_ICON_SIZE = 10;
   private static final int DESC_X_OFFSET = 286;
   private static final int DESC_Y_TOP = 170;
   private static final int DESC_Y_BOTTOM = 205;
   private static final int DESC_TEXT_WIDTH = 150;
   private static final int DESC_VISIBLE_HEIGHT = 35;
   private static final float DESC_SCALE = 0.7F;
   private static final ResourceLocation GUIDEBOOK_MONSTER_BOX = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_monster_box.png");
   private static final int MONSTER_LIST_X_OFFSET = 284;
   private static final int MONSTER_LIST_Y_OFFSET = 225;
   private static final int MONSTER_LIST_WIDTH = 160;
   private static final int MONSTER_LIST_HEIGHT = 35;
   private static final int MONSTER_ICON_SIZE = 26;
   private static final int MONSTER_BG_SIZE = 31;
   private static final int MONSTER_ICON_SPACING = 36;
   private final List<EffectEntry> entries;
   private int selectedIndex = 0;
   private float scroll = 0.0F;
   private float remedyScroll = 0.0F;
   private List<FormattedCharSequence> wrappedDesc = new ArrayList<>();
   private int descTotalHeight = 0;
   private float descScroll = 0.0F;
   private int lastDescIndex = -1;
   private int descAbsLeft;
   private int descAbsTop;
   private float monsterBoxScrollX = 0.0F;
   private int monsterBoxAbsLeft;
   private int monsterBoxAbsTop;
   private final Consumer<MonsterEntry> onMonsterClick;
   private int boxAbsLeft;
   private int boxAbsTop;
   private int remedyAbsLeft;
   private int remedyAbsTop;

   public EffectsPage(List<EffectEntry> entries, Consumer<MonsterEntry> onMonsterClick) {
      this.entries = entries;
      this.onMonsterClick = onMonsterClick;
   }

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.effects");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return TAB_TEXTURE;
   }

   @Override
   public int getTabTextureWidth() {
      return 27;
   }

   @Override
   public int getTabTextureHeight() {
      return 14;
   }

   @Override
   public int getTabOffsetX() {
      return 44;
   }

   @Override
   public int getTabOffsetY() {
      return 22;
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
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.effects").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (27 - font.width(text)) / 2;
      int centeredY = y + (14 - 9) / 2 - 2;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(1.0F, 1.0F, 1.0F);
      TextEffects.drawBevelText(guiGraphics, font, text, (int)((float)centeredX / 1.0F), (int)((float)centeredY / 1.0F), topColor, botColor, hiColor, shColor);
      guiGraphics.pose().popPose();
   }

   @Override
   public void renderPage(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
      int absLeft = leftPos + 55;
      int absTop = topPos + 72;
      int absRight = leftPos + 220;
      int absBottom = topPos + 235;
      this.boxAbsLeft = absLeft;
      this.boxAbsTop = absTop;
      Component statusLabel = Component.translatable("screen.monsterexpansion.guidebook.label.status_effects")
         .copy()
         .withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics, font, statusLabel, absLeft + (165 - font.width(statusLabel)) / 2, absTop - 9 - 20, 10583368, 12093780, 14924159, 16771009
      );
      guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
      int rowY = absTop - (int)this.scroll;

      for (int i = 0; i < this.entries.size(); i++) {
         if (rowY + 25 > absTop && rowY < absBottom) {
            EffectEntry entry = this.entries.get(i);
            boolean isSelected = i == this.selectedIndex;
            boolean isHovered = mouseX >= absLeft && mouseX < absLeft + 165 && mouseY >= Math.max(rowY, absTop) && mouseY < Math.min(rowY + 25, absBottom);
            int vOffset = !isSelected && !isHovered ? 25 : 0;
            guiGraphics.blit(ENTRY_TEXTURE, absLeft, rowY, 0.0F, (float)vOffset, 165, 25, 165, 50);
            int iconX = absLeft + 8 + (18 - entry.iconWidth) / 2;
            int iconY = rowY + (25 - entry.iconHeight) / 2;
            guiGraphics.blit(entry.effectTexture, iconX, iconY, 0.0F, 0.0F, entry.iconWidth, entry.iconHeight, entry.iconWidth, entry.iconHeight);
            int textX = absLeft + 36;
            int textY = rowY + (25 - 9) / 2;
            TextEffects.drawSplitText(guiGraphics, font, entry.name, textX, textY + 1, 10250810, 5913116);
            rowY += 30;
         } else {
            rowY += 30;
         }
      }

      guiGraphics.disableScissor();
      if (!this.entries.isEmpty()) {
         this.renderSelectedEffect(guiGraphics, font, leftPos, topPos, mouseX, mouseY, this.entries.get(this.selectedIndex));
      }
   }

   private void renderSelectedEffect(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY, EffectEntry entry) {
      int centerX = leftPos + 375;
      int nameX = centerX - font.width(entry.name) / 2 - 15;
      int nameY = topPos + 46;
      TextEffects.drawBevelText(guiGraphics, font, entry.name, nameX, nameY, 8019508, 10583368, 14924159, 16771009);
      int totalStarsW = entry.severity * 7 + Math.max(0, entry.severity - 1) * 2;
      int starsX = centerX - totalStarsW / 2 + 31;
      int starsY = topPos + 96 - 11;
      Component severityLabel = Component.translatable("screen.monsterexpansion.guidebook.label.severity_level")
         .copy()
         .withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics, font, severityLabel, starsX + (totalStarsW - font.width(severityLabel)) / 2, starsY - 9 - 4, 10583368, 12093780, 14924159, 16771009
      );

      for (int i = 0; i < entry.severity; i++) {
         guiGraphics.blit(STAR_TEXTURE, starsX + i * 9, starsY, 0.0F, 0.0F, 7, 7, 7, 7);
      }

      int largeIconX = leftPos + 284;
      int largeIconY = topPos + 73;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().translate((float)largeIconX, (float)largeIconY, 0.0F);
      guiGraphics.pose().scale(72.0F / (float)entry.iconWidth, 72.0F / (float)entry.iconHeight, 1.0F);
      guiGraphics.blit(entry.effectTexture, 0, 0, 0.0F, 0.0F, entry.iconWidth, entry.iconHeight, entry.iconWidth, entry.iconHeight);
      guiGraphics.pose().popPose();
      this.renderRemedies(guiGraphics, font, leftPos, topPos, entry.remedies);
      this.renderDescription(guiGraphics, font, leftPos, topPos, entry);
      this.renderMonsterList(guiGraphics, font, leftPos, topPos, mouseX, mouseY, entry);
   }

   private void renderDescription(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, EffectEntry entry) {
      if (this.lastDescIndex != this.selectedIndex) {
         this.wrappedDesc = font.split(entry.description, 214);
         this.descTotalHeight = this.wrappedDesc.size() * 9;
         this.lastDescIndex = this.selectedIndex;
      }

      int absLeft = leftPos + 286;
      int absTop = topPos + 170;
      int absRight = absLeft + 150;
      int absBottom = topPos + 205;
      this.descAbsLeft = absLeft;
      this.descAbsTop = absTop;
      Component descLabel = Component.translatable("screen.monsterexpansion.guidebook.label.effect_description")
         .copy()
         .withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(guiGraphics, font, descLabel, absLeft, absTop - 9 - 6, 10583368, 12093780, 14924159, 16771009);
      guiGraphics.enableScissor(absLeft - 4, absTop - 4, absRight, absBottom);
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(0.7F, 0.7F, 1.0F);
      int scaledLeft = (int)((float)absLeft / 0.7F);
      int textY = (int)((float)absTop / 0.7F) - (int)this.descScroll;

      for (FormattedCharSequence line : this.wrappedDesc) {
         guiGraphics.drawString(font, line, scaledLeft, textY, 8147758, false);
         textY += 9;
      }

      guiGraphics.pose().popPose();
      guiGraphics.disableScissor();
   }

   private void renderMonsterList(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY, EffectEntry entry) {
      if (!entry.monsters.isEmpty()) {
         int absLeft = leftPos + 284;
         int absTop = topPos + 225;
         int absRight = absLeft + 160;
         int absBottom = absTop + 35;
         this.monsterBoxAbsLeft = absLeft;
         this.monsterBoxAbsTop = absTop;
         Component sourcesLabel = Component.translatable("screen.monsterexpansion.guidebook.label.known_sources")
            .copy()
            .withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(
            guiGraphics, font, sourcesLabel, absLeft + (160 - font.width(sourcesLabel)) / 2, absTop - 9 - 2, 10583368, 12093780, 14924159, 16771009
         );
         int iconVertY = absTop + 4;
         int bgVertY = iconVertY - 2;
         guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
         MonsterEntry hovered = null;

         for (int i = 0; i < entry.monsters.size(); i++) {
            MonsterEntry monster = entry.monsters.get(i);
            int iconX = absLeft + 2 + i * 36 - (int)this.monsterBoxScrollX;
            int bgX = iconX - 2;
            if (bgX + 31 > absLeft && bgX < absRight) {
               guiGraphics.blit(GUIDEBOOK_MONSTER_BOX, bgX, bgVertY, 0.0F, 0.0F, 31, 31, 31, 31);
               guiGraphics.blit(monster.smallIcon, iconX, iconVertY, 0.0F, 0.0F, 26, 26, 26, 26);
               if (mouseX >= Math.max(iconX, absLeft) && mouseX < Math.min(iconX + 26, absRight) && mouseY >= iconVertY && mouseY < iconVertY + 26) {
                  guiGraphics.fill(iconX, iconVertY, iconX + 26, iconVertY + 26, -2130706433);
                  hovered = monster;
               }
            }
         }

         guiGraphics.disableScissor();
         if (hovered != null) {
            guiGraphics.renderTooltip(font, hovered.name, mouseX, mouseY);
         }
      }
   }

   private void renderRemedies(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, List<RemedyEntry> remedies) {
      int absLeft = leftPos + 372;
      int absTop = topPos + 110;
      int absRight = leftPos + 440;
      int absBottom = topPos + 150;
      this.remedyAbsLeft = absLeft;
      this.remedyAbsTop = absTop;
      Component remediesLabel = Component.translatable("screen.monsterexpansion.guidebook.label.remedies").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics, font, remediesLabel, absLeft + (68 - font.width(remediesLabel)) / 2, absTop - 9 - 2, 10583368, 12093780, 14924159, 16771009
      );
      guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(0.7F, 0.7F, 1.0F);
      int scaledLeft = (int)((float)absLeft / 0.7F);

      for (int i = 0; i < remedies.size(); i++) {
         int rowScreenTop = absTop + i * 16 - (int)this.remedyScroll;
         if (rowScreenTop + 16 > absTop && rowScreenTop < absBottom) {
            int textScreenY = rowScreenTop + (16 - (int)(9.0F * 0.7F)) / 2;
            int scaledTextY = (int)((float)textScreenY / 0.7F);
            guiGraphics.drawString(font, remedies.get(i).text.getString(), scaledLeft, scaledTextY, 8147758, false);
         }
      }

      guiGraphics.pose().popPose();
      float iconScale = 0.625F;

      for (int ix = 0; ix < remedies.size(); ix++) {
         int rowScreenTop = absTop + ix * 16 - (int)this.remedyScroll;
         if (rowScreenTop + 16 > absTop && rowScreenTop < absBottom) {
            RemedyEntry r = remedies.get(ix);
            if (r.itemTexture != null) {
               int iconX = absLeft + (int)((float)font.width(r.text.getString()) * 0.7F) + 3;
               int iconY = rowScreenTop + 3;
               guiGraphics.pose().pushPose();
               guiGraphics.pose().translate((float)iconX, (float)iconY, 0.0F);
               guiGraphics.pose().scale(iconScale, iconScale, 1.0F);
               guiGraphics.blit(r.itemTexture, 0, 0, 0.0F, 0.0F, 16, 16, 16, 16);
               guiGraphics.pose().popPose();
            }
         }
      }

      guiGraphics.disableScissor();
   }

   @Override
   public void mouseClicked(double mouseX, double mouseY, int button) {
      if (!this.entries.isEmpty()) {
         if (!this.entries.isEmpty()) {
            EffectEntry entry = this.entries.get(this.selectedIndex);
            if (!entry.monsters.isEmpty()
               && mouseX >= (double)this.monsterBoxAbsLeft
               && mouseX < (double)(this.monsterBoxAbsLeft + 160)
               && mouseY >= (double)this.monsterBoxAbsTop
               && mouseY < (double)(this.monsterBoxAbsTop + 35)) {
               int iconVertY = this.monsterBoxAbsTop + 4;

               for (int i = 0; i < entry.monsters.size(); i++) {
                  int iconX = this.monsterBoxAbsLeft + i * 36 - (int)this.monsterBoxScrollX;
                  if (mouseX >= (double)Math.max(iconX, this.monsterBoxAbsLeft)
                     && mouseX < (double)Math.min(iconX + 26, this.monsterBoxAbsLeft + 160)
                     && mouseY >= (double)iconVertY
                     && mouseY < (double)(iconVertY + 26)) {
                     this.onMonsterClick.accept(entry.monsters.get(i));
                     return;
                  }
               }

               return;
            }
         }

         if (!(mouseX < (double)this.boxAbsLeft) && !(mouseX >= (double)(this.boxAbsLeft + 165))) {
            if (!(mouseY < (double)this.boxAbsTop) && !(mouseY >= (double)(this.boxAbsTop + 163))) {
               int rowY = this.boxAbsTop - (int)this.scroll;

               for (int ix = 0; ix < this.entries.size(); ix++) {
                  if (mouseY >= (double)rowY && mouseY < (double)(rowY + 25)) {
                     if (ix != this.selectedIndex) {
                        this.selectedIndex = ix;
                        this.remedyScroll = 0.0F;
                        this.descScroll = 0.0F;
                        this.monsterBoxScrollX = 0.0F;
                        this.lastDescIndex = -1;
                     }

                     Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                     return;
                  }

                  rowY += 30;
               }
            }
         }
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (!this.entries.isEmpty()) {
         EffectEntry entry = this.entries.get(this.selectedIndex);
         if (!entry.monsters.isEmpty()
            && mouseX >= (double)this.monsterBoxAbsLeft
            && mouseX < (double)(this.monsterBoxAbsLeft + 160)
            && mouseY >= (double)this.monsterBoxAbsTop
            && mouseY < (double)(this.monsterBoxAbsTop + 35)) {
            float maxScrollX = Math.max(0.0F, (float)(entry.monsters.size() * 36 - 160));
            this.monsterBoxScrollX -= (float)(delta * 9.0);
            this.monsterBoxScrollX = Mth.clamp(this.monsterBoxScrollX, 0.0F, maxScrollX);
            return true;
         }
      }

      if (!this.entries.isEmpty()
         && mouseX >= (double)this.descAbsLeft
         && mouseX < (double)(this.descAbsLeft + 150)
         && mouseY >= (double)this.descAbsTop
         && mouseY < (double)(this.descAbsTop + 35)) {
         float maxScroll = Math.max(0.0F, (float)this.descTotalHeight - 50.0F);
         this.descScroll -= (float)(delta * 9.0);
         this.descScroll = Mth.clamp(this.descScroll, 0.0F, maxScroll);
         return true;
      } else if (!this.entries.isEmpty()
         && mouseX >= (double)this.remedyAbsLeft
         && mouseX < (double)(this.remedyAbsLeft + 68)
         && mouseY >= (double)this.remedyAbsTop
         && mouseY < (double)(this.remedyAbsTop + 40)) {
         float maxScroll = Math.max(0.0F, (float)(this.entries.get(this.selectedIndex).remedies.size() * 16 - 40));
         this.remedyScroll -= (float)(delta * 9.0);
         this.remedyScroll = Mth.clamp(this.remedyScroll, 0.0F, maxScroll);
         return true;
      } else if (mouseX >= (double)this.boxAbsLeft
         && mouseX < (double)(this.boxAbsLeft + 165)
         && mouseY >= (double)this.boxAbsTop
         && mouseY < (double)(this.boxAbsTop + 163)) {
         float maxScroll = Math.max(0.0F, (float)(this.entries.size() * 30 - 5 - 163));
         this.scroll -= (float)(delta * 9.0);
         this.scroll = Mth.clamp(this.scroll, 0.0F, maxScroll);
         return true;
      } else {
         return false;
      }
   }
}

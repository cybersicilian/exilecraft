package net.saksolm.monsterexpansion.screen.page;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.client.ClientQuestData;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.QuestEntry;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class QuestScrollPanel {
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;
   private static final ResourceLocation ENTRY_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_quest_box.png");
   private static final int ENTRY_W = 162;
   private static final int ENTRY_H = 53;
   private static final int ENTRY_TOP_H = 26;
   private static final int ENTRY_GAP = 5;
   private static final ResourceLocation HUNT_STAMP = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_hunt_stamp.png");
   private static final ResourceLocation SLAY_STAMP = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_slay_stamp.png");
   private static final ResourceLocation CAPTURE_STAMP = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_capture_stamp.png");
   private static final int STAMP_W = 19;
   private static final int STAMP_H = 20;
   private static final int ICON_SIZE = 26;
   private static final int ICON_GAP = 1;
   private static final int BOX_LEFT = 64;
   private static final int BOX_TOP = 55;
   private static final int BOX_BOTTOM = 255;
   private static final int BOX_WIDTH = 162;
   private static final int BOX_HEIGHT = 200;
   private static final int NAME_TOP = 3610378;
   private static final int NAME_BOT = 5909014;
   private static final int NAME_HI = 9857596;
   private static final int NAME_SH = 13739371;
   private static final int DIFF_TOP = 8859146;
   private static final int DIFF_BOT = 8859146;
   private static final int DIFF_HI = 12340495;
   private static final int DIFF_SH = 13521420;
   private final Component sectionLabel;
   private final List<QuestEntry> entries;
   private final Consumer<QuestEntry> onEntrySelected;
   private QuestEntry selectedEntry = null;
   private float scroll = 0.0F;
   private int boxAbsLeft;
   private int boxAbsTop;

   public QuestScrollPanel(Component sectionLabel, List<QuestEntry> entries, Consumer<QuestEntry> onEntrySelected) {
      this.sectionLabel = sectionLabel;
      this.entries = entries;
      this.onEntrySelected = onEntrySelected;
   }

   public void render(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
      int absLeft = leftPos + 64;
      int absTop = topPos + 55;
      int absRight = absLeft + 162;
      int absBottom = topPos + 255;
      this.boxAbsLeft = absLeft;
      this.boxAbsTop = absTop;
      Component label = this.sectionLabel.copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(guiGraphics, font, label, absLeft + (162 - font.width(label)) / 2, absTop - 9 - 6, 10583368, 12093780, 14924159, 16771009);
      guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
      int rowY = absTop - (int)this.scroll;

      for (QuestEntry entry : this.entries) {
         if (rowY + 53 > absTop && rowY < absBottom) {
            guiGraphics.blit(ENTRY_TEXTURE, absLeft, rowY, 0.0F, 0.0F, 162, 53, 162, 53);
            this.renderEntryIcons(guiGraphics, absLeft, rowY, entry);
         }

         rowY += 58;
      }

      guiGraphics.disableScissor();
      rowY = absTop - (int)this.scroll;

      for (QuestEntry entry : this.entries) {
         if (rowY + 53 > absTop && rowY < absBottom) {
            this.renderEntryText(guiGraphics, font, absLeft, rowY, entry, absTop, absBottom);
         }

         rowY += 58;
      }

      float cScale = 1.8F;
      rowY = absTop - (int)this.scroll;

      for (QuestEntry entry : this.entries) {
         if (rowY >= absTop && rowY + 53 <= absBottom && entry.oneTime && !entry.id.isEmpty() && ClientQuestData.hasCompleted(entry.id)) {
            int textW = font.width("Completed");
            int sW = (int)((float)textW * cScale);
            int sH = (int)(9.0F * cScale);
            int screenX = absLeft + (162 - sW) / 2;
            int screenY = rowY + (53 - sH) / 2;
            int textX = (int)((float)screenX / cScale);
            int textY = (int)((float)screenY / cScale) + 2;
            int halfY = screenY + 3 + sH / 2;
            guiGraphics.fill(absLeft, rowY + 15, absLeft + 162 - 2, rowY + 53 - 15, 1711276032);
            guiGraphics.pose().pushPose();
            guiGraphics.pose().scale(cScale, cScale, 1.0F);
            guiGraphics.enableScissor(screenX - 2, screenY - 8, screenX + sW + 2, halfY);
            guiGraphics.drawString(font, "Completed", textX, textY, 10540544, false);
            guiGraphics.disableScissor();
            guiGraphics.enableScissor(screenX - 2, halfY, screenX + sW + 2, screenY + sH + 2);
            guiGraphics.drawString(font, "Completed", textX, textY, 1993502, false);
            guiGraphics.disableScissor();
            guiGraphics.pose().popPose();
         }

         rowY += 58;
      }

      float lScale = 1.8F;
      rowY = absTop - (int)this.scroll;

      for (QuestEntry entry : this.entries) {
         boolean isCompleted = entry.oneTime && !entry.id.isEmpty() && ClientQuestData.hasCompleted(entry.id);
         if (rowY >= absTop
            && rowY + 53 <= absBottom
            && !isCompleted
            && !entry.prerequisitesMet(ClientQuestData::hasCompleted, ClientQuestData::hasAdvancement)) {
            int textW = font.width("Locked");
            int sW = (int)((float)textW * lScale);
            int sH = (int)(9.0F * lScale);
            int screenX = absLeft + (162 - sW) / 2;
            int screenY = rowY + (53 - sH) / 2;
            int textX = (int)((float)screenX / lScale);
            int textY = (int)((float)screenY / lScale) + 2;
            int halfY = screenY + 3 + sH / 2;
            guiGraphics.fill(absLeft, rowY + 15, absLeft + 162 - 2, rowY + 53 - 15, 1711276032);
            guiGraphics.pose().pushPose();
            guiGraphics.pose().scale(lScale, lScale, 1.0F);
            guiGraphics.enableScissor(screenX - 2, screenY - 8, screenX + sW + 2, halfY);
            guiGraphics.drawString(font, "Locked", textX, textY, 14037040, false);
            guiGraphics.disableScissor();
            guiGraphics.enableScissor(screenX - 2, halfY, screenX + sW + 2, screenY + sH + 2);
            guiGraphics.drawString(font, "Locked", textX, textY, 9116186, false);
            guiGraphics.disableScissor();
            guiGraphics.pose().popPose();
         }

         rowY += 58;
      }

      guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
      rowY = absTop - (int)this.scroll;

      for (QuestEntry entry : this.entries) {
         if (rowY + 53 > absTop && rowY < absBottom) {
            boolean isHovered = mouseX >= absLeft && mouseX < absLeft + 162 && mouseY >= Math.max(rowY, absTop) && mouseY < Math.min(rowY + 53, absBottom);
            boolean isSelected = entry == this.selectedEntry;
            if (isSelected) {
               guiGraphics.fill(absLeft, rowY, absLeft + 162 - 1, rowY + 53, 1090519039);
            } else if (isHovered) {
               guiGraphics.fill(absLeft, rowY, absLeft + 162 - 1, rowY + 53, 553648127);
            }
         }

         rowY += 58;
      }

      guiGraphics.disableScissor();
   }

   private void renderEntryIcons(GuiGraphics guiGraphics, int x, int y, QuestEntry entry) {
      int stampY = y + 3;
      guiGraphics.blit(stampFor(entry.type), x + 4, stampY, 0.0F, 0.0F, 19, 20, 19, 20);
      int n = Math.min(entry.objectives.size(), 3);
      if (n > 0) {
         int totalW = n * 26 + (n - 1) * 1;
         int iconStartX = x + (162 - totalW) / 2;
         int iconY = y + 2 + 0;

         for (int i = 0; i < n; i++) {
            MonsterRef ref = entry.objectives.get(i);
            guiGraphics.blit(ref.smallIcon, iconStartX + i * 27, iconY, 0.0F, 0.0F, 26, 26, 26, 26);
         }
      }
   }

   private void renderEntryText(GuiGraphics guiGraphics, Font font, int x, int y, QuestEntry entry, int absTop, int absBottom) {
      if (y >= absTop && y + 26 <= absBottom) {
         String diffStr = String.valueOf(entry.difficulty);
         int diffW = font.width(diffStr);
         int diffY = y + (26 - 9) / 2;
         Component styledNumber = Component.literal(diffStr).withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(guiGraphics, font, styledNumber, x + 162 - diffW - 12, diffY - 4, 8859146, 8859146, 12340495, 13521420);
      }

      if (y + 26 >= absTop && y + 53 <= absBottom) {
         int nameAreaLeft = x + 4;
         int nameTop = y + 26 + 2;
         int nameAreaWidth = 154;
         int nameAreaHeight = 23;
         Component styledName = entry.name.copy().withStyle(TextEffects.guidebookFontStyle());
         List<FormattedCharSequence> lines = font.split(styledName, nameAreaWidth);
         int lineCount = Math.min(lines.size(), 2);
         int totalTextH = lineCount * 9;
         int textStartY = nameTop + Math.max(0, (nameAreaHeight - totalTextH) / 2);

         for (int li = 0; li < lineCount; li++) {
            int lineW = font.width(lines.get(li));
            int lineX = nameAreaLeft + (nameAreaWidth - lineW) / 2;
            TextEffects.drawBevelText(guiGraphics, font, lines.get(li), lineX, textStartY + li * 9 - 1, 3610378, 5909014, 9857596, 13739371);
         }
      }
   }

   private static ResourceLocation stampFor(QuestEntry.QuestType type) {
      return switch (type) {
         case HUNT -> HUNT_STAMP;
         case CAPTURE -> CAPTURE_STAMP;
         default -> SLAY_STAMP;
      };
   }

   public boolean mouseClicked(double mouseX, double mouseY) {
      if (!(mouseX < (double)this.boxAbsLeft) && !(mouseX >= (double)(this.boxAbsLeft + 162))) {
         if (!(mouseY < (double)this.boxAbsTop) && !(mouseY >= (double)(this.boxAbsTop + 200))) {
            int rowY = this.boxAbsTop - (int)this.scroll;

            for (QuestEntry entry : this.entries) {
               if (mouseY >= (double)rowY && mouseY < (double)(rowY + 53)) {
                  this.selectedEntry = entry;
                  this.onEntrySelected.accept(entry);
                  return true;
               }

               rowY += 58;
            }

            return false;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (mouseX < (double)this.boxAbsLeft || mouseX >= (double)(this.boxAbsLeft + 162)) {
         return false;
      } else if (!(mouseY < (double)this.boxAbsTop) && !(mouseY >= (double)(this.boxAbsTop + 200))) {
         float maxScroll = Math.max(0.0F, (float)(this.entries.size() * 58 - 5 - 200));
         this.scroll -= (float)(delta * 9.0);
         this.scroll = Mth.clamp(this.scroll, 0.0F, maxScroll);
         return true;
      } else {
         return false;
      }
   }
}

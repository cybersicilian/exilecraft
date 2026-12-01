package net.saksolm.monsterexpansion.screen.page;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.HolderSet.Named;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.saksolm.monsterexpansion.client.ClientKillTracker;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class EcologyPage implements IPage {
   private static final ResourceLocation THREAT_STAR = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_star.png");
   private static final ResourceLocation TAB_TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_ecology_button.png");
   private static final int TAB_TEX_W = 31;
   private static final int TAB_TEX_H = 16;
   private static final int STAR_GAP = 2;
   private static final int STAR_SIZE = 7;
   private final Component loreText;
   private final ResourceLocation largeIcon;
   private final Component monsterName;
   private final Component monsterTitle;
   private final Component monsterType;
   private final int threatLevel;
   private final ResourceLocation biomeTag;
   private final EntityType<?> entityType;
   private static final float TAB_SCALE = 1.0F;
   private static final int TAB_TOP_NORMAL = 8147758;
   private static final int TAB_BOT_NORMAL = 9857596;
   private static final int TAB_HI_NORMAL = 14924159;
   private static final int TAB_SH_NORMAL = 16771009;
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;
   private List<FormattedCharSequence> wrappedLoreText = new ArrayList<>();
   private float loreScroll = 0.0F;
   private int loreTotalHeight = 0;
   private int loreVisibleHeight = 0;
   private int loreTextWidth = 0;
   private List<String> habitatLines = new ArrayList<>();
   private float habitatScroll = 0.0F;
   private static final int HABITAT_BOX_HEIGHT = 25;
   private int habitatBoxX;
   private int habitatBoxY;
   private final int TAB_COLOR = 10583368;
   private final int HOVER_COLOR = 8913151;
   private final int SELECTED_TAB_COLOR = 0;
   private final int TEXT_COLOR = 10583368;
   private Font font;

   public EcologyPage(
      Component loreText,
      ResourceLocation largeIcon,
      Component monsterName,
      Component monsterTitle,
      Component monsterType,
      int threatLevel,
      Font font,
      int width,
      int height,
      ResourceLocation biomeTag,
      EntityType<?> entityType
   ) {
      this.loreText = loreText;
      this.largeIcon = largeIcon;
      this.monsterName = monsterName;
      this.monsterTitle = monsterTitle;
      this.monsterType = monsterType;
      this.threatLevel = threatLevel;
      this.biomeTag = biomeTag;
      this.entityType = entityType;
      this.loreVisibleHeight = height;
      this.loreTextWidth = width;
      this.font = font;
      this.wrappedLoreText = font.split(loreText, width);
      this.loreTotalHeight = this.wrappedLoreText.size() * 9;
      this.loadHabitats();
   }

   private int getSlayCount() {
      return this.entityType == null ? 0 : ClientKillTracker.getKillCount(this.entityType);
   }

   private void loadHabitats() {
      if (this.biomeTag != null) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
               return;
            }

            Registry<Biome> biomeRegistry = mc.level.registryAccess().registryOrThrow(Registries.BIOME);
            TagKey<Biome> tagKey = TagKey.create(Registries.BIOME, this.biomeTag);
            Optional<Named<Biome>> tagOptional = biomeRegistry.getTag(tagKey);
            tagOptional.ifPresent(holders -> {
               for (Holder<Biome> holder : holders) {
                  holder.unwrapKey().ifPresent(key -> this.habitatLines.add(this.formatBiomeName(key.location().toString())));
               }
            });
         } catch (Exception var5) {
            this.habitatLines.add("Unknown");
         }
      }
   }

   private String formatBiomeName(String raw) {
      boolean isTag = raw.startsWith("#");
      String stripped = isTag ? raw.substring(1) : raw;
      int colon = stripped.indexOf(58);
      if (colon >= 0) {
         stripped = stripped.substring(colon + 1);
      }

      String[] words = stripped.replace('/', '_').split("_");
      StringBuilder sb = new StringBuilder();

      for (String w : words) {
         if (!w.isEmpty()) {
            if (!sb.isEmpty()) {
               sb.append(' ');
            }

            sb.append(Character.toUpperCase(w.charAt(0)));
            if (w.length() > 1) {
               sb.append(w.substring(1).toLowerCase());
            }
         }
      }

      return isTag ? "All " + sb : sb.toString();
   }

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.ecology");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return TAB_TEXTURE;
   }

   @Override
   public int getTabTextureWidth() {
      return 31;
   }

   @Override
   public int getTabTextureHeight() {
      return 16;
   }

   @Override
   public int getTabOffsetX() {
      return 44;
   }

   @Override
   public int getTabOffsetY() {
      return 21;
   }

   @Override
   public int getTabWidth() {
      return 31;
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
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.ecology").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (31 - font.width(text)) / 2;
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
      int typeX = leftPos + (370 - font.width(this.monsterType)) / 2;
      int typeY = topPos + 96;
      Component typeLabel = Component.translatable("screen.monsterexpansion.guidebook.label.type").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics,
         font,
         typeLabel,
         typeX + (font.width(this.monsterType) - font.width(typeLabel)) / 2,
         typeY - 9 - 7,
         10583368,
         12093780,
         14924159,
         16771009
      );
      TextEffects.drawBevelText(guiGraphics, font, this.monsterType, typeX, typeY, 10583368, 10583368, 14924159, 16771009);
      int starsY = topPos + 96 + 30;
      int totalStarsWidth = this.threatLevel * 7 + Math.max(0, this.threatLevel - 1) * 2;
      int starsStartX = leftPos + (370 - totalStarsWidth) / 2;
      Component threatLabel = Component.translatable("screen.monsterexpansion.guidebook.label.threat_level").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics,
         font,
         threatLabel,
         starsStartX + (totalStarsWidth - font.width(threatLabel)) / 2,
         starsY - 9 - 3,
         10583368,
         12093780,
         14924159,
         16771009
      );

      for (int i = 0; i < this.threatLevel; i++) {
         int starX = starsStartX + i * 9;
         guiGraphics.blit(THREAT_STAR, starX, starsY, 0.0F, 0.0F, 7, 7, 7, 7);
      }

      int habitatListTop = topPos + 96 + 57;
      int habitatListLeft = leftPos + 150;
      int habitatListRight = leftPos + 220;
      Component habitatLabel = Component.translatable("screen.monsterexpansion.guidebook.label.habitats").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics,
         font,
         habitatLabel,
         habitatListLeft + (habitatListRight - habitatListLeft - font.width(habitatLabel)) / 2,
         habitatListTop - 9 - 4,
         10583368,
         12093780,
         14924159,
         16771009
      );
      int habitatListBottom = habitatListTop + 25;
      int slayX = habitatListLeft - 25;
      int slayCount = this.getSlayCount();
      float sScale = 1.0F;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(sScale, sScale, 1.0F);
      String slayValue = String.valueOf(slayCount);
      int sScaledX = (int)((float)slayX / sScale);
      int sValueY = (int)((float)(topPos + 96 + 79) / sScale);
      guiGraphics.drawString(font, slayValue, sScaledX - font.width(slayValue) / 2, sValueY, 8147758, false);
      guiGraphics.pose().popPose();
      Component slainLabel = Component.translatable("screen.monsterexpansion.guidebook.label.slain").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(guiGraphics, font, slainLabel, slayX - 12 - font.width(slainLabel), sValueY - 1, 10583368, 12093780, 14924159, 16771009);
      this.habitatBoxX = habitatListLeft;
      this.habitatBoxY = habitatListTop;
      guiGraphics.enableScissor(habitatListLeft, habitatListTop, habitatListRight, habitatListBottom + 5);
      float hScale = 0.6F;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(hScale, hScale, 1.0F);
      int hScaledLeft = (int)((float)habitatListLeft / hScale);
      int hTextY = (int)((float)(habitatListTop + 1) / hScale) - (int)this.habitatScroll;
      int hLineHeight = 9;

      for (String line : this.habitatLines) {
         guiGraphics.drawString(font, line, hScaledLeft, hTextY, 8147758, false);
         hTextY += hLineHeight;
      }

      guiGraphics.pose().popPose();
      guiGraphics.disableScissor();
      int iconX = leftPos + 62;
      int iconY = topPos + 90;
      guiGraphics.blit(this.largeIcon, iconX, iconY, 0.0F, 0.0F, 72, 72, 72, 72);
      int loreTextLeft = leftPos + 65;
      int loreTextTop = topPos + 210;
      Component characteristicsLabel = Component.translatable("screen.monsterexpansion.guidebook.label.characteristics")
         .copy()
         .withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(guiGraphics, font, characteristicsLabel, loreTextLeft, loreTextTop - 9 - 6, 10583368, 12093780, 14924159, 16771009);
      int loreTextBottom = topPos + 255;
      int loreTextRight = loreTextLeft + this.loreTextWidth;
      guiGraphics.enableScissor(loreTextLeft - 4, loreTextTop - 2, loreTextRight, loreTextBottom);
      float scale = 0.7F;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().scale(scale, scale, 1.0F);
      int scaledLeft = (int)((float)loreTextLeft / scale);
      int textY = (int)((float)loreTextTop / scale) - (int)this.loreScroll;

      for (FormattedCharSequence line : this.wrappedLoreText) {
         guiGraphics.drawString(font, line, scaledLeft, textY, 8147758, false);
         textY += 9;
      }

      guiGraphics.pose().popPose();
      guiGraphics.disableScissor();
   }

   @Override
   public void mouseClicked(double mouseX, double mouseY, int button) {
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (mouseX >= (double)this.habitatBoxX
         && mouseX <= (double)(this.habitatBoxX + 220)
         && mouseY >= (double)this.habitatBoxY
         && mouseY <= (double)(this.habitatBoxY + 25)) {
         float hScale = 0.6F;
         int hLineHeight = (int)(9.0F * hScale);
         int habitatTotalHeight = (int)((float)(this.habitatLines.size() * 9) * hScale);
         int maxHabitatScroll = Math.max(0, habitatTotalHeight - 25);
         this.habitatScroll -= (float)(delta * 9.0 * (double)hScale);
         this.habitatScroll = Mth.clamp(this.habitatScroll, 0.0F, (float)maxHabitatScroll);
         return true;
      } else {
         int maxScroll = Math.max(0, this.loreTotalHeight - this.loreVisibleHeight);
         this.loreScroll -= (float)(delta * 9.0);
         this.loreScroll = Mth.clamp(this.loreScroll, 0.0F, (float)maxScroll);
         return true;
      }
   }
}

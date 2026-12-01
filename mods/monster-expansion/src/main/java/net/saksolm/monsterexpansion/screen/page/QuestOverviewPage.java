package net.saksolm.monsterexpansion.screen.page;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.advancements.AdvancementHolder;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.client.ClientQuestData;
import net.saksolm.monsterexpansion.data.QuestDataManager;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ServerboundStartQuestPacket;
import net.saksolm.monsterexpansion.quest.reward.RewardEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.QuestEntry;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class QuestOverviewPage implements IPage {
   private static final int TAB_TEX_W = 44;
   private static final int TAB_TEX_H = 18;
   private static final int TAB_TOP_NORMAL = 8147758;
   private static final int TAB_BOT_NORMAL = 9857596;
   private static final int TAB_HI_NORMAL = 14924159;
   private static final int TAB_SH_NORMAL = 16771009;
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;
   private static final int R_BASE = 250;
   private static final int R_ZONE = 218;
   private static final ResourceLocation GUIDEBOOK_STAR = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_star.png");
   private static final int STAR_SIZE = 7;
   private static final int STAR_GAP = 2;
   private static final int DIFF_STARS_Y = 168;
   private static final int DIFF_FIXED_X = 388;
   private static final int BIG_ICON_SIZE = 72;
   private static final int ICON_GAP_2 = 4;
   private static final int ICON_OVERLAP_3 = 20;
   private static final int COND_BOX_LEFT = 276;
   private static final int COND_BOX_RIGHT = 345;
   private static final int COND_BOX_WIDTH = 69;
   private static final int COND_BOX_HEIGHT = 15;
   private static final int COND_BOX_Y = 168;
   private static final float COND_SCALE = 0.6F;
   private static final int BIOME_BOX_LEFT = 276;
   private static final int BIOME_BOX_RIGHT = 345;
   private static final int BIOME_BOX_WIDTH = 69;
   private static final int BIOME_BOX_HEIGHT = 15;
   private static final int BIOME_BOX_Y = 203;
   private static final float BIOME_SCALE = 0.6F;
   private static final int DESC_X = 276;
   private static final int DESC_WIDTH = 140;
   private static final int DESC_Y_TOP = 239;
   private static final int DESC_Y_BOTTOM = 269;
   private static final int DESC_VISIBLE_H = 30;
   private static final float DESC_SCALE = 0.7F;
   private static final ResourceLocation QUEST_START_BUTTON = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_quest_start_button.png");
   private static final int BTN_W = 29;
   private static final int BTN_FULL_H = 62;
   private static final int BTN_STATE_H = 31;
   private static final int BTN_X = 428;
   private static final int BTN_Y = 240;
   private final Supplier<QuestEntry> entrySupplier;
   private QuestEntry lastEntry = null;
   private List<String> locationLines = new ArrayList<>();
   private List<FormattedCharSequence> wrappedDesc = new ArrayList<>();
   private int descTotalH = 0;
   private List<String> lastCondDisplay = List.of();
   private float condScroll = 0.0F;
   private float biomeScroll = 0.0F;
   private float descScroll = 0.0F;
   private int condAbsLeft;
   private int condAbsTop;
   private int biomeAbsLeft;
   private int biomeAbsTop;
   private int descAbsLeft;
   private int descAbsTop;
   private int btnAbsLeft;
   private int btnAbsTop;
   private int btnAbsRight;

   public QuestOverviewPage(Supplier<QuestEntry> entrySupplier) {
      this.entrySupplier = entrySupplier;
   }

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.overview");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return null;
   }

   @Override
   public int getTabTextureWidth() {
      return 44;
   }

   @Override
   public int getTabTextureHeight() {
      return 18;
   }

   @Override
   public int getTabOffsetX() {
      return 285;
   }

   @Override
   public int getTabOffsetY() {
      return 24;
   }

   @Override
   public void renderTab(GuiGraphics guiGraphics, Font font, int x, int y, boolean isSelected, int mouseX, int mouseY) {
      boolean lit = isSelected || mouseX >= x && mouseX <= x + this.getTabWidth() && mouseY >= y && mouseY <= y + this.getTabHeight();
      int topColor = lit ? 10583368 : 8147758;
      int botColor = lit ? 12093780 : 9857596;
      int hiColor = lit ? 14924159 : 14924159;
      int shColor = lit ? 16771009 : 16771009;
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.overview").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (44 - font.width(text)) / 2;
      int centeredY = y + (9 - 9) / 2 - 2;
      TextEffects.drawBevelText(guiGraphics, font, text, centeredX, centeredY, topColor, botColor, hiColor, shColor);
   }

   @Override
   public void renderPage(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
      QuestEntry entry = this.entrySupplier.get();
      if (entry != null) {
         if (entry != this.lastEntry) {
            this.lastEntry = entry;
            this.condScroll = this.biomeScroll = this.descScroll = 0.0F;
            this.locationLines = loadLocationLines(entry);
            this.wrappedDesc = font.split(entry.description, 200);
            this.descTotalH = this.wrappedDesc.size() * 9;
         }

         int rBase = leftPos + 250;
         Component styledName = entry.name.copy().withStyle(TextEffects.guidebookFontStyle());
         int nameX = rBase + (218 - font.width(styledName)) / 2;
         TextEffects.drawBevelText(guiGraphics, font, styledName, nameX, topPos + 46, 8019508, 10583368, 14924159, 16771009);
         Component styledObjective = entry.objective.copy().withStyle(TextEffects.guidebookFontStyle());
         int objectiveX = rBase + (218 - font.width(styledObjective)) / 2;
         TextEffects.drawBevelText(guiGraphics, font, styledObjective, objectiveX, topPos + 46 + 9 + 3, 8019508, 10583368, 14924159, 16771009);
         List<MonsterRef> objectives = entry.objectives;
         int n = Math.min(objectives.size(), 3);
         if (n > 0) {
            int iconY = topPos + 73;
            if (n == 1) {
               blitBigIcon(guiGraphics, objectives.get(0), rBase + 73, iconY);
            } else if (n == 2) {
               int totalW = 148;
               int startX = rBase + (218 - totalW) / 2;
               blitBigIcon(guiGraphics, objectives.get(0), startX, iconY);
               blitBigIcon(guiGraphics, objectives.get(1), startX + 72 + 4, iconY);
            } else {
               int totalW = 176;
               int startX = rBase + (218 - totalW) / 2;
               int midX = startX + 72 - 20;
               int rightX = startX + 104;
               blitBigIcon(guiGraphics, objectives.get(0), startX, iconY);
               blitBigIcon(guiGraphics, objectives.get(2), rightX, iconY);
               blitBigIcon(guiGraphics, objectives.get(1), midX, iconY);
            }
         }

         int starsY = topPos + 168;
         int totalStarsW = entry.difficulty * 7 + Math.max(0, entry.difficulty - 1) * 2;
         int starsCenterX = leftPos + 388 + 12;
         int starsX = starsCenterX - totalStarsW / 2;
         Component diffLabel = Component.translatable("screen.monsterexpansion.guidebook.label.difficulty").copy().withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(
            guiGraphics, font, diffLabel, starsCenterX - font.width(diffLabel) / 2, starsY - 9 - 4, 10583368, 12093780, 14924159, 16771009
         );

         for (int i = 0; i < entry.difficulty; i++) {
            guiGraphics.blit(GUIDEBOOK_STAR, starsX + i * 9, starsY, 0.0F, 0.0F, 7, 7, 7, 7);
         }

         int timeLimitY = starsY + 7 + 34;
         String timeLimitValue = String.valueOf(entry.timeLimit);
         int tlNumW = font.width(timeLimitValue);
         guiGraphics.drawString(font, timeLimitValue, starsCenterX - tlNumW / 2 - 19, timeLimitY, 8147758, false);
         Component timeLimitLabel = Component.translatable("screen.monsterexpansion.guidebook.label.time_limit")
            .copy()
            .withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(
            guiGraphics, font, timeLimitLabel, starsCenterX - font.width(timeLimitLabel) / 2, timeLimitY - 9 - 3, 10583368, 12093780, 14924159, 16771009
         );
         Component minutesText = Component.translatable("screen.monsterexpansion.guidebook.label.minutes").copy().withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(guiGraphics, font, minutesText, starsCenterX + tlNumW / 2 - 10, timeLimitY - 1, 10583368, 12093780, 14924159, 16771009);
         List<String> condDisplay = new ArrayList<>();
         List<Integer> condColors = new ArrayList<>();
         String playerCountStr = entry.maxPlayers == 1
            ? Component.translatable("screen.monsterexpansion.guidebook.label.player_single").getString()
            : Component.translatable("screen.monsterexpansion.guidebook.label.player_multi", new Object[]{entry.maxPlayers}).getString();
         condDisplay.add(playerCountStr);
         condColors.add(8147758);

         for (String c : entry.conditions) {
            condDisplay.add(c);
            condColors.add(8147758);
         }

         String donePrefix = Component.translatable("screen.monsterexpansion.guidebook.label.done").getString();
         String unknownPrefix = Component.translatable("screen.monsterexpansion.guidebook.label.unknown").getString();
         String advLabel = Component.translatable("screen.monsterexpansion.guidebook.label.advancement_prefix").getString();
         String completeLabel = Component.translatable("screen.monsterexpansion.guidebook.label.complete_prefix").getString();

         for (QuestEntry.Prerequisite p : entry.prerequisites) {
            boolean done = p.type() == QuestEntry.PrerequisiteType.QUEST ? ClientQuestData.hasCompleted(p.id()) : ClientQuestData.hasAdvancement(p.id());
            String prereqTypeLabel = p.type() == QuestEntry.PrerequisiteType.ADVANCEMENT ? advLabel : completeLabel;
            String prereqName = p.type() == QuestEntry.PrerequisiteType.ADVANCEMENT
               ? resolveAdvancementTitle(p.id(), p.displayName().getString())
               : resolveQuestTitle(p.id(), p.displayName().getString());
            condDisplay.add((done ? donePrefix : unknownPrefix) + prereqTypeLabel + prereqName);
            condColors.add(done ? 4880954 : 9134144);
         }

         if (entry.oneTime && !entry.id.isEmpty()) {
            boolean alreadyDone = ClientQuestData.hasCompleted(entry.id);
            condDisplay.add(
               alreadyDone
                  ? Component.translatable("screen.monsterexpansion.guidebook.label.already_completed").getString()
                  : Component.translatable("screen.monsterexpansion.guidebook.label.one_time_quest").getString()
            );
            condColors.add(alreadyDone ? 4880954 : 8147758);
         }

         boolean locked = false;
         if (entry.oneTime && !entry.id.isEmpty() && ClientQuestData.hasCompleted(entry.id)) {
            locked = true;
         }

         if (!locked && !entry.prerequisitesMet(ClientQuestData::hasCompleted, ClientQuestData::hasAdvancement)) {
            locked = true;
         }

         this.lastCondDisplay = condDisplay;
         this.renderScrollBox(
            guiGraphics,
            font,
            leftPos,
            topPos,
            276,
            345,
            168,
            15,
            0.6F,
            Component.translatable("screen.monsterexpansion.guidebook.label.conditions"),
            condDisplay,
            condColors,
            this.condScroll,
            (al, at) -> {
               this.condAbsLeft = al;
               this.condAbsTop = at;
            }
         );
         List<String> locationDisplay = this.locationLines.isEmpty()
            ? List.of(Component.translatable("screen.monsterexpansion.guidebook.label.no_locations").getString())
            : this.locationLines;
         this.renderScrollBox(
            guiGraphics,
            font,
            leftPos,
            topPos,
            276,
            345,
            203,
            15,
            0.6F,
            Component.translatable("screen.monsterexpansion.guidebook.label.locations"),
            locationDisplay,
            this.biomeScroll,
            (al, at) -> {
               this.biomeAbsLeft = al;
               this.biomeAbsTop = at;
            }
         );
         this.renderDescription(guiGraphics, font, leftPos, topPos);
         this.btnAbsLeft = leftPos + 428;
         this.btnAbsTop = topPos + 240;
         this.btnAbsRight = this.btnAbsLeft + 29;
         boolean btnHovered = !locked && mouseX >= this.btnAbsLeft && mouseX < this.btnAbsRight && mouseY >= this.btnAbsTop && mouseY < this.btnAbsTop + 31;
         int btnVOffset = !locked && btnHovered ? 31 : 0;
         guiGraphics.blit(QUEST_START_BUTTON, this.btnAbsLeft, this.btnAbsTop, 0.0F, (float)btnVOffset, 29, 31, 29, 62);
         if (mouseX >= this.condAbsLeft && mouseX < this.condAbsLeft + 69 && mouseY >= this.condAbsTop && mouseY < this.condAbsTop + 15) {
            float scaledLineH = 9.0F * 0.6F;
            int hoveredIndex = (int)(((float)(mouseY - this.condAbsTop) + this.condScroll * 0.6F) / scaledLineH);
            if (hoveredIndex >= 0 && hoveredIndex < this.lastCondDisplay.size()) {
               String line = this.lastCondDisplay.get(hoveredIndex);
               int textWidth = (int)((float)font.width(line) * 0.6F);
               if (textWidth > 69) {
                  guiGraphics.renderTooltip(font, Component.literal(line), mouseX, mouseY);
               }
            }
         }
      }
   }

   private void renderScrollBox(
      GuiGraphics g,
      Font font,
      int leftPos,
      int topPos,
      int boxLeft,
      int boxRight,
      int boxY,
      int boxHeight,
      float scale,
      Component labelComp,
      List<String> lines,
      float scroll,
      BiConsumer<Integer, Integer> cachePosOut
   ) {
      this.renderScrollBox(g, font, leftPos, topPos, boxLeft, boxRight, boxY, boxHeight, scale, labelComp, lines, null, scroll, cachePosOut);
   }

   private void renderScrollBox(
      GuiGraphics g,
      Font font,
      int leftPos,
      int topPos,
      int boxLeft,
      int boxRight,
      int boxY,
      int boxHeight,
      float scale,
      Component labelComp,
      List<String> lines,
      @Nullable List<Integer> lineColors,
      float scroll,
      BiConsumer<Integer, Integer> cachePosOut
   ) {
      int absLeft = leftPos + boxLeft;
      int absTop = topPos + boxY;
      int absRight = leftPos + boxRight;
      int absBottom = absTop + boxHeight;
      cachePosOut.accept(absLeft, absTop);
      Component label = labelComp.copy().withStyle(TextEffects.guidebookFontStyle());
      int boxWidth = boxRight - boxLeft;
      TextEffects.drawBevelText(g, font, label, absLeft + (boxWidth - font.width(label)) / 2, absTop - 9 - 3, 10583368, 12093780, 14924159, 16771009);
      g.enableScissor(absLeft, absTop, absRight, absBottom + 5);
      g.pose().pushPose();
      g.pose().scale(scale, scale, 1.0F);
      int scaledLeft = (int)((float)absLeft / scale);
      int lineY = (int)((float)(absTop + 1) / scale) - (int)scroll;

      for (int i = 0; i < lines.size(); i++) {
         int color = lineColors != null && i < lineColors.size() ? lineColors.get(i) : 8147758;
         g.drawString(font, lines.get(i), scaledLeft, lineY, color, false);
         lineY += 9;
      }

      g.pose().popPose();
      g.disableScissor();
   }

   private void renderDescription(GuiGraphics g, Font font, int leftPos, int topPos) {
      int absLeft = leftPos + 276;
      int absTop = topPos + 239;
      int absRight = absLeft + 140;
      int absBottom = topPos + 269;
      this.descAbsLeft = absLeft;
      this.descAbsTop = absTop;
      Component label = Component.translatable("screen.monsterexpansion.guidebook.label.quest_description").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(g, font, label, absLeft, absTop - 9 - 4, 10583368, 12093780, 14924159, 16771009);
      g.enableScissor(absLeft, absTop, absRight, absBottom);
      g.pose().pushPose();
      g.pose().scale(0.7F, 0.7F, 1.0F);
      int scaledLeft = (int)((float)absLeft / 0.7F);
      int textY = (int)((float)(absTop + 1) / 0.7F) - (int)this.descScroll;

      for (FormattedCharSequence line : this.wrappedDesc) {
         g.drawString(font, line, scaledLeft, textY, 8147758, false);
         textY += 9;
      }

      g.pose().popPose();
      g.disableScissor();
   }

   private static void blitBigIcon(GuiGraphics g, MonsterRef ref, int x, int y) {
      g.blit(ref.bigIcon, x, y, 0.0F, 0.0F, 72, 72, 72, 72);
   }

   private static String resolveAdvancementTitle(String advancementId, String fallback) {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.player.connection != null) {
            AdvancementHolder advancement = mc.player.connection.getAdvancements().get(ResourceLocation.parse(advancementId));
            if (advancement != null && advancement.value().display().isPresent()) {
               return advancement.value().display().get().getTitle().getString();
            }
         }
      } catch (Exception var4) {
      }

      return fallback;
   }

   private static String resolveQuestTitle(String questId, String fallback) {
      for (List<QuestEntry> list : List.of(
         QuestDataManager.INSTANCE.getAssignments(), QuestDataManager.INSTANCE.getOptionals(), QuestDataManager.INSTANCE.getEvents()
      )) {
         for (QuestEntry q : list) {
            if (q.id.equals(questId)) {
               return q.name.getString();
            }
         }
      }

      return fallback;
   }

   private static List<String> loadLocationLines(QuestEntry entry) {
      List<String> lines = new ArrayList<>();

      for (String id : entry.manualBiomes) {
         lines.add(formatLocationName(id));
      }

      if (entry.biomeTag != null) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               Registry<Biome> reg = mc.level.registryAccess().registryOrThrow(Registries.BIOME);
               TagKey<Biome> tag = TagKey.create(Registries.BIOME, entry.biomeTag);
               Optional<Named<Biome>> result = reg.getTag(tag);
               result.ifPresent(holders -> {
                  for (Holder<Biome> h : holders) {
                     h.unwrapKey().ifPresent(k -> lines.add(formatLocationName(k.location().toString())));
                  }
               });
            }
         } catch (Exception var7) {
         }
      }

      for (String id : entry.manualStructures) {
         lines.add(formatLocationName(id));
      }

      if (entry.structureTag != null) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               Registry<Structure> reg = mc.level.registryAccess().registryOrThrow(Registries.STRUCTURE);
               TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, entry.structureTag);
               Optional<Named<Structure>> result = reg.getTag(tag);
               result.ifPresent(holders -> {
                  for (Holder<Structure> h : holders) {
                     h.unwrapKey().ifPresent(k -> lines.add(formatLocationName(k.location().toString())));
                  }
               });
            }
         } catch (Exception var6) {
         }
      }

      return lines;
   }

   private static String formatLocationName(String raw) {
      int colon = raw.indexOf(58);
      String stripped = colon >= 0 ? raw.substring(colon + 1) : raw;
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

      return sb.toString();
   }

   @Override
   public void mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0) {
         QuestEntry entry = this.entrySupplier.get();
         if (entry != null) {
            if (mouseX >= (double)this.btnAbsLeft
               && mouseX < (double)this.btnAbsRight
               && mouseY >= (double)this.btnAbsTop
               && mouseY < (double)(this.btnAbsTop + 31)) {
               boolean isLocked = entry.oneTime && !entry.id.isEmpty() && ClientQuestData.hasCompleted(entry.id);
               if (!isLocked && !entry.prerequisitesMet(ClientQuestData::hasCompleted, ClientQuestData::hasAdvancement)) {
                  isLocked = true;
               }

               if (!isLocked) {
                  sendAcceptQuestPacket(entry);
               }
            }
         }
      }
   }

   private static void sendAcceptQuestPacket(QuestEntry entry) {
      List<ResourceLocation> entityIds = new ArrayList<>();
      List<Boolean> temperedFlags = new ArrayList<>();
      List<Float> scaleValues = new ArrayList<>();

      for (MonsterRef ref : entry.objectives) {
         entityIds.add(ref.entityId);
         temperedFlags.add(ref.tempered);
         scaleValues.add(ref.scale);
      }

      List<ResourceLocation> biomeIds = new ArrayList<>();

      for (String id : entry.manualBiomes) {
         try {
            biomeIds.add(ResourceLocation.parse(id));
         } catch (Exception var14) {
         }
      }

      if (entry.biomeTag != null) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               Registry<Biome> reg = mc.level.registryAccess().registryOrThrow(Registries.BIOME);
               Optional<Named<Biome>> result = reg.getTag(TagKey.create(Registries.BIOME, entry.biomeTag));
               result.ifPresent(holders -> {
                  for (Holder<Biome> h : holders) {
                     h.unwrapKey().ifPresent(k -> biomeIds.add(k.location()));
                  }
               });
            }
         } catch (Exception var13) {
         }
      }

      List<ResourceLocation> structureIds = new ArrayList<>();

      for (String id : entry.manualStructures) {
         try {
            structureIds.add(ResourceLocation.parse(id));
         } catch (Exception var12) {
         }
      }

      if (entry.structureTag != null) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               Registry<Structure> reg = mc.level.registryAccess().registryOrThrow(Registries.STRUCTURE);
               Optional<Named<Structure>> result = reg.getTag(TagKey.create(Registries.STRUCTURE, entry.structureTag));
               result.ifPresent(holders -> {
                  for (Holder<Structure> h : holders) {
                     h.unwrapKey().ifPresent(k -> structureIds.add(k.location()));
                  }
               });
            }
         } catch (Exception var11) {
         }
      }

      List<ServerboundStartQuestPacket.RewardData> rewardData = new ArrayList<>();

      for (RewardEntry r : entry.rewards) {
         ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(r.item().get());
         if (itemId != null) {
            rewardData.add(new ServerboundStartQuestPacket.RewardData(itemId, r.minCount(), r.maxCount(), r.chance()));
         }
      }

      List<String> questPrereqIds = new ArrayList<>();
      List<String> advancementPrereqIds = new ArrayList<>();

      for (QuestEntry.Prerequisite p : entry.prerequisites) {
         if (p.type() == QuestEntry.PrerequisiteType.ADVANCEMENT) {
            advancementPrereqIds.add(p.id());
         } else {
            questPrereqIds.add(p.id());
         }
      }

      boolean prereqOr = entry.prerequisiteMode == QuestEntry.PrerequisiteMode.OR;
      ModNetwork.sendToServer(
         new ServerboundStartQuestPacket(
            entityIds,
            temperedFlags,
            scaleValues,
            entry.timeLimit,
            entry.maxPlayers,
            biomeIds,
            structureIds,
            rewardData,
            entry.id,
            questPrereqIds,
            advancementPrereqIds,
            prereqOr,
            entry.oneTime
         )
      );
      Minecraft.getInstance().setScreen(null);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      QuestEntry entry = this.entrySupplier.get();
      if (entry == null) {
         return false;
      } else if (mouseX >= (double)this.condAbsLeft
         && mouseX < (double)(this.condAbsLeft + 69)
         && mouseY >= (double)this.condAbsTop
         && mouseY < (double)(this.condAbsTop + 15)) {
         float maxScroll = Math.max(0.0F, (float)((entry.conditions.size() + 1) * 9) - 24.999998F);
         this.condScroll -= (float)(delta * 9.0 * 0.6F);
         this.condScroll = Mth.clamp(this.condScroll, 0.0F, maxScroll);
         return true;
      } else if (mouseX >= (double)this.biomeAbsLeft
         && mouseX < (double)(this.biomeAbsLeft + 69)
         && mouseY >= (double)this.biomeAbsTop
         && mouseY < (double)(this.biomeAbsTop + 15)) {
         float maxScroll = Math.max(0.0F, (float)(this.locationLines.size() * 9) - 24.999998F);
         this.biomeScroll -= (float)(delta * 9.0 * 0.6F);
         this.biomeScroll = Mth.clamp(this.biomeScroll, 0.0F, maxScroll);
         return true;
      } else if (mouseX >= (double)this.descAbsLeft
         && mouseX < (double)(this.descAbsLeft + 140)
         && mouseY >= (double)this.descAbsTop
         && mouseY < (double)(this.descAbsTop + 30)) {
         float maxScroll = Math.max(0.0F, (float)this.descTotalH - 42.857143F);
         this.descScroll -= (float)(delta * 9.0);
         this.descScroll = Mth.clamp(this.descScroll, 0.0F, maxScroll);
         return true;
      } else {
         return false;
      }
   }
}

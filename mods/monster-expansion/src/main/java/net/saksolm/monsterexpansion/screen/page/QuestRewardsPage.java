package net.saksolm.monsterexpansion.screen.page;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.client.ClientQuestData;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ServerboundStartQuestPacket;
import net.saksolm.monsterexpansion.quest.reward.RewardEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.QuestEntry;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class QuestRewardsPage implements IPage {
   private static final int TAB_TEX_W = 38;
   private static final int TAB_TEX_H = 18;
   private static final int TAB_TOP_NORMAL = 8147758;
   private static final int TAB_BOT_NORMAL = 9857596;
   private static final int TAB_HI_NORMAL = 14924159;
   private static final int TAB_SH_NORMAL = 16771009;
   private static final int TAB_TOP_LIT = 10583368;
   private static final int TAB_BOT_LIT = 12093780;
   private static final int TAB_HI_LIT = 14924159;
   private static final int TAB_SH_LIT = 16771009;
   private static final int BOX_LEFT = 275;
   private static final int BOX_RIGHT = 442;
   private static final int BOX_TOP = 89;
   private static final int BOX_BOTTOM = 232;
   private static final int BOX_WIDTH = 167;
   private static final int BOX_HEIGHT = 143;
   private static final int ROW_HEIGHT = 16;
   private static final int COL_ITEM = 3;
   private static final int COL_COUNT_CENTER = 75;
   private static final int COL_CHANCE_CENTER = 140;
   private static final ResourceLocation QUEST_START_BUTTON = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_quest_start_button.png");
   private static final int BTN_W = 29;
   private static final int BTN_FULL_H = 62;
   private static final int BTN_STATE_H = 31;
   private static final int BTN_X = 428;
   private static final int BTN_Y = 240;
   private final Supplier<QuestEntry> entrySupplier;
   private float scroll = 0.0F;
   private int boxAbsLeft;
   private int boxAbsTop;
   private int btnAbsLeft;
   private int btnAbsTop;
   private int btnAbsRight;

   public QuestRewardsPage(Supplier<QuestEntry> entrySupplier) {
      this.entrySupplier = entrySupplier;
   }

   @Override
   public Component getTabName() {
      return Component.translatable("screen.monsterexpansion.guidebook.tab.rewards");
   }

   @Override
   public ResourceLocation getTabTexture() {
      return null;
   }

   @Override
   public int getTabTextureWidth() {
      return 38;
   }

   @Override
   public int getTabTextureHeight() {
      return 18;
   }

   @Override
   public int getTabOffsetX() {
      return 390;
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
      Component text = Component.translatable("screen.monsterexpansion.guidebook.tab.rewards").copy().withStyle(TextEffects.guidebookFontStyle());
      int centeredX = x + (38 - font.width(text)) / 2;
      int centeredY = y + (9 - 9) / 2 - 2;
      TextEffects.drawBevelText(guiGraphics, font, text, centeredX, centeredY, topColor, botColor, hiColor, shColor);
   }

   @Override
   public void renderPage(GuiGraphics guiGraphics, Font font, int leftPos, int topPos, int mouseX, int mouseY) {
      QuestEntry entry = this.entrySupplier.get();
      if (entry != null) {
         int absLeft = leftPos + 275;
         int absTop = topPos + 89;
         int absRight = leftPos + 442;
         int absBottom = topPos + 232;
         this.boxAbsLeft = absLeft;
         this.boxAbsTop = absTop;
         int rBase = leftPos + 250;
         int rZone = 218;
         Component styledName = entry.name.copy().withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(
            guiGraphics, font, styledName, rBase + (rZone - font.width(styledName)) / 2, topPos + 46, 8019508, 10583368, 14924159, 16771009
         );
         Component styledObjective = entry.objective.copy().withStyle(TextEffects.guidebookFontStyle());
         TextEffects.drawBevelText(
            guiGraphics,
            font,
            styledObjective,
            rBase + (rZone - font.width(styledObjective)) / 2,
            topPos + 46 + 9 + 3,
            8019508,
            10583368,
            14924159,
            16771009
         );
         String[] headerKeys = new String[]{
            "screen.monsterexpansion.guidebook.label.item", "screen.monsterexpansion.guidebook.label.count", "screen.monsterexpansion.guidebook.label.chance"
         };
         int[] centers = new int[]{11, 75, 140};

         for (int i = 0; i < headerKeys.length; i++) {
            Component label = Component.translatable(headerKeys[i]).copy().withStyle(TextEffects.guidebookFontStyle());
            TextEffects.drawBevelText(
               guiGraphics, font, label, absLeft + centers[i] - font.width(label) / 2, absTop - 9 - 6, 10583368, 12093780, 14924159, 16771009
            );
         }

         guiGraphics.enableScissor(absLeft, absTop, absRight, absBottom);
         ItemStack hoveredItem = null;
         int hoveredMouseX = mouseX;
         int hoveredMouseY = mouseY;
         int rowY = absTop - (int)this.scroll;

         for (RewardEntry reward : entry.rewards) {
            if (rowY + 16 > absTop && rowY < absBottom) {
               ItemStack stack = new ItemStack((ItemLike)reward.item().get(), 1);
               int itemX = absLeft + 3;
               int itemY = rowY + 0;
               guiGraphics.renderItem(stack, itemX, itemY);
               if (mouseX >= itemX && mouseX < itemX + 16 && mouseY >= Math.max(itemY, absTop) && mouseY < Math.min(itemY + 16, absBottom)) {
                  hoveredItem = stack;
                  hoveredMouseX = mouseX;
                  hoveredMouseY = mouseY;
               }

               String countStr = reward.minCount() == reward.maxCount() ? String.valueOf(reward.minCount()) : reward.minCount() + "-" + reward.maxCount();
               String chanceStr = String.format("%.0f%%", reward.chance() * 100.0F);
               int textY = rowY + (18 - 9) / 2;
               int countX = absLeft + 75 - font.width(countStr) / 2;
               int chanceX = absLeft + 140 - font.width(chanceStr) / 2;
               TextEffects.drawSplitText(guiGraphics, font, countStr, countX, textY, 10250810, 5913116);
               TextEffects.drawSplitText(guiGraphics, font, chanceStr, chanceX, textY, 10250810, 5913116);
               rowY += 16;
            } else {
               rowY += 16;
            }
         }

         guiGraphics.disableScissor();
         if (hoveredItem != null) {
            guiGraphics.renderTooltip(font, hoveredItem, hoveredMouseX, hoveredMouseY);
         }

         boolean locked = false;
         if (entry.oneTime && !entry.id.isEmpty() && ClientQuestData.hasCompleted(entry.id)) {
            locked = true;
         }

         if (!locked && !entry.prerequisitesMet(ClientQuestData::hasCompleted, ClientQuestData::hasAdvancement)) {
            locked = true;
         }

         this.btnAbsLeft = leftPos + 428;
         this.btnAbsTop = topPos + 240;
         this.btnAbsRight = this.btnAbsLeft + 29;
         boolean btnHovered = !locked && mouseX >= this.btnAbsLeft && mouseX < this.btnAbsRight && mouseY >= this.btnAbsTop && mouseY < this.btnAbsTop + 31;
         int btnVOffset = !locked && btnHovered ? 31 : 0;
         guiGraphics.blit(QUEST_START_BUTTON, this.btnAbsLeft, this.btnAbsTop, 0.0F, (float)btnVOffset, 29, 31, 29, 62);
      }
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
      } else if (mouseX >= (double)this.boxAbsLeft
         && mouseX < (double)(this.boxAbsLeft + 167)
         && mouseY >= (double)this.boxAbsTop
         && mouseY < (double)(this.boxAbsTop + 143)) {
         float maxScroll = Math.max(0.0F, (float)(entry.rewards.size() * 16 - 143));
         this.scroll -= (float)(delta * 9.0);
         this.scroll = Mth.clamp(this.scroll, 0.0F, maxScroll);
         return true;
      } else {
         return false;
      }
   }
}

package net.saksolm.monsterexpansion.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.saksolm.monsterexpansion.data.MonsterologyDataManager;
import net.saksolm.monsterexpansion.data.QuestDataManager;
import net.saksolm.monsterexpansion.screen.entry.DropEntry;
import net.saksolm.monsterexpansion.screen.entry.EffectEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterEntry;
import net.saksolm.monsterexpansion.screen.entry.MonsterRef;
import net.saksolm.monsterexpansion.screen.entry.MonsterologyEntry;
import net.saksolm.monsterexpansion.screen.entry.QuestEntry;
import net.saksolm.monsterexpansion.screen.entry.RemedyEntry;
import net.saksolm.monsterexpansion.screen.page.ConsumablesPage;
import net.saksolm.monsterexpansion.screen.page.EffectsPage;
import net.saksolm.monsterexpansion.screen.page.IPage;
import net.saksolm.monsterexpansion.screen.page.QuestOverviewPage;
import net.saksolm.monsterexpansion.screen.page.QuestRewardsPage;
import net.saksolm.monsterexpansion.screen.page.QuestScrollPanel;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class GuidebookScreen extends Screen {
   private static final ResourceLocation GUIDEBOOK_CLOSED = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_closed.png");
   private static final ResourceLocation GUIDEBOOK_OPEN = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_open.png");
   private static final ResourceLocation GUIDEBOOK_MONSTER_OVERLAY = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_ecology_overlay.png");
   private static final ResourceLocation GUIDEBOOK_PHYSIOLOGY_OVERLAY = ResourceLocation.fromNamespaceAndPath(
      "monsterexpansion", "textures/gui/guidebook_physiology_overlay.png"
   );
   private static final ResourceLocation GUIDEBOOK_PHYSIOLOGY_ELEMENT_OVERLAY = ResourceLocation.fromNamespaceAndPath(
      "monsterexpansion", "textures/gui/guidebook_physiology_element_overlay.png"
   );
   private static final ResourceLocation GUIDEBOOK_DROPS_OVERLAY = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_drops_overlay.png");
   private static final ResourceLocation GUIDEBOOK_EFFECTS_OVERLAY = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_effects_overlay.png");
   private static final ResourceLocation GUIDEBOOK_QUESTS_OVERVIEW_OVERLAY = ResourceLocation.fromNamespaceAndPath(
      "monsterexpansion", "textures/gui/guidebook_quests_overview_overlay.png"
   );
   private static final ResourceLocation GUIDEBOOK_QUESTS_REWARDS_OVERLAY = ResourceLocation.fromNamespaceAndPath(
      "monsterexpansion", "textures/gui/guidebook_quests_rewards_overlay.png"
   );
   private static final ResourceLocation GUIDEBOOK_MONSTER_BOX = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_monster_box.png");
   private static final ResourceLocation GUIDEBOOK_BACK_BUTTON = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_back_button.png");
   private static final int BACK_BTN_W = 18;
   private static final int BACK_BTN_H = 20;
   private static final int BACK_BTN_STATE_H = 10;
   private static final ResourceLocation GUIDEBOOK_QUEST_TYPE_BOX = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/guidebook_quest_type_box.png");
   private static final int QUEST_TYPE_BOX_W = 138;
   private static final int QUEST_TYPE_BOX_FULL_H = 32;
   private static final int QUEST_TYPE_BOX_STATE_H = 16;
   private GuidebookScreen.GuiState currentState = GuidebookScreen.GuiState.MAIN_MENU;
   private static final int GUI_WIDTH_OPEN = 500;
   private static final int GUI_WIDTH_CLOSED = 500;
   private static final int GUI_HEIGHT = 300;
   private int leftPos = 0;
   private int topPos = 0;
   private final int TEXT_COLOR = 4144959;
   private final int LINK_COLOR = 255;
   private final int HOVER_COLOR = 8913151;
   private static final int MONSTERS_PER_ROW = 5;
   private static final int MONSTER_ROW_HEIGHT = 37;
   private int monsterScrollRow = 0;
   private List<MonsterEntry> allMonsters = new ArrayList<>();
   private MonsterEntry selectedMonster = null;
   private int selectedPageIndex = 0;
   private int monsterInfoButtonX;
   private int monsterInfoButtonY;
   private int monsterInfoButtonW;
   private int monsterInfoButtonH;
   private int pathologyButtonX;
   private int pathologyButtonY;
   private int pathologyButtonW;
   private int pathologyButtonH;
   private int questsButtonX;
   private int questsButtonY;
   private int questsButtonW;
   private int questsButtonH;
   private int backButtonX;
   private int backButtonY;
   private int backButtonW;
   private int backButtonH;
   private List<IPage> pathologyPages = new ArrayList<>();
   private int selectedPathologyPageIndex = 0;
   private int questAssignmentsButtonX;
   private int questAssignmentsButtonY;
   private int questAssignmentsButtonW;
   private int questAssignmentsButtonH;
   private int questOptionalsButtonX;
   private int questOptionalsButtonY;
   private int questOptionalsButtonW;
   private int questOptionalsButtonH;
   private int questEventsButtonX;
   private int questEventsButtonY;
   private int questEventsButtonW;
   private int questEventsButtonH;
   private int questAssignmentsBoxX;
   private int questAssignmentsBoxY;
   private int questOptionalsBoxX;
   private int questOptionalsBoxY;
   private int questEventsBoxX;
   private int questEventsBoxY;
   private List<IPage> questDetailPages = new ArrayList<>();
   private QuestEntry selectedQuestEntry = null;
   private int selectedQuestDetailPageIndex = 0;
   private QuestScrollPanel questScrollPanel;
   private static final Component discombobulatedDescription = Component.translatable("effect.monsterexpansion.discombobulated.guidebook_description");
   private static final Component stunnedDescription = Component.translatable("effect.monsterexpansion.stunned.guidebook_description");
   private static final Component bleedingDescription = Component.translatable("effect.monsterexpansion.bleeding.guidebook_description");
   private static final Component flareveinDescription = Component.translatable("effect.monsterexpansion.flarevein.guidebook_description");
   private static final Component frostveinDescription = Component.translatable("effect.monsterexpansion.frostvein.guidebook_description");
   private static final int MI_TOP_NORMAL = 4917760;
   private static final int MI_BOT_NORMAL = 6819331;
   private static final int MI_TOP_HOVER = 4917760;
   private static final int MI_BOT_HOVER = 6819331;
   private static final int MI_DIM = 14564400;
   private static final int MI_BRIGHT = 9903116;

   public GuidebookScreen() {
      super(Component.translatable("screen.monsterexpansion.guidebook.title"));
   }

   private int currentGuiWidth() {
      return this.currentState == GuidebookScreen.GuiState.MAIN_MENU ? 500 : 500;
   }

   protected void init() {
      super.init();
      this.leftPos = (this.width - this.currentGuiWidth()) / 2;
      this.topPos = (this.height - 300) / 2;
      this.monsterInfoButtonW = this.font.width(Component.translatable("screen.monsterexpansion.guidebook.monsterology").getString());
      this.monsterInfoButtonH = 9;
      this.monsterInfoButtonX = this.leftPos + (this.currentGuiWidth() - this.monsterInfoButtonW) / 2;
      this.monsterInfoButtonY = this.topPos + 134;
      this.pathologyButtonW = this.font.width(Component.translatable("screen.monsterexpansion.guidebook.pathology").getString());
      this.pathologyButtonH = 9;
      this.pathologyButtonX = this.leftPos + (this.currentGuiWidth() - this.pathologyButtonW) / 2;
      this.pathologyButtonY = this.monsterInfoButtonY + 32;
      this.questsButtonW = this.font.width(Component.translatable("screen.monsterexpansion.guidebook.quests").getString());
      this.questsButtonH = 9;
      this.questsButtonX = this.leftPos + (this.currentGuiWidth() - this.questsButtonW) / 2;
      this.questsButtonY = this.pathologyButtonY + 32;
      int questCenterX = this.leftPos + 140;
      int questButtonBaseY = this.topPos + 94;
      int questButtonGap = 20;
      this.questAssignmentsButtonW = this.font.width(Component.translatable("screen.monsterexpansion.guidebook.assignments").getString());
      this.questAssignmentsButtonH = 9;
      this.questAssignmentsButtonX = questCenterX - this.questAssignmentsButtonW / 2;
      this.questAssignmentsButtonY = questButtonBaseY;
      this.questAssignmentsBoxX = questCenterX - 69;
      this.questAssignmentsBoxY = this.questAssignmentsButtonY - (16 - 9) / 2;
      this.questOptionalsButtonW = this.font.width(Component.translatable("screen.monsterexpansion.guidebook.optionals").getString());
      this.questOptionalsButtonH = 9;
      this.questOptionalsButtonX = questCenterX - this.questOptionalsButtonW / 2;
      this.questOptionalsButtonY = this.questAssignmentsButtonY + 16 + questButtonGap;
      this.questOptionalsBoxX = questCenterX - 69;
      this.questOptionalsBoxY = this.questOptionalsButtonY - (16 - 9) / 2;
      this.questEventsButtonW = this.font.width(Component.translatable("screen.monsterexpansion.guidebook.events").getString());
      this.questEventsButtonH = 9;
      this.questEventsButtonX = questCenterX - this.questEventsButtonW / 2;
      this.questEventsButtonY = this.questOptionalsButtonY + 16 + questButtonGap;
      this.questEventsBoxX = questCenterX - 69;
      this.questEventsBoxY = this.questEventsButtonY - (16 - 9) / 2;
      this.backButtonX = this.leftPos + 40;
      this.backButtonY = this.topPos + 260;
      this.backButtonW = 18;
      this.backButtonH = 10;
      this.allMonsters.clear();
      int loreTextWidth = 220;
      int loreVisibleHeight = this.topPos + 250 - (this.topPos + 210);

      for (MonsterologyEntry data : MonsterologyDataManager.INSTANCE.getEntries()) {
         MonsterRef ref = data.ref();
         EntityType<?> entityType = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(ref.entityId);
         MonsterEntry entry = new MonsterEntry(ref.name, ref.entityId, ref.smallIcon, ref.bigIcon);
         List<DropEntry> drops = data.drops()
            .stream()
            .map(d -> d.tailDrop() ? DropEntry.tailDrop(d.item().copy()) : new DropEntry(d.item().copy(), d.rarity(), d.range(), d.chance()))
            .toList();
         entry.buildPages(
            this.font,
            data.lore(),
            ref.name,
            data.title(),
            data.type(),
            data.threatLevel(),
            loreTextWidth,
            loreVisibleHeight,
            data.biomeTag(),
            entityType,
            data.hasElementalEffectiveness(),
            data.hasHitzones(),
            data.silhouetteTexture(),
            data.hitzoneTexture(),
            data.iceEffectiveness(),
            data.fireEffectiveness(),
            drops,
            data.fightingTips()
         );
         this.allMonsters.add(entry);
      }

      this.pathologyPages.clear();
      ResourceLocation rhyzaId = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "rhyza");
      ResourceLocation ignathosId = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "ignathos");
      ResourceLocation leivekilthId = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "leivekilth");
      List<MonsterEntry> bleedMonsters = this.allMonsters.stream().filter(m -> rhyzaId.equals(m.entityId)).collect(Collectors.toList());
      List<MonsterEntry> flareveinMonsters = this.allMonsters.stream().filter(m -> ignathosId.equals(m.entityId)).collect(Collectors.toList());
      List<MonsterEntry> frostveinMonsters = this.allMonsters.stream().filter(m -> leivekilthId.equals(m.entityId)).collect(Collectors.toList());
      this.pathologyPages
         .add(
            new EffectsPage(
               List.of(
                  new EffectEntry(
                     ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/mob_effect/discombobulated.png"),
                     Component.translatable("effect.monsterexpansion.discombobulated"),
                     discombobulatedDescription,
                     18,
                     18,
                     1,
                     List.of(new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.no_remedy"))),
                     new ArrayList<>(this.allMonsters)
                  ),
                  new EffectEntry(
                     ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/mob_effect/stunned.png"),
                     Component.translatable("effect.monsterexpansion.stunned"),
                     stunnedDescription,
                     18,
                     18,
                     3,
                     List.of(new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.no_remedy"))),
                     this.allMonsters
                  ),
                  new EffectEntry(
                     ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/mob_effect/bleeding.png"),
                     Component.translatable("effect.monsterexpansion.bleeding"),
                     bleedingDescription,
                     18,
                     18,
                     2,
                     List.of(
                        new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.dont_move")),
                        new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.crouch"))
                     ),
                     bleedMonsters
                  ),
                  new EffectEntry(
                     ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/mob_effect/flarevein.png"),
                     Component.translatable("effect.monsterexpansion.flarevein"),
                     flareveinDescription,
                     18,
                     18,
                     2,
                     List.of(
                        new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.sprint")),
                        new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.roll"))
                     ),
                     flareveinMonsters
                  ),
                  new EffectEntry(
                     ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/mob_effect/frostvein.png"),
                     Component.translatable("effect.monsterexpansion.frostvein"),
                     frostveinDescription,
                     18,
                     18,
                     4,
                     List.of(new RemedyEntry(Component.translatable("effect.monsterexpansion.remedy.no_remedy"))),
                     frostveinMonsters
                  )
               ),
               monster -> {
                  this.currentState = GuidebookScreen.GuiState.MONSTER_VIEW;
                  this.selectedMonster = monster;
                  this.selectedPageIndex = 0;
                  this.playPageTurn();
                  this.init();
               }
            )
         );
      this.pathologyPages.add(new ConsumablesPage());
      if (this.questScrollPanel == null) {
         List<QuestEntry> assignmentEntries = QuestDataManager.INSTANCE.getAssignments();
         this.questScrollPanel = new QuestScrollPanel(Component.translatable("screen.monsterexpansion.guidebook.assignments"), assignmentEntries, quest -> {
            this.selectedQuestEntry = quest;
            this.selectedQuestDetailPageIndex = 0;
         });
      }

      this.questDetailPages.clear();
      this.questDetailPages.add(new QuestOverviewPage(() -> this.selectedQuestEntry));
      this.questDetailPages.add(new QuestRewardsPage(() -> this.selectedQuestEntry));
      this.allMonsters.sort(Comparator.comparingInt(m -> m.threatLevel));
      this.monsterScrollRow = 0;
   }

   /** 1.21's Screen.render draws a blurred backdrop first; upstream's guidebook (1.20.1) had none. */
   @Override
   public void renderBackground(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
   }

   public void render(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
      super.render(guiGraphics, pMouseX, pMouseY, pPartialTick);
      this.leftPos = (this.width - this.currentGuiWidth()) / 2;
      this.topPos = (this.height - 300) / 2;
      if (this.currentState == GuidebookScreen.GuiState.MAIN_MENU) {
         guiGraphics.blit(GUIDEBOOK_CLOSED, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
      } else {
         guiGraphics.blit(GUIDEBOOK_OPEN, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
         if (this.selectedMonster != null && this.selectedPageIndex == 0) {
            guiGraphics.blit(GUIDEBOOK_MONSTER_OVERLAY, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
         }

         if (this.selectedMonster != null && this.selectedPageIndex == 1) {
            guiGraphics.blit(GUIDEBOOK_PHYSIOLOGY_OVERLAY, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
            if (this.selectedMonster.hasElementalEffectiveness) {
               guiGraphics.blit(GUIDEBOOK_PHYSIOLOGY_ELEMENT_OVERLAY, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
            }
         }

         if (this.selectedMonster != null && this.selectedPageIndex == 2) {
            guiGraphics.blit(GUIDEBOOK_DROPS_OVERLAY, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
         }

         if (this.currentState == GuidebookScreen.GuiState.PATHOLOGY_VIEW && this.selectedPathologyPageIndex == 0) {
            guiGraphics.blit(GUIDEBOOK_EFFECTS_OVERLAY, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
         }

         if (this.currentState == GuidebookScreen.GuiState.QUEST_OVERVIEW_VIEW && this.selectedQuestEntry != null) {
            ResourceLocation questOverlay = this.selectedQuestDetailPageIndex == 0 ? GUIDEBOOK_QUESTS_OVERVIEW_OVERLAY : GUIDEBOOK_QUESTS_REWARDS_OVERLAY;
            guiGraphics.blit(questOverlay, this.leftPos, this.topPos, 0.0F, 0.0F, 500, 300, 500, 300);
         }
      }

      switch (this.currentState) {
         case MAIN_MENU:
            this.renderMainMenu(guiGraphics, pMouseX, pMouseY);
            break;
         case MONSTER_VIEW:
            this.renderMonsterView(guiGraphics, pMouseX, pMouseY);
            break;
         case PATHOLOGY_VIEW:
            this.renderPathologyView(guiGraphics, pMouseX, pMouseY);
            break;
         case QUESTS_VIEW:
            this.renderQuestsView(guiGraphics, pMouseX, pMouseY);
            break;
         case QUEST_OVERVIEW_VIEW:
            this.renderQuestOverviewView(guiGraphics, pMouseX, pMouseY);
      }
   }

   private void renderMainMenu(GuiGraphics guiGraphics, int pMouseX, int pMouseY) {
      boolean isHovering = this.isMouseOver(
         (double)pMouseX, (double)pMouseY, this.monsterInfoButtonX, this.monsterInfoButtonY, this.monsterInfoButtonW, this.monsterInfoButtonH
      );
      TextEffects.drawBevelText(
         guiGraphics,
         this.font,
         Component.translatable("screen.monsterexpansion.guidebook.monsterology"),
         this.monsterInfoButtonX,
         this.monsterInfoButtonY,
         isHovering ? 4917760 : 4917760,
         isHovering ? 6819331 : 6819331,
         9903116,
         14564400
      );
      boolean isPathologyHovering = this.isMouseOver(
         (double)pMouseX, (double)pMouseY, this.pathologyButtonX, this.pathologyButtonY, this.pathologyButtonW, this.pathologyButtonH
      );
      TextEffects.drawBevelText(
         guiGraphics,
         this.font,
         Component.translatable("screen.monsterexpansion.guidebook.pathology"),
         this.pathologyButtonX,
         this.pathologyButtonY,
         isPathologyHovering ? 4917760 : 4917760,
         isPathologyHovering ? 6819331 : 6819331,
         9903116,
         14564400
      );
      boolean isQuestsHovering = this.isMouseOver(
         (double)pMouseX, (double)pMouseY, this.questsButtonX, this.questsButtonY, this.questsButtonW, this.questsButtonH
      );
      TextEffects.drawBevelText(
         guiGraphics,
         this.font,
         Component.translatable("screen.monsterexpansion.guidebook.quests"),
         this.questsButtonX,
         this.questsButtonY,
         isQuestsHovering ? 4917760 : 4917760,
         isQuestsHovering ? 6819331 : 6819331,
         9903116,
         14564400
      );
   }

   private void updateMonsterGridPositions() {
      int iconStartX = this.leftPos + 270;
      int iconStartY = this.topPos + 50;
      int panelHeight = 200;
      int visibleRows = panelHeight / 37;

      for (int i = 0; i < this.allMonsters.size(); i++) {
         int row = i / 5;
         int col = i % 5;
         int relativeRow = row - this.monsterScrollRow;
         if (relativeRow >= 0 && relativeRow < visibleRows) {
            this.allMonsters.get(i).setPosition(iconStartX + col * 37, iconStartY + relativeRow * 37, 31);
         } else {
            this.allMonsters.get(i).setPosition(-1000, -1000, 31);
         }
      }
   }

   private void renderMonsterView(GuiGraphics guiGraphics, int pMouseX, int pMouseY) {
      this.updateMonsterGridPositions();

      for (MonsterEntry monster : this.allMonsters) {
         guiGraphics.blit(GUIDEBOOK_MONSTER_BOX, monster.iconX - 2, monster.iconY - 2, 0.0F, 0.0F, 31, 31, 31, 31);
         guiGraphics.blit(monster.smallIcon, monster.iconX, monster.iconY, 0.0F, 0.0F, 26, 26, 26, 26);
         if (monster.isMouseOverIcon((double)pMouseX, (double)pMouseY)) {
            guiGraphics.renderTooltip(this.font, monster.name, pMouseX, pMouseY);
            guiGraphics.fill(monster.iconX, monster.iconY, monster.iconX + 26, monster.iconY + 26, -2130706433);
         }
      }

      if (this.selectedMonster != null) {
         this.renderDetailPanel(guiGraphics, pMouseX, pMouseY);
      }

      Component monstersLabel = Component.translatable("screen.monsterexpansion.guidebook.label.monsters").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics,
         this.font,
         monstersLabel,
         this.leftPos + 360 - this.font.width(monstersLabel) / 2,
         this.topPos + 32,
         10583368,
         12093780,
         14924159,
         16771009
      );
      boolean backHover = this.isMouseOver((double)pMouseX, (double)pMouseY, this.backButtonX, this.backButtonY, 18, 10);
      int backVOffset = backHover ? 10 : 0;
      guiGraphics.blit(GUIDEBOOK_BACK_BUTTON, this.backButtonX, this.backButtonY, 0.0F, (float)backVOffset, 18, 10, 18, 20);
   }

   private void renderPathologyView(GuiGraphics guiGraphics, int pMouseX, int pMouseY) {
      for (int i = 0; i < this.pathologyPages.size(); i++) {
         IPage page = this.pathologyPages.get(i);
         boolean isSelected = i == this.selectedPathologyPageIndex;
         page.renderTab(guiGraphics, this.font, this.leftPos + page.getTabOffsetX(), this.topPos + page.getTabOffsetY(), isSelected, pMouseX, pMouseY);
      }

      IPage currentPage = this.pathologyPages.get(this.selectedPathologyPageIndex);
      currentPage.renderPage(guiGraphics, this.font, this.leftPos, this.topPos, pMouseX, pMouseY);
      boolean backHover = this.isMouseOver((double)pMouseX, (double)pMouseY, this.backButtonX, this.backButtonY, 18, 10);
      int backVOffset = backHover ? 10 : 0;
      guiGraphics.blit(GUIDEBOOK_BACK_BUTTON, this.backButtonX, this.backButtonY, 0.0F, (float)backVOffset, 18, 10, 18, 20);
   }

   private void renderQuestsView(GuiGraphics guiGraphics, int pMouseX, int pMouseY) {
      Component questsLabel = Component.translatable("screen.monsterexpansion.guidebook.quests").copy().withStyle(TextEffects.guidebookFontStyle());
      TextEffects.drawBevelText(
         guiGraphics,
         this.font,
         questsLabel,
         this.leftPos + 140 - this.font.width(questsLabel) / 2,
         this.topPos + 32,
         10583368,
         12093780,
         14924159,
         16771009
      );
      this.renderQuestTypeButton(
         guiGraphics,
         pMouseX,
         pMouseY,
         Component.translatable("screen.monsterexpansion.guidebook.assignments"),
         this.questAssignmentsButtonX,
         this.questAssignmentsButtonY,
         this.questAssignmentsBoxX,
         this.questAssignmentsBoxY
      );
      this.renderQuestTypeButton(
         guiGraphics,
         pMouseX,
         pMouseY,
         Component.translatable("screen.monsterexpansion.guidebook.optionals"),
         this.questOptionalsButtonX,
         this.questOptionalsButtonY,
         this.questOptionalsBoxX,
         this.questOptionalsBoxY
      );
      this.renderQuestTypeButton(
         guiGraphics,
         pMouseX,
         pMouseY,
         Component.translatable("screen.monsterexpansion.guidebook.events"),
         this.questEventsButtonX,
         this.questEventsButtonY,
         this.questEventsBoxX,
         this.questEventsBoxY
      );
      boolean backHover = this.isMouseOver((double)pMouseX, (double)pMouseY, this.backButtonX, this.backButtonY, 18, 10);
      int backVOffset = backHover ? 10 : 0;
      guiGraphics.blit(GUIDEBOOK_BACK_BUTTON, this.backButtonX, this.backButtonY, 0.0F, (float)backVOffset, 18, 10, 18, 20);
   }

   private void renderQuestTypeButton(GuiGraphics guiGraphics, int pMouseX, int pMouseY, Component label, int textX, int textY, int boxX, int boxY) {
      boolean hovering = this.isMouseOver((double)pMouseX, (double)pMouseY, boxX, boxY, 138, 16);
      int vOffset = hovering ? 0 : 16;
      guiGraphics.blit(GUIDEBOOK_QUEST_TYPE_BOX, boxX, boxY, 0.0F, (float)vOffset, 138, 16, 138, 32);
      TextEffects.drawBevelText(guiGraphics, this.font, label, textX, textY, 8147758, 9857596, 14924159, 16771009);
   }

   private void openQuestCategory(Component label, List<QuestEntry> entries) {
      this.currentState = GuidebookScreen.GuiState.QUEST_OVERVIEW_VIEW;
      this.selectedQuestEntry = null;
      this.selectedQuestDetailPageIndex = 0;
      this.questScrollPanel = new QuestScrollPanel(label, entries, quest -> {
         this.selectedQuestEntry = quest;
         this.selectedQuestDetailPageIndex = 0;
         this.playButtonFx();
      });
      this.playPageTurn();
      this.init();
   }

   private void renderQuestOverviewView(GuiGraphics guiGraphics, int pMouseX, int pMouseY) {
      this.questScrollPanel.render(guiGraphics, this.font, this.leftPos, this.topPos, pMouseX, pMouseY);
      if (this.selectedQuestEntry != null) {
         for (int i = 0; i < this.questDetailPages.size(); i++) {
            IPage page = this.questDetailPages.get(i);
            boolean isSelected = i == this.selectedQuestDetailPageIndex;
            page.renderTab(guiGraphics, this.font, this.leftPos + page.getTabOffsetX(), this.topPos + page.getTabOffsetY(), isSelected, pMouseX, pMouseY);
         }

         IPage currentPage = this.questDetailPages.get(this.selectedQuestDetailPageIndex);
         currentPage.renderPage(guiGraphics, this.font, this.leftPos, this.topPos, pMouseX, pMouseY);
      }

      boolean backHover = this.isMouseOver((double)pMouseX, (double)pMouseY, this.backButtonX, this.backButtonY, 18, 10);
      int backVOffset = backHover ? 10 : 0;
      guiGraphics.blit(GUIDEBOOK_BACK_BUTTON, this.backButtonX, this.backButtonY, 0.0F, (float)backVOffset, 18, 10, 18, 20);
   }

   private void renderDetailPanel(GuiGraphics guiGraphics, int pMouseX, int pMouseY) {
      for (int i = 0; i < this.selectedMonster.detailPages.size(); i++) {
         IPage page = this.selectedMonster.detailPages.get(i);
         boolean isSelected = i == this.selectedPageIndex;
         page.renderTab(guiGraphics, this.font, this.leftPos + page.getTabOffsetX(), this.topPos + page.getTabOffsetY(), isSelected, pMouseX, pMouseY);
      }

      IPage currentPage = this.selectedMonster.detailPages.get(this.selectedPageIndex);
      currentPage.renderPage(guiGraphics, this.font, this.leftPos, this.topPos, pMouseX, pMouseY);
   }

   public boolean mouseClicked(double pMouseX, double pMouseY, int pButton) {
      if (pButton != 0) {
         return super.mouseClicked(pMouseX, pMouseY, pButton);
      } else {
         switch (this.currentState) {
            case MAIN_MENU:
               if (this.isMouseOver(pMouseX, pMouseY, this.monsterInfoButtonX, this.monsterInfoButtonY, this.monsterInfoButtonW, this.monsterInfoButtonH)) {
                  this.currentState = GuidebookScreen.GuiState.MONSTER_VIEW;
                  this.playPageTurn();
                  this.init();
                  return true;
               }

               if (this.isMouseOver(pMouseX, pMouseY, this.pathologyButtonX, this.pathologyButtonY, this.pathologyButtonW, this.pathologyButtonH)) {
                  this.currentState = GuidebookScreen.GuiState.PATHOLOGY_VIEW;
                  this.selectedPathologyPageIndex = 0;
                  this.playPageTurn();
                  this.init();
                  return true;
               }

               if (this.isMouseOver(pMouseX, pMouseY, this.questsButtonX, this.questsButtonY, this.questsButtonW, this.questsButtonH)) {
                  this.currentState = GuidebookScreen.GuiState.QUESTS_VIEW;
                  this.playPageTurn();
                  this.init();
                  return true;
               }
               break;
            case MONSTER_VIEW:
               if (this.isMouseOver(pMouseX, pMouseY, this.backButtonX, this.backButtonY, this.backButtonW, this.backButtonH)) {
                  if (this.selectedMonster != null) {
                     this.selectedMonster = null;
                  } else {
                     this.currentState = GuidebookScreen.GuiState.MAIN_MENU;
                     this.init();
                  }

                  this.playPageTurn();
                  return true;
               }

               for (MonsterEntry monster : this.allMonsters) {
                  if (monster.isMouseOverIcon(pMouseX, pMouseY)) {
                     this.selectedMonster = monster;
                     this.selectedPageIndex = 0;
                     this.playButtonFx();
                     return true;
                  }
               }

               if (this.selectedMonster != null) {
                  for (int ixx = 0; ixx < this.selectedMonster.detailPages.size(); ixx++) {
                     IPage page = this.selectedMonster.detailPages.get(ixx);
                     int tabX = this.leftPos + page.getTabOffsetX();
                     int tabY = this.topPos + page.getTabOffsetY();
                     if (this.isMouseOver(pMouseX, pMouseY, tabX, tabY, page.getTabWidth(), page.getTabHeight())) {
                        this.selectedPageIndex = ixx;
                        this.playPageTurn();
                        return true;
                     }
                  }
               }
               break;
            case PATHOLOGY_VIEW:
               if (this.isMouseOver(pMouseX, pMouseY, this.backButtonX, this.backButtonY, this.backButtonW, this.backButtonH)) {
                  this.currentState = GuidebookScreen.GuiState.MAIN_MENU;
                  this.playPageTurn();
                  this.init();
                  return true;
               }

               for (int ix = 0; ix < this.pathologyPages.size(); ix++) {
                  IPage page = this.pathologyPages.get(ix);
                  int tabX = this.leftPos + page.getTabOffsetX();
                  int tabY = this.topPos + page.getTabOffsetY();
                  if (this.isMouseOver(pMouseX, pMouseY, tabX, tabY, page.getTabWidth(), page.getTabHeight())) {
                     this.selectedPathologyPageIndex = ix;
                     this.playPageTurn();
                     return true;
                  }
               }

               this.pathologyPages.get(this.selectedPathologyPageIndex).mouseClicked(pMouseX, pMouseY, pButton);
               break;
            case QUESTS_VIEW:
               if (this.isMouseOver(pMouseX, pMouseY, this.backButtonX, this.backButtonY, this.backButtonW, this.backButtonH)) {
                  this.currentState = GuidebookScreen.GuiState.MAIN_MENU;
                  this.playPageTurn();
                  this.init();
                  return true;
               }

               if (this.isMouseOver(pMouseX, pMouseY, this.questAssignmentsBoxX, this.questAssignmentsBoxY, 138, 16)) {
                  this.openQuestCategory(Component.translatable("screen.monsterexpansion.guidebook.assignments"), QuestDataManager.INSTANCE.getAssignments());
                  return true;
               }

               if (this.isMouseOver(pMouseX, pMouseY, this.questOptionalsBoxX, this.questOptionalsBoxY, 138, 16)) {
                  this.openQuestCategory(Component.translatable("screen.monsterexpansion.guidebook.optionals"), QuestDataManager.INSTANCE.getOptionals());
                  return true;
               }

               if (this.isMouseOver(pMouseX, pMouseY, this.questEventsBoxX, this.questEventsBoxY, 138, 16)) {
                  this.openQuestCategory(Component.translatable("screen.monsterexpansion.guidebook.events"), QuestDataManager.INSTANCE.getEvents());
                  return true;
               }
               break;
            case QUEST_OVERVIEW_VIEW:
               if (this.isMouseOver(pMouseX, pMouseY, this.backButtonX, this.backButtonY, this.backButtonW, this.backButtonH)) {
                  this.currentState = GuidebookScreen.GuiState.QUESTS_VIEW;
                  this.selectedQuestEntry = null;
                  this.playPageTurn();
                  this.init();
                  return true;
               }

               if (this.questScrollPanel.mouseClicked(pMouseX, pMouseY)) {
                  return true;
               }

               if (this.selectedQuestEntry != null) {
                  for (int i = 0; i < this.questDetailPages.size(); i++) {
                     IPage page = this.questDetailPages.get(i);
                     int tabX = this.leftPos + page.getTabOffsetX();
                     int tabY = this.topPos + page.getTabOffsetY();
                     if (this.isMouseOver(pMouseX, pMouseY, tabX, tabY, page.getTabWidth(), page.getTabHeight())) {
                        this.selectedQuestDetailPageIndex = i;
                        this.playPageTurn();
                        return true;
                     }
                  }

                  this.questDetailPages.get(this.selectedQuestDetailPageIndex).mouseClicked(pMouseX, pMouseY, pButton);
               }
         }

         return super.mouseClicked(pMouseX, pMouseY, pButton);
      }
   }

   public boolean mouseScrolled(double pMouseX, double pMouseY, double pScrollX, double pDelta) {
      if (this.currentState == GuidebookScreen.GuiState.MONSTER_VIEW && this.selectedMonster != null) {
         IPage currentPage = this.selectedMonster.detailPages.get(this.selectedPageIndex);
         return currentPage.mouseScrolled(pMouseX, pMouseY, pDelta);
      } else if (this.currentState == GuidebookScreen.GuiState.MONSTER_VIEW && this.selectedMonster == null) {
         int totalRows = (this.allMonsters.size() + 5 - 1) / 5;
         int visibleRows = 5;
         int maxScroll = Math.max(0, totalRows - visibleRows);
         this.monsterScrollRow = Mth.clamp(this.monsterScrollRow + (pDelta < 0.0 ? 1 : -1), 0, maxScroll);
         return true;
      } else if (this.currentState == GuidebookScreen.GuiState.PATHOLOGY_VIEW) {
         IPage currentPage = this.pathologyPages.get(this.selectedPathologyPageIndex);
         return currentPage.mouseScrolled(pMouseX, pMouseY, pDelta);
      } else if (this.currentState == GuidebookScreen.GuiState.QUEST_OVERVIEW_VIEW) {
         if (this.questScrollPanel.mouseScrolled(pMouseX, pMouseY, pDelta)) {
            return true;
         } else {
            return this.selectedQuestEntry != null
               ? this.questDetailPages.get(this.selectedQuestDetailPageIndex).mouseScrolled(pMouseX, pMouseY, pDelta)
               : false;
         }
      } else {
         return super.mouseScrolled(pMouseX, pMouseY, pScrollX, pDelta);
      }
   }

   private boolean isMouseOver(double pMouseX, double pMouseY, int x, int y, int width, int height) {
      return pMouseX >= (double)x && pMouseX <= (double)(x + width) && pMouseY >= (double)y && pMouseY <= (double)(y + height);
   }

   private void playPageTurn() {
      this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
   }

   private void playButtonFx() {
      this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
   }

   public boolean isPauseScreen() {
      return false;
   }

   private static enum GuiState {
      MAIN_MENU,
      MONSTER_VIEW,
      PATHOLOGY_VIEW,
      QUESTS_VIEW,
      QUEST_OVERVIEW_VIEW;
   }
}

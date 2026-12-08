package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.network.PartyMemberInfo;
import net.saksolm.monsterexpansion.network.QuestSyncPacket;
import net.saksolm.monsterexpansion.quest.QuestStatus;
import net.saksolm.monsterexpansion.screen.util.TextEffects;

public class QuestHudOverlay implements LayeredDraw.Layer {
   public static final QuestHudOverlay INSTANCE = new QuestHudOverlay();
   private static final ResourceLocation BANNER = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_banner.png");
   private static final ResourceLocation CHECKBOX = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_checkbox.png");
   private static final ResourceLocation CHECK = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_checkbox_tick.png");
   private static final ResourceLocation HEALTHBAR = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_healthbar.png");
   private static final ResourceLocation QUEST_STARTED = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_started.png");
   private static final ResourceLocation QUEST_FAILED = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_failed.png");
   private static final ResourceLocation QUEST_ABANDONED = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_abandoned.png");
   private static final ResourceLocation QUEST_COMPLETED = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/quest_completed.png");
   private static final int STARTED_W = 182;
   private static final int STARTED_H = 87;
   private static final int FAILED_W = 142;
   private static final int FAILED_H = 87;
   private static final int ABANDONED_W = 263;
   private static final int ABANDONED_H = 87;
   private static final int COMPLETED_W = 220;
   private static final int COMPLETED_H = 95;
   private static final int RIPPLE_EDGE_TICKS = 15;
   private static final ResourceLocation GUIDEBOOK_FONT = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "guidebook_font");
   private static final int TOP_COLOR = 4917760;
   private static final int BOT_COLOR = 6819331;
   private static final int HI_COLOR = 9903116;
   private static final int SH_COLOR = 14564400;
   private static final int BANNER_W = 130;
   private static final int BANNER_H = 31;
   private static final int CB_SIZE = 8;
   private static final int BAR_W = 50;
   private static final int BAR_H = 8;
   private static final int LEFT_X = 10;
   private static final int BANNER_Y = 10;
   private static final int TARGET_GAP = 2;
   private static final int TARGET_ROW_H = 10;
   private static final int CB_TEXT_GAP = 3;
   private static final int PARTY_GAP = 6;
   private static final int FAINT_ROW_GAP = 6;
   private static final int NAME_BAR_GAP = 1;
   private static final int PARTY_ROW_GAP = 4;
   private static final int NAME_MAX_PX = 80;
   private static final boolean DEBUG_SHOW_OWN_HEALTH = false;

   @Override
   public void render(GuiGraphics g, DeltaTracker deltaTracker) {
      this.render(g, deltaTracker.getGameTimeDeltaPartialTick(true), g.guiWidth(), g.guiHeight());
   }

   private void render(GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
      Minecraft mc = Minecraft.getInstance();
      if (!mc.options.hideGui && mc.player != null) {
         if (ClientQuestState.hasActiveQuest()) {
            Font font = mc.font;
            int y = 10;
            // Exilecraft: always on the left; the top right is Exile Core's quest tracker, which lists the hunt (#2711)
            boolean mirrored = false;
            int bannerX = mirrorX(10, 130, screenWidth, mirrored);
            g.blit(BANNER, bannerX, y, 0.0F, 0.0F, 130, 31, 130, 31);
            Component bannerText = Component.literal("Complete the quest").withStyle(s -> s.withFont(GUIDEBOOK_FONT));
            int textW = font.width(bannerText);
            TextEffects.drawBevelText(g, font, bannerText, bannerX + (130 - textW) / 2, y + (31 - 9) / 2 + 3, 4917760, 6819331, 9903116, 14564400);
            y += 33;
            List<QuestSyncPacket.TargetStatus> targets = ClientQuestState.getTargetStatuses();
            if (!targets.isEmpty()) {
               int tX = 27;
               int cbX = mirrorX(tX, 8, screenWidth, mirrored);

               for (QuestSyncPacket.TargetStatus target : targets) {
                  int cbY = y + 1;
                  g.blit(CHECKBOX, cbX, cbY, 0.0F, 0.0F, 8, 8, 8, 8);
                  if (target.slain()) {
                     g.blit(CHECK, cbX, cbY, 0.0F, 0.0F, 8, 8, 8, 8);
                  }

                  Component label = Component.literal("Slay " + target.name()).withStyle(s -> s.withFont(GUIDEBOOK_FONT));
                  int labelW = font.width(label);
                  int labelX = mirrorX(tX + 8 + 3, labelW, screenWidth, mirrored);
                  g.drawString(font, label, labelX, y + (10 - 9) / 2 + 1, -1, false);
                  y += 10;
               }
            }

            y += 6;
            int remainingFaints = ClientQuestState.getRemainingFaints();
            int totalFaints = ClientQuestState.getTotalFaints();
            Component faintText = Component.literal("Faints Left: " + remainingFaints + "/" + totalFaints).withStyle(s -> s.withFont(GUIDEBOOK_FONT));
            int faintColor = remainingFaints <= 1 ? -43691 : -1;
            int faintX = mirrorX(10, font.width(faintText), screenWidth, mirrored);
            g.drawString(font, faintText, faintX, y, faintColor, false);
            y += 9 + 6;
            y += 6;

            for (PartyMemberInfo member : new ArrayList<>(ClientQuestState.getPartyMembers())) {
               String name = member.name();
               if (font.width(name) > 80) {
                  name = font.plainSubstrByWidth(name, 80 - font.width("...")) + "...";
               }

               int nameColor = member.fainted() ? -7829368 : -1;
               Component nameComp = Component.literal(name).withStyle(s -> s.withFont(GUIDEBOOK_FONT));
               int nameX = mirrorX(10, font.width(nameComp), screenWidth, mirrored);
               g.drawString(font, nameComp, nameX, y + 1, nameColor, false);
               y += 9 + 1;
               if (member.fainted()) {
                  Component faintedText = Component.literal("(fainted)").withStyle(s -> s.withFont(GUIDEBOOK_FONT));
                  int faintedX = mirrorX(10, font.width(faintedText), screenWidth, mirrored);
                  TextEffects.drawBevelText(g, font, faintedText, faintedX, y - 2, 6710886, 4473924, 8947848, 11184810);
                  y += 9;
               } else {
                  int barX = mirrorX(10, 50, screenWidth, mirrored);
                  if (member.maxHealth() > 0.0F) {
                     float ratio = Math.max(0.0F, Math.min(1.0F, member.health() / member.maxHealth()));
                     int fillW = (int)(48.0F * ratio);
                     int hpColor = ratio > 0.5F ? -11141291 : (ratio > 0.25F ? -171 : -43691);
                     if (fillW > 0) {
                        int fillX = mirrored ? barX + 50 - 1 - fillW : barX + 1;
                        g.fill(fillX, y + 1, fillX + fillW, y + 8 - 2, hpColor);
                     }
                  }

                  RenderSystem.enableBlend();
                  RenderSystem.defaultBlendFunc();
                  g.blit(HEALTHBAR, barX, y, 0.0F, 0.0F, 50, 8, 50, 8);
                  RenderSystem.disableBlend();
                  y += 8;
               }

               y += 4;
            }

            int totalSec = ClientQuestState.getQuestTimerTicks() / 20;
            String timerText = String.format("%02d:%02d", totalSec / 60, totalSec % 60);
            int timerColor = ClientQuestState.getQuestTimerTicks() < 1200 ? -43691 : -1;
            int timerX = mirrorX(10, mc.font.width(timerText), screenWidth, !mirrored);
            g.drawString(mc.font, timerText, timerX, 10, timerColor);
            int tetherTicks = ClientQuestState.getTetherWarningTicks();
            if (tetherTicks > 0 && tetherTicks <= 200) {
               int warnSec = (tetherTicks + 19) / 20;
               int cx = screenWidth / 2;
               int cy = screenHeight / 2 - 30;
               g.drawCenteredString(mc.font, "Warning: Return to the hunt!", cx, cy, -22016);
               g.drawCenteredString(mc.font, warnSec + "s before abandonment", cx, cy + 12, -1);
            }
         }

         int startTicks = ClientQuestState.getStartDisplayTicks();
         if (startTicks > 0) {
            blitRippleBanner(g, QUEST_STARTED, screenWidth, screenHeight, 182, 87, startTicks);
         }

         QuestStatus result = ClientQuestState.getResultStatus();
         int displayTicks = ClientQuestState.getResultDisplayTicks();
         if (result != null && displayTicks > 0) {
            if (result == QuestStatus.FAILED) {
               blitRippleBanner(g, QUEST_FAILED, screenWidth, screenHeight, 142, 87, displayTicks);
            } else {
               blitRippleBanner(g, QUEST_ABANDONED, screenWidth, screenHeight, 263, 87, displayTicks);
            }
         }

         int completedTicks = ClientQuestState.getCompletedDisplayTicks();
         if (completedTicks > 0) {
            blitCompletedBanner(g, screenWidth, screenHeight, completedTicks);
         }
      }
   }

   private static void blitRippleBanner(GuiGraphics g, ResourceLocation texture, int screenWidth, int screenHeight, int width, int height, int ticksRemaining) {
      int ticksElapsed = 40 - ticksRemaining;
      float inRatio = clamp01((float)ticksElapsed / 15.0F);
      float outRatio = clamp01((float)ticksRemaining / 15.0F);
      float edgeProgress = Math.min(inRatio, outRatio);
      int x = (screenWidth - width) / 2;
      int y = (screenHeight - height) / 2;
      QuestRippleShader.setRippleUniforms(edgeProgress, (float)width / (float)height);
      QuestRippleShader.blit(texture, (float)x, (float)y, (float)width, (float)height, g.pose());
   }

   private static float clamp01(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static void blitCompletedBanner(GuiGraphics g, int screenWidth, int screenHeight, int ticksRemaining) {
      int ticksElapsed = 60 - ticksRemaining;
      float inRatio = clamp01((float)ticksElapsed / 15.0F);
      float outRatio = clamp01((float)ticksRemaining / 15.0F);
      float edgeProgress = Math.min(inRatio, outRatio);
      int x = (screenWidth - 220) / 2;
      int y = (screenHeight - 95) / 2;
      QuestCompletedShader.setCompletedUniforms(edgeProgress, 2.3157895F);
      QuestCompletedShader.blit(QUEST_COMPLETED, (float)x, (float)y, 220.0F, 95.0F, g.pose());
   }

   private static int mirrorX(int x, int width, int screenWidth, boolean mirrored) {
      return mirrored ? screenWidth - x - width : x;
   }
}

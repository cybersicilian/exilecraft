package net.saksolm.monsterexpansion.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.saksolm.monsterexpansion.network.PartyMemberInfo;
import net.saksolm.monsterexpansion.network.QuestSyncPacket;
import net.saksolm.monsterexpansion.quest.QuestStatus;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import org.jetbrains.annotations.Nullable;

public class ClientQuestState {
   public static final int TOTAL_DISPLAY_TICKS = 40;
   public static final int COMPLETED_DISPLAY_TICKS = 60;
   private static boolean hasQuest = false;
   @Nullable
   private static String currentObjective = null;
   private static int questTimerTicks = 0;
   private static int remainingFaints = 0;
   private static int totalFaints = 0;
   private static int tetherWarningTicks = 0;
   private static int graceCountdownTicks = 0;
   private static List<PartyMemberInfo> partyMembers = List.of();
   private static List<QuestSyncPacket.TargetStatus> targetStatuses = List.of();
   @Nullable
   private static QuestStatus resultStatus = null;
   private static int resultDisplayTicks = 0;
   private static int startDisplayTicks = 0;
   private static int completedDisplayTicks = 0;

   private static void playSound(SoundEvent sound) {
      playSound(sound, 1.0F);
   }

   private static void playSound(SoundEvent sound, float volume) {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F, volume));
   }

   public static void update(QuestSyncPacket pkt) {
      if (pkt.hasQuest()) {
         if (!hasQuest) {
            startDisplayTicks = 40;
            playSound((SoundEvent)ModSounds.QUEST_START.get());
         }

         hasQuest = true;
         currentObjective = pkt.getObjectiveText();
         questTimerTicks = pkt.getQuestTimerTicks();
         remainingFaints = pkt.getRemainingFaints();
         totalFaints = pkt.getTotalFaints();
         tetherWarningTicks = pkt.getTetherWarningTicks();
         graceCountdownTicks = pkt.getGraceCountdownTicks();
         partyMembers = pkt.getPartyMembers();
         targetStatuses = pkt.getTargetStatuses();
      } else {
         hasQuest = false;
         currentObjective = null;
         questTimerTicks = 0;
         tetherWarningTicks = 0;
         graceCountdownTicks = 0;
         partyMembers = List.of();
         targetStatuses = List.of();
         QuestStatus result = pkt.getResult();
         if (result == QuestStatus.FAILED || result == QuestStatus.ABANDONED) {
            resultStatus = result;
            resultDisplayTicks = 40;
            playSound(result == QuestStatus.FAILED ? (SoundEvent)ModSounds.QUEST_FAIL.get() : (SoundEvent)ModSounds.QUEST_ABANDON.get());
         } else if (result == QuestStatus.COMPLETED) {
            resultStatus = null;
            resultDisplayTicks = 0;
            completedDisplayTicks = 60;
            playSound((SoundEvent)ModSounds.QUEST_COMPLETE.get(), 2.0F);
         } else {
            resultStatus = null;
            resultDisplayTicks = 0;
         }
      }
   }

   public static void clientTick() {
      if (hasQuest) {
         if (questTimerTicks > 0) {
            questTimerTicks--;
         }

         if (tetherWarningTicks > 0) {
            tetherWarningTicks--;
         }

         if (graceCountdownTicks > 0) {
            graceCountdownTicks--;
         }
      }

      if (resultDisplayTicks > 0) {
         resultDisplayTicks--;
         if (resultDisplayTicks == 0) {
            resultStatus = null;
         }
      }

      if (startDisplayTicks > 0) {
         startDisplayTicks--;
      }

      if (completedDisplayTicks > 0) {
         completedDisplayTicks--;
      }
   }

   public static void clear() {
      hasQuest = false;
      currentObjective = null;
      questTimerTicks = 0;
      tetherWarningTicks = 0;
      graceCountdownTicks = 0;
      partyMembers = List.of();
      targetStatuses = List.of();
   }

   public static boolean hasActiveQuest() {
      return hasQuest;
   }

   @Nullable
   public static String getCurrentObjective() {
      return currentObjective;
   }

   public static int getQuestTimerTicks() {
      return questTimerTicks;
   }

   public static int getRemainingFaints() {
      return remainingFaints;
   }

   public static int getTotalFaints() {
      return totalFaints;
   }

   public static int getTetherWarningTicks() {
      return tetherWarningTicks;
   }

   public static int getGraceCountdownTicks() {
      return graceCountdownTicks;
   }

   public static List<PartyMemberInfo> getPartyMembers() {
      return partyMembers;
   }

   public static List<QuestSyncPacket.TargetStatus> getTargetStatuses() {
      return targetStatuses;
   }

   @Nullable
   public static QuestStatus getResultStatus() {
      return resultStatus;
   }

   public static int getResultDisplayTicks() {
      return resultDisplayTicks;
   }

   public static int getStartDisplayTicks() {
      return startDisplayTicks;
   }

   public static int getCompletedDisplayTicks() {
      return completedDisplayTicks;
   }
}

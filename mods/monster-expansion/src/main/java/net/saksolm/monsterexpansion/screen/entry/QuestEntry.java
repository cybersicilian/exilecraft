package net.saksolm.monsterexpansion.screen.entry;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.saksolm.monsterexpansion.quest.reward.RewardEntry;

public class QuestEntry {
   public final String id;
   public final Component name;
   public final Component objective;
   public final int difficulty;
   public final int timeLimit;
   public final int maxPlayers;
   public final QuestEntry.QuestType type;
   public final List<MonsterRef> objectives;
   public final List<String> conditions;
   public final ResourceLocation biomeTag;
   public final List<String> manualBiomes;
   public final ResourceLocation structureTag;
   public final List<String> manualStructures;
   public final Component description;
   public final List<RewardEntry> rewards;
   public final List<QuestEntry.Prerequisite> prerequisites;
   public final QuestEntry.PrerequisiteMode prerequisiteMode;
   public final boolean oneTime;

   public QuestEntry(
      String id,
      Component name,
      Component objective,
      int difficulty,
      int timeLimit,
      int maxPlayers,
      QuestEntry.QuestType type,
      List<MonsterRef> objectives,
      List<String> conditions,
      ResourceLocation biomeTag,
      List<String> manualBiomes,
      ResourceLocation structureTag,
      List<String> manualStructures,
      Component description,
      List<RewardEntry> rewards,
      List<QuestEntry.Prerequisite> prerequisites,
      QuestEntry.PrerequisiteMode prerequisiteMode,
      boolean oneTime
   ) {
      this.id = id;
      this.name = name;
      this.objective = objective;
      this.difficulty = difficulty;
      this.timeLimit = timeLimit;
      this.maxPlayers = Math.max(1, Math.min(4, maxPlayers));
      this.type = type;
      this.objectives = objectives;
      this.conditions = conditions;
      this.biomeTag = biomeTag;
      this.manualBiomes = manualBiomes;
      this.structureTag = structureTag;
      this.manualStructures = manualStructures;
      this.description = description;
      this.rewards = rewards;
      this.prerequisites = prerequisites;
      this.prerequisiteMode = prerequisiteMode;
      this.oneTime = oneTime;
   }

   public boolean prerequisitesMet(Predicate<String> hasCompletedQuest, Predicate<String> hasAdvancement) {
      if (this.prerequisites.isEmpty()) {
         return true;
      } else {
         return this.prerequisiteMode == QuestEntry.PrerequisiteMode.OR
            ? this.prerequisites
               .stream()
               .anyMatch(p -> p.type() == QuestEntry.PrerequisiteType.QUEST ? hasCompletedQuest.test(p.id()) : hasAdvancement.test(p.id()))
            : this.prerequisites
               .stream()
               .allMatch(p -> p.type() == QuestEntry.PrerequisiteType.QUEST ? hasCompletedQuest.test(p.id()) : hasAdvancement.test(p.id()));
      }
   }

   public static record Prerequisite(QuestEntry.PrerequisiteType type, String id, Component displayName) {
   }

   public static enum PrerequisiteMode {
      AND,
      OR;
   }

   public static enum PrerequisiteType {
      QUEST,
      ADVANCEMENT;
   }

   public static enum QuestType {
      HUNT,
      SLAY,
      CAPTURE;
   }
}

package net.saksolm.monsterexpansion.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.client.ClientQuestState;
import net.saksolm.monsterexpansion.quest.QuestStatus;

public class QuestSyncPacket {
   private final boolean hasQuest;
   private final String objectiveText;
   private final int questTimerTicks;
   private final int remainingFaints;
   private final int totalFaints;
   private final int tetherWarningTicks;
   private final int graceCountdownTicks;
   private final QuestStatus result;
   private final List<PartyMemberInfo> partyMembers;
   private final List<QuestSyncPacket.TargetStatus> targetStatuses;

   public QuestSyncPacket(
      String objectiveText,
      int questTimerTicks,
      int remainingFaints,
      int totalFaints,
      int tetherWarningTicks,
      int graceCountdownTicks,
      List<PartyMemberInfo> partyMembers,
      List<QuestSyncPacket.TargetStatus> targetStatuses
   ) {
      this.hasQuest = true;
      this.objectiveText = objectiveText;
      this.questTimerTicks = questTimerTicks;
      this.remainingFaints = remainingFaints;
      this.totalFaints = totalFaints;
      this.tetherWarningTicks = tetherWarningTicks;
      this.graceCountdownTicks = graceCountdownTicks;
      this.result = QuestStatus.ACTIVE;
      this.partyMembers = partyMembers;
      this.targetStatuses = targetStatuses;
   }

   public static QuestSyncPacket result(QuestStatus status) {
      return new QuestSyncPacket(false, "", 0, 0, 0, 0, 0, status, List.of(), List.of());
   }

   public static QuestSyncPacket cleared() {
      return new QuestSyncPacket(false, "", 0, 0, 0, 0, 0, QuestStatus.COMPLETED, List.of(), List.of());
   }

   private QuestSyncPacket(
      boolean hasQuest,
      String objectiveText,
      int questTimerTicks,
      int remainingFaints,
      int totalFaints,
      int tetherWarningTicks,
      int graceCountdownTicks,
      QuestStatus result,
      List<PartyMemberInfo> partyMembers,
      List<QuestSyncPacket.TargetStatus> targetStatuses
   ) {
      this.hasQuest = hasQuest;
      this.objectiveText = objectiveText;
      this.questTimerTicks = questTimerTicks;
      this.remainingFaints = remainingFaints;
      this.totalFaints = totalFaints;
      this.tetherWarningTicks = tetherWarningTicks;
      this.graceCountdownTicks = graceCountdownTicks;
      this.result = result;
      this.partyMembers = partyMembers;
      this.targetStatuses = targetStatuses;
   }

   public static void encode(QuestSyncPacket pkt, FriendlyByteBuf buf) {
      buf.writeBoolean(pkt.hasQuest);
      buf.writeUtf(pkt.objectiveText);
      buf.writeInt(pkt.questTimerTicks);
      buf.writeInt(pkt.remainingFaints);
      buf.writeInt(pkt.totalFaints);
      buf.writeInt(pkt.tetherWarningTicks);
      buf.writeInt(pkt.graceCountdownTicks);
      buf.writeByte(pkt.result.ordinal());
      buf.writeByte(pkt.partyMembers.size());

      for (PartyMemberInfo m : pkt.partyMembers) {
         buf.writeUtf(m.name());
         buf.writeFloat(m.health());
         buf.writeFloat(m.maxHealth());
         buf.writeBoolean(m.fainted());
      }

      buf.writeByte(pkt.targetStatuses.size());

      for (QuestSyncPacket.TargetStatus t : pkt.targetStatuses) {
         buf.writeUtf(t.name());
         buf.writeBoolean(t.slain());
      }
   }

   public static QuestSyncPacket decode(FriendlyByteBuf buf) {
      boolean hasQuest = buf.readBoolean();
      String objectiveText = buf.readUtf();
      int questTimerTicks = buf.readInt();
      int remainingFaints = buf.readInt();
      int totalFaints = buf.readInt();
      int tetherWarningTicks = buf.readInt();
      int graceCountdownTicks = buf.readInt();
      QuestStatus result = QuestStatus.values()[Math.min(buf.readByte() & 255, QuestStatus.values().length - 1)];
      int memberCount = buf.readByte() & 255;
      List<PartyMemberInfo> members = new ArrayList<>(memberCount);

      for (int i = 0; i < memberCount; i++) {
         members.add(new PartyMemberInfo(buf.readUtf(), buf.readFloat(), buf.readFloat(), buf.readBoolean()));
      }

      int tsCount = buf.readByte() & 255;
      List<QuestSyncPacket.TargetStatus> targetStatuses = new ArrayList<>(tsCount);

      for (int i = 0; i < tsCount; i++) {
         targetStatuses.add(new QuestSyncPacket.TargetStatus(buf.readUtf(), buf.readBoolean()));
      }

      return new QuestSyncPacket(
         hasQuest, objectiveText, questTimerTicks, remainingFaints, totalFaints, tetherWarningTicks, graceCountdownTicks, result, members, targetStatuses
      );
   }

   public static void handle(QuestSyncPacket pkt, Supplier<Context> ctx) {
      ctx.get().enqueueWork(() -> ClientQuestState.update(pkt));
      ctx.get().setPacketHandled(true);
   }

   public boolean hasQuest() {
      return this.hasQuest;
   }

   public String getObjectiveText() {
      return this.objectiveText;
   }

   public int getQuestTimerTicks() {
      return this.questTimerTicks;
   }

   public int getRemainingFaints() {
      return this.remainingFaints;
   }

   public int getTotalFaints() {
      return this.totalFaints;
   }

   public int getTetherWarningTicks() {
      return this.tetherWarningTicks;
   }

   public int getGraceCountdownTicks() {
      return this.graceCountdownTicks;
   }

   public QuestStatus getResult() {
      return this.result;
   }

   public List<PartyMemberInfo> getPartyMembers() {
      return this.partyMembers;
   }

   public List<QuestSyncPacket.TargetStatus> getTargetStatuses() {
      return this.targetStatuses;
   }

   public static record TargetStatus(String name, boolean slain) {
   }
}

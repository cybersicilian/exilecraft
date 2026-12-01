package net.saksolm.monsterexpansion.quest;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public class Party {
   public final UUID leaderId;
   private final Set<UUID> memberIds = new LinkedHashSet<>();

   public Party(UUID leaderId) {
      this.leaderId = leaderId;
      this.memberIds.add(leaderId);
   }

   void addMember(UUID uuid) {
      this.memberIds.add(uuid);
   }

   void removeMember(UUID uuid) {
      this.memberIds.remove(uuid);
   }

   public boolean isLeader(UUID uuid) {
      return this.leaderId.equals(uuid);
   }

   public Set<UUID> getMemberIds() {
      return Collections.unmodifiableSet(this.memberIds);
   }

   public int size() {
      return this.memberIds.size();
   }
}

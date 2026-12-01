package net.saksolm.monsterexpansion.data;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public class PetOwnershipSavedData extends SavedData {
   private static final String SAVE_NAME = "monsterexpansion_pet_ownership";
   private final Map<UUID, UUID> arborixOwnership = new HashMap<>();
   private final Map<UUID, UUID> kobekoOwnership = new HashMap<>();

   public static PetOwnershipSavedData get(MinecraftServer server) {
      return (PetOwnershipSavedData)server.overworld()
         .getDataStorage()
         .computeIfAbsent(new SavedData.Factory<>(PetOwnershipSavedData::new, PetOwnershipSavedData::load), "monsterexpansion_pet_ownership");
   }

   public UUID getOwnedArborix(UUID playerUUID) {
      return this.arborixOwnership.get(playerUUID);
   }

   public void setOwnedArborix(UUID playerUUID, UUID petUUID) {
      this.arborixOwnership.put(playerUUID, petUUID);
      this.setDirty();
   }

   public void clearOwnedArborix(UUID playerUUID, UUID petUUID) {
      if (petUUID.equals(this.arborixOwnership.get(playerUUID))) {
         this.arborixOwnership.remove(playerUUID);
         this.setDirty();
      }
   }

   public boolean forceClearOwnedArborix(UUID playerUUID) {
      if (this.arborixOwnership.remove(playerUUID) != null) {
         this.setDirty();
         return true;
      } else {
         return false;
      }
   }

   public UUID getOwnedKobeko(UUID playerUUID) {
      return this.kobekoOwnership.get(playerUUID);
   }

   public void setOwnedKobeko(UUID playerUUID, UUID petUUID) {
      this.kobekoOwnership.put(playerUUID, petUUID);
      this.setDirty();
   }

   public void clearOwnedKobeko(UUID playerUUID, UUID petUUID) {
      if (petUUID.equals(this.kobekoOwnership.get(playerUUID))) {
         this.kobekoOwnership.remove(playerUUID);
         this.setDirty();
      }
   }

   public boolean forceClearOwnedKobeko(UUID playerUUID) {
      if (this.kobekoOwnership.remove(playerUUID) != null) {
         this.setDirty();
         return true;
      } else {
         return false;
      }
   }

   public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      tag.put("ArborixOwnership", writeMap(this.arborixOwnership));
      tag.put("KobekoOwnership", writeMap(this.kobekoOwnership));
      return tag;
   }

   public static PetOwnershipSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
      PetOwnershipSavedData data = new PetOwnershipSavedData();
      readMap(tag.getList("ArborixOwnership", 10), data.arborixOwnership);
      readMap(tag.getList("KobekoOwnership", 10), data.kobekoOwnership);
      return data;
   }

   private static ListTag writeMap(Map<UUID, UUID> map) {
      ListTag list = new ListTag();

      for (Entry<UUID, UUID> entry : map.entrySet()) {
         CompoundTag entryTag = new CompoundTag();
         entryTag.putUUID("Player", entry.getKey());
         entryTag.putUUID("Pet", entry.getValue());
         list.add(entryTag);
      }

      return list;
   }

   private static void readMap(ListTag list, Map<UUID, UUID> map) {
      for (int i = 0; i < list.size(); i++) {
         CompoundTag entryTag = list.getCompound(i);
         map.put(entryTag.getUUID("Player"), entryTag.getUUID("Pet"));
      }
   }
}

package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.Discovery;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import java.io.IOException;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/** No client sync. A corrupt archive is preserved for recovery, never silently replaced. */
final class MaterialArchive extends SavedData {
    private final CompoundTag notebooks;
    final Specimens specimens;
    private final CompoundTag editions;
    private final Discovery research;
    private final CompoundTag quarantine;

    MaterialArchive(CompoundTag saved) {
        notebooks=saved.getCompound("notebooks");
        editions=saved.getCompound("editions");
        specimens=new Specimens(saved.getCompound("specimens"),this::setDirty);
        Discovery loaded=null;
        try {
            loaded=saved.isEmpty()?new Discovery(this::setDirty):
                    Discovery.restore(saved.getByteArray("weights"),saved.getByteArray("journal"),this::setDirty);
        } catch (IOException bad) {
            ExileCore.LOGGER.error("Material research disabled for incompatible save",bad);
        }
        research=loaded;
        quarantine=loaded==null?saved.copy():null;
    }

    static MaterialArchive get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(
                ()->new MaterialArchive(new CompoundTag()),(tag,lookup)->new MaterialArchive(tag)),
                "exile_material_research");
    }

    Discovery research() { return research; }

    void record(ServerPlayer player,String observation) {
        String id=Characters.id(player).toString();
        CompoundTag pages=notebooks.getCompound(id);
        if (observation.equals(pages.getString("0"))) return;
        for (int i=15;i>0;i--) pages.putString(""+i,pages.getString(""+(i-1)));
        pages.putString("0",observation);
        notebooks.put(id,pages);
        setDirty();
    }

    String note(ServerPlayer player,int index) {
        return notebooks.getCompound(Characters.id(player).toString()).getString(""+index);
    }

    /** A transferable sealed report carries no procedure in client data until its holder reads it. */
    java.util.Optional<java.util.UUID> publish(ServerPlayer player,int index) {
        String page=note(player,index);
        if (research==null || page.isBlank() || page.length()>1200) return java.util.Optional.empty();
        String text=Characters.name(player)+" · "+page;
        for (String id:editions.getAllKeys()) if (text.equals(editions.getString(id))) {
            try { return java.util.Optional.of(java.util.UUID.fromString(id)); }
            catch (IllegalArgumentException bad) { return java.util.Optional.empty(); }
        }
        if (editions.size()>=2048) return java.util.Optional.empty();
        var id=java.util.UUID.randomUUID();
        editions.putString(id.toString(),text);
        setDirty();
        return java.util.Optional.of(id);
    }
    String readEdition(java.util.UUID id) { return editions.getString(id.toString()); }

    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        if (quarantine!=null) return quarantine.copy();
        tag.putByteArray("weights",research.weights());
        tag.putByteArray("journal",research.journal());
        tag.put("notebooks",notebooks.copy());
        tag.put("specimens",specimens.save());
        tag.put("editions",editions.copy());
        return tag;
    }
}

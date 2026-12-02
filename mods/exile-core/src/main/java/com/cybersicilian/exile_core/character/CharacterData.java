package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Naming;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.common.util.LogicalSidedProvider;
import org.jetbrains.annotations.Nullable;

/**
 * Who this body is (docs/characters.md): the character's id, name, species and the flaws taken as traits. It is a
 * player attachment, so it is saved in the character's snapshot with everything else on the body and swaps with it;
 * the background and the boons live in the character's Progress. Name and species are synced to every client that
 * sees the player, for the nameplate.
 */
public final class CharacterData implements INBTSerializable<CompoundTag> {
    /** The character's id; null until the account's roster gives one (the first character's is the account's UUID). */
    @Nullable UUID id;
    String name = "";
    String species = "";
    final List<String> flaws = new ArrayList<>();
    /** Made: creation finished (or the character predates creation). Until then the body waits in the pod. */
    boolean created;
    /** Ticks since a Tidekin was last wet ({@link CharacterVerbs}); saved so a relog doesn't dry them for free. */
    int dryTicks;

    public @Nullable UUID id() { return id; }

    public String name() { return name; }

    public String species() { return species; }

    public List<String> flaws() { return List.copyOf(flaws); }

    public boolean created() { return created; }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        if (id != null) t.putUUID("id", id);
        t.putString("name", name);
        t.putString("species", species);
        ListTag fl = new ListTag();
        for (String f : flaws) fl.add(StringTag.valueOf(f));
        t.put("flaws", fl);
        t.putBoolean("created", created);
        if (dryTicks > 0) t.putInt("dry", dryTicks);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        id = t.hasUUID("id") ? t.getUUID("id") : null;
        name = Naming.clean(t.getString("name")).orElse("");
        species = t.getString("species");
        flaws.clear();
        for (Tag f : t.getList("flaws", Tag.TAG_STRING)) flaws.add(f.getAsString());
        created = t.getBoolean("created");
        dryTicks = t.getInt("dry");
    }

    /** Sends name and species to the player and those who see them; a client refreshes the nameplate once it lands. */
    static final class Sync implements AttachmentSyncHandler<CharacterData> {
        @Override
        public void write(RegistryFriendlyByteBuf buf, CharacterData d, boolean initialSync) {
            buf.writeUtf(d.name, Naming.MAX_LENGTH * 4);
            buf.writeUtf(d.species, 64);
            buf.writeBoolean(d.created);
        }

        @Override
        public CharacterData read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable CharacterData previous) {
            CharacterData d = previous != null ? previous : new CharacterData();
            d.name = buf.readUtf(Naming.MAX_LENGTH * 4);
            d.species = buf.readUtf(64);
            d.created = buf.readBoolean();
            if (holder instanceof Player p) {
                // The display name is cached on the player; recompute it after this value is in place.
                LogicalSidedProvider.WORKQUEUE.get(LogicalSide.CLIENT).execute(p::refreshDisplayName);
            }
            return d;
        }
    }
}

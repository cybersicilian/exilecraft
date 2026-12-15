package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantLoadout;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.Nullable;

/** What a player has installed, saved with the player: implant ids per part and whether the frame is fitted. */
public final class ImplantData implements INBTSerializable<CompoundTag> {
    final ImplantLoadout loadout = new ImplantLoadout();
    /** The transient modifiers currently on the player, so stale ones can be removed. Not saved. */
    final Map<ResourceLocation, Holder<Attribute>> applied = new HashMap<>();

    public ImplantLoadout loadout() { return loadout; }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("frame", loadout.frame());
        CompoundTag parts = new CompoundTag();
        for (BodyPart p : BodyPart.values()) {
            if (loadout.count(p) == 0) continue;
            ListTag list = new ListTag();
            loadout.at(p).forEach(id -> list.add(StringTag.valueOf(id)));
            parts.put(p.id(), list);
        }
        tag.put("parts", parts);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        loadout.setFrame(tag.getBoolean("frame"));
        CompoundTag parts = tag.getCompound("parts");
        for (BodyPart p : BodyPart.values()) {
            for (Tag id : parts.getList(p.id(), Tag.TAG_STRING)) loadout.restore(p, id.getAsString());
        }
    }

    /**
     * Tells a player's own client whether the frame is fitted, so CelesTech's surgery chair draws the socket it opens
     * (#3389, {@link CelestechImplants#sockets(net.minecraft.world.entity.player.Player, int)}). Only the flag: the
     * client never needs the per-part ids.
     */
    static final class Sync implements AttachmentSyncHandler<ImplantData> {
        @Override
        public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return holder == to && ToClient.canSync(to);
        }

        @Override
        public void write(RegistryFriendlyByteBuf buf, ImplantData d, boolean initialSync) {
            buf.writeBoolean(d.loadout.frame());
        }

        @Override
        public ImplantData read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable ImplantData previous) {
            ImplantData d = previous != null ? previous : new ImplantData();
            d.loadout.setFrame(buf.readBoolean());
            return d;
        }
    }
}

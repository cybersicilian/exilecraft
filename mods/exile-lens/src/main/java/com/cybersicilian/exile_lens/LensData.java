package com.cybersicilian.exile_lens;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * "@data &lt;attachment id&gt; &lt;SNBT&gt;": merges SNBT into one of the player's saved data attachments, as /data would if it
 * could touch players, so a tour can put a character in the state it wants to show.
 */
final class LensData {
    private LensData() {}

    static void merge(Minecraft mc, String step) {
        IntegratedServer server = mc.getSingleplayerServer();
        int space = step.indexOf(' ');
        if (server == null || mc.player == null || space < 0) return;
        CompoundTag add;
        try {
            add = TagParser.parseTag(step.substring(space + 1).trim());
        } catch (CommandSyntaxException e) {
            ExileLens.LOGGER.warn("Exile Lens: bad SNBT in @data {}: {}", step, e.getMessage());
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(step.substring(0, space));
        AttachmentType<?> type = id == null ? null : NeoForgeRegistries.ATTACHMENT_TYPES.get(id);
        if (type == null) {
            ExileLens.LOGGER.warn("Exile Lens: no attachment {}", step.substring(0, space));
            return;
        }
        UUID uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (p != null) merge(p, type, add);
        });
    }

    private static <T> void merge(ServerPlayer p, AttachmentType<T> type, CompoundTag add) {
        if (p.getData(type) instanceof INBTSerializable<?> data && data.serializeNBT(p.registryAccess()) instanceof CompoundTag now) {
            load(data, p, now.merge(add));
            p.syncData(type);
        }
    }

    /** The attachment just gave a compound, so a compound is what it reads. */
    @SuppressWarnings("unchecked")
    private static void load(INBTSerializable<?> data, ServerPlayer p, CompoundTag tag) {
        ((INBTSerializable<CompoundTag>) data).deserializeNBT(p.registryAccess(), tag);
    }
}

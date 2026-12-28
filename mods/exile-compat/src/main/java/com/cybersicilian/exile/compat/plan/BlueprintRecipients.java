package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.WeakHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;

/** World-local account names. Never look up an arbitrary client-supplied name or UUID on the network. */
public final class BlueprintRecipients extends SavedData {
    private final Map<ServerPlayer, Integer> nextRequest = new WeakHashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    static BlueprintRecipients of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(() -> existing(server), BlueprintRecipients::read, null), "exile_blueprint_recipients");
    }

    // One-time migration. The profile cache alone also includes people who never joined this world.
    private static BlueprintRecipients existing(MinecraftServer server) {
        var directory = new BlueprintRecipients();
        var cache = server.getProfileCache();
        var players = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        if (cache == null || !Files.isDirectory(players)) return directory;
        try (var files = Files.newDirectoryStream(players, "*.dat")) {
            for (var file : files) {
                String name = file.getFileName().toString();
                if (name.length() != 40) continue;
                UUID id;
                try { id = UUID.fromString(name.substring(0, 36)); }
                catch (IllegalArgumentException ignored) { continue; }
                cache.get(id).ifPresent(directory::remember);
            }
        } catch (IOException | java.nio.file.DirectoryIteratorException e) {
            LogUtils.getLogger().warn("Could not seed the blueprint recipient list from player data", e);
        }
        return directory;
    }

    void remember(GameProfile player) {
        String name = player.getName();
        if (name == null || name.isBlank() || name.length() > 64) return;
        if (!name.equals(names.put(player.getId(), name))) setDirty();
    }

    String name(UUID account) { return names.get(account); }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var accounts = new ListTag();
        names.forEach((id, name) -> {
            var entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putString("Name", name);
            accounts.add(entry);
        });
        root.put("Accounts", accounts);
        return root;
    }

    static BlueprintRecipients read(CompoundTag root, HolderLookup.Provider registries) {
        var directory = new BlueprintRecipients();
        for (Tag raw : root.getList("Accounts", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            String name = entry.getString("Name");
            if (entry.hasUUID("Id") && !name.isBlank() && name.length() <= 64)
                directory.names.put(entry.getUUID("Id"), name);
        }
        return directory;
    }

    /** Names and account IDs only. Online players already arrive through the vanilla tab list. */
    public record Batch(boolean first, List<GameProfile> players) implements CustomPacketPayload {
        private static final int SIZE = 128;
        public static final Type<Batch> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "blueprint_recipients"));
        static final StreamCodec<FriendlyByteBuf, Batch> CODEC = StreamCodec.of((b, batch) -> {
            b.writeBoolean(batch.first);
            b.writeCollection(batch.players, (out, p) -> {
                out.writeUUID(p.getId());
                out.writeUtf(p.getName(), 64);
            });
        }, b -> new Batch(b.readBoolean(), b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, SIZE),
                in -> new GameProfile(in.readUUID(), in.readUtf(64)))));
        @Override public Type<Batch> type() { return TYPE; }
    }

    void send(ServerPlayer viewer) {
        if (viewer.tickCount < nextRequest.getOrDefault(viewer, 0)) return;
        nextRequest.put(viewer, viewer.tickCount + 20);
        var players = viewer.server.getPlayerList();
        var rows = new ArrayList<GameProfile>();
        for (var entry : names.entrySet()) {
            UUID id = entry.getKey();
            if (viewer.getUUID().equals(id) || players.getPlayer(id) != null) continue;
            rows.add(new GameProfile(id, entry.getValue()));
        }
        rows.sort(Comparator.comparing(GameProfile::getName, String.CASE_INSENSITIVE_ORDER));
        int start = 0;
        do {
            int end = Math.min(rows.size(), start + Batch.SIZE);
            PacketDistributor.sendToPlayer(viewer, new Batch(start == 0, List.copyOf(rows.subList(start, end))));
            start = end;
        } while (start < rows.size());
    }
}

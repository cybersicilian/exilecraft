package com.cybersicilian.exile_wilderness.world.atlas;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared ink belongs to a party and its author. Pings use the same projection but never reach disk. */
public final class PartyMap extends SavedData {
    public static final int LIMIT = 64, LIFE = 15 * 20, COOLDOWN = 2 * 20;
    public record Entry(UUID author, String by, AtlasPin pin, long until) {
        public boolean ping() { return until != 0; }
        public boolean active(long now) { return !ping() || now < until; }
        public boolean owns(UUID id, AtlasPin point) { return !ping() && author.equals(id) && pin.sameSpot(point); }

        private static final Codec<Entry> SAVED = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("author").forGetter(Entry::author),
                Codec.STRING.fieldOf("by").forGetter(Entry::by),
                AtlasPin.PIN.fieldOf("pin").forGetter(Entry::pin))
                .apply(i, (author, by, pin) -> new Entry(author, by, pin, 0)));
        static final StreamCodec<ByteBuf, Entry> WIRE = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Entry::author, ByteBufCodecs.stringUtf8(64), Entry::by,
                AtlasPin.WIRE, Entry::pin, ByteBufCodecs.VAR_LONG, Entry::until, Entry::new);
    }

    private static final Codec<List<Entry>> SAVED = Entry.SAVED.listOf(0, LIMIT);
    private final Map<UUID, List<Entry>> boards = new HashMap<>();

    List<Entry> entries(UUID party) { return boards.getOrDefault(party, List.of()); }
    boolean empty() { return boards.isEmpty(); }

    /** Only the same author can update a shared point. An existing flag keeps its place even at capacity. */
    boolean share(UUID party, UUID author, String by, AtlasPin pin) {
        var entries = entries(party);
        boolean replace = entries.stream().anyMatch(e -> e.owns(author, pin));
        if (!replace && entries.stream().filter(e -> !e.ping()).count() >= LIMIT) return false;
        var board = boards.computeIfAbsent(party, k -> new ArrayList<>());
        board.removeIf(e -> e.owns(author, pin));
        board.add(new Entry(author, by, pin, 0));
        setDirty();
        return true;
    }

    boolean withdraw(UUID party, UUID author, AtlasPin pin) {
        var board = boards.get(party);
        if (board == null || !board.removeIf(e -> e.owns(author, pin) && e.pin().equals(pin))) return false;
        if (board.isEmpty()) boards.remove(party);
        setDirty();
        return true;
    }

    /** One live pulse per character, with a two-second repeat delay. */
    boolean ping(UUID party, UUID author, String by, AtlasPin pin, long now) {
        var board = boards.computeIfAbsent(party, k -> new ArrayList<>());
        for (var e : board) {
            if (e.ping() && e.author().equals(author) && now < e.until() - LIFE + COOLDOWN) return false;
        }
        board.removeIf(e -> e.ping() && e.author().equals(author));
        board.add(new Entry(author, by, pin, now + LIFE));
        return true;
    }

    /** Drop departed authors even when nobody in the old party is online. */
    void prune(long now, BiPredicate<UUID, UUID> member) {
        boards.entrySet().removeIf(board -> {
            board.getValue().removeIf(e -> {
                if (!e.active(now)) return true;
                if (member.test(board.getKey(), e.author())) return false;
                if (!e.ping()) setDirty();
                return true;
            });
            return board.getValue().isEmpty();
        });
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        boards.forEach((party, board) -> {
            var ink = board.stream().filter(e -> !e.ping()).toList();
            if (!ink.isEmpty()) tag.put(party.toString(), SAVED.encodeStart(NbtOps.INSTANCE, ink).getOrThrow());
        });
        return tag;
    }

    static PartyMap load(CompoundTag tag, HolderLookup.Provider lookup) {
        var map = new PartyMap();
        for (String key : tag.getAllKeys()) {
            UUID party;
            try { party = UUID.fromString(key); }
            catch (IllegalArgumentException ignored) { continue; }
            SAVED.parse(NbtOps.INSTANCE, tag.get(key)).result().ifPresent(entries ->
                    map.boards.put(party, new ArrayList<>(entries)));
        }
        return map;
    }
}

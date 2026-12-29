package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Pull the Diary only while reading it. A page token belongs to one screen, never selects a character. */
public final class DiarySync {
    private DiarySync() {}
    public record Read(int token, boolean first) implements CustomPacketPayload {
        static final Type<Read> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "diary_read"));
        static final StreamCodec<FriendlyByteBuf, Read> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Read::token, ByteBufCodecs.BOOL, Read::first, Read::new);
        @Override public Type<Read> type() { return TYPE; }
    }

    public record Part(int token, boolean more, CompoundTag data) implements CustomPacketPayload {
        static final Type<Part> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "diary_part"));
        static final StreamCodec<FriendlyByteBuf, Part> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Part::token, ByteBufCodecs.BOOL, Part::more, ByteBufCodecs.COMPOUND_TAG, Part::data, Part::new);
        @Override public Type<Part> type() { return TYPE; }
    }

    public static volatile Consumer<Part> receive = part -> {};
    private record Cursor(UUID reader, int token, Iterator<CompoundTag> rows) {}
    private static final Map<ServerPlayer, Cursor> pending = new WeakHashMap<>();

    static void register(PayloadRegistrar r) {
        r.playToClient(Part.TYPE, Part.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> receive.accept(msg)));
        r.playToServer(Read.TYPE, Read.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) send(p, msg);
        }));
    }

    private static void send(ServerPlayer p, Read msg) {
        UUID reader = Characters.id(p);
        Cursor cursor = pending.remove(p);
        if (msg.first) {
            var tasks = Diary.tasks(p).stream().map(Diary.Line::save);
            cursor = new Cursor(reader, msg.token, Stream.concat(tasks, Diary.get(p).rows(reader).stream()).iterator());
        } else if (cursor == null || cursor.token != msg.token || !cursor.reader.equals(reader)) return;
        Part part = slice(msg.token, cursor.rows);
        if (part.more) pending.put(p, cursor);
        ToClient.send(p, part);
    }

    static Part slice(int token, Iterator<CompoundTag> rows) {
        ListTag list = new ListTag();
        int bytes = 0;
        while (rows.hasNext() && bytes < 128 * 1024 && list.size() < 128) {
            CompoundTag row = rows.next();
            bytes += row.sizeInBytes();
            list.add(row);
        }
        CompoundTag data = new CompoundTag();
        data.put("rows", list);
        return new Part(token, rows.hasNext(), data);
    }
}

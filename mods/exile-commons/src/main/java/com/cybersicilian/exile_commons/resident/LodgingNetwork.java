package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.ExileCommons;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The lodge's two packets: a lodger's board of towns ({@link Lodgings#interact}), and the town picked on it. A
 * specialist asked to move town uses the same two ({@code world/Relocations}).
 */
public final class LodgingNetwork {
    /** Most towns one board lists (the board's own limit). */
    static final int MOST_TOWNS = 160;

    private LodgingNetwork() {
    }

    /** Server to client: the board standing by {@code lodger}, with every town and what each lacks for them. */
    public record Board(UUID lodger, BlockPos at, List<Lodgings.Choice> towns) implements CustomPacketPayload {
        public static final Type<Board> TYPE = new Type<>(ExileCommons.id("lodging_board"));
        public static final StreamCodec<FriendlyByteBuf, Board> CODEC = StreamCodec.of((buf, b) -> {
            buf.writeUUID(b.lodger);
            buf.writeBlockPos(b.at);
            buf.writeVarInt(b.towns.size());
            for (Lodgings.Choice c : b.towns) {
                buf.writeUUID(c.town());
                buf.writeUtf(c.name(), 64);
                buf.writeInt(c.blocks());
                buf.writeVarInt(c.beds());
                buf.writeUtf(c.lacks(), 96);
            }
        }, buf -> {
            UUID lodger = buf.readUUID();
            BlockPos at = buf.readBlockPos();
            int n = Math.min(buf.readVarInt(), MOST_TOWNS);
            List<Lodgings.Choice> towns = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                towns.add(new Lodgings.Choice(buf.readUUID(), buf.readUtf(64), buf.readInt(), buf.readVarInt(), buf.readUtf(96)));
            }
            return new Board(lodger, at, towns);
        });

        @Override
        public Type<Board> type() {
            return TYPE;
        }
    }

    /** Client to server: send {@code lodger} to live in {@code town}. */
    public record Place(UUID lodger, UUID town) implements CustomPacketPayload {
        public static final Type<Place> TYPE = new Type<>(ExileCommons.id("lodging_place"));
        public static final StreamCodec<ByteBuf, Place> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Place::lodger, UUIDUtil.STREAM_CODEC, Place::town, Place::new);

        @Override
        public Type<Place> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(Board.TYPE, Board.CODEC, (board, ctx) -> ctx.enqueueWork(
                () -> com.cybersicilian.exile_commons.client.LodgingBoard.open(board)));
        r.playToServer(Place.TYPE, Place.CODEC, (place, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            // A specialist living in a town is being moved (world/Relocations); anyone else on a board is a lodger.
            if (!com.cybersicilian.exile_commons.world.Relocations.place(player, place.lodger(), place.town())) {
                Lodgings.place(player, place.lodger(), place.town());
            }
        }));
    }
}

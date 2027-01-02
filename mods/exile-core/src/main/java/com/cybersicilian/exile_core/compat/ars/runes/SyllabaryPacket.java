package com.cybersicilian.exile_core.compat.ars.runes;

import java.util.UUID;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class SyllabaryPacket {
    private static UUID revision(Syllabary desk) { return desk.editVersion(); }

    record Open(BlockPos pos, UUID revision, byte[] pixels, int ink, int charge, int tier, boolean canBind, boolean changed, String status)
            implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Runes.ID, "syllabary_open"));
        static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, open) -> {
            buf.writeBlockPos(open.pos);
            buf.writeUUID(open.revision);
            buf.writeBytes(open.pixels);
            buf.writeVarInt(open.ink);
            buf.writeVarInt(open.charge);
            buf.writeByte(open.tier);
            buf.writeBoolean(open.canBind);
            buf.writeBoolean(open.changed);
            buf.writeUtf(open.status, 160);
        }, buf -> new Open(buf.readBlockPos(), buf.readUUID(), SyllabaryPacket.pixels(buf), buf.readVarInt(),
                buf.readVarInt(), buf.readUnsignedByte(), buf.readBoolean(), buf.readBoolean(), buf.readUtf(160)));
        @Override public Type<Open> type() { return TYPE; }
    }

    record Encode(BlockPos pos, UUID revision, byte[] pixels) implements CustomPacketPayload {
        static final Type<Encode> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Runes.ID, "syllabary_encode"));
        static final StreamCodec<FriendlyByteBuf, Encode> CODEC = StreamCodec.of((buf, edit) -> {
            buf.writeBlockPos(edit.pos);
            buf.writeUUID(edit.revision);
            buf.writeBytes(edit.pixels);
        }, buf -> new Encode(buf.readBlockPos(), buf.readUUID(), SyllabaryPacket.pixels(buf)));
        @Override public Type<Encode> type() { return TYPE; }

        void apply(ServerPlayer player) {
            var world = player.serverLevel();
            if (!player.isAlive() || player.isSpectator() || !player.mayBuild()
                    || player.containerMenu != player.inventoryMenu || !player.canInteractWithBlock(pos, 0)
                    || !world.hasChunkAt(pos) || !world.mayInteract(player, pos)
                    || !(world.getBlockEntity(pos) instanceof Syllabary desk)
                    || !player.getUUID().equals(desk.owner) || !revision.equals(SyllabaryPacket.revision(desk))) return;
            if (desk.encode(world, pixels)) {
                player.getInventory().placeItemBackInInventory(desk.copy());
                Cue.show(player, pos, desk.copy());
            } else {
                Cue.read(player, List.of(Component.literal("Check ink and circle · " + desk.status(world))));
            }
        }
    }

    private static byte[] pixels(FriendlyByteBuf buf) {
        byte[] data = new byte[Syllabary.BYTES];
        buf.readBytes(data);
        return data;
    }

    static void open(ServerPlayer player, Syllabary desk) {
        var binding = desk.binding(player.serverLevel());
        PacketDistributor.sendToPlayer(player, new Open(desk.getBlockPos(), revision(desk), desk.pixels.clone(),
                desk.ink, desk.charge, desk.tier, binding.canBind(), binding.changed(), binding.status()));
    }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("2")
            .playToClient(Open.TYPE, Open.CODEC, (data, ctx) -> ctx.enqueueWork(() -> SyllabaryScreen.open(data)))
            .playToServer(Encode.TYPE, Encode.CODEC, (data, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer player) data.apply(player);
            })));
    }
}

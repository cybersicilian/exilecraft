package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Where an open container keeps its food (#2923): the room's storage class ({@link RoomClimate.Reading#storage()}),
 * which {@link StoredFood} ages it at, told to the player who opened it so the food tooltip can show it
 * ({@code food/client/KeepsTooltip}). The room is read only on the server ({@link RoomClimates#nearby}), so the
 * server says it once per opening, with the menu's id; the client forgets it when another menu opens.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class StoredRoom {
    /** Server to client: the menu {@code containerId} keeps food as {@code storage} (a {@link Spoilage.Storage}). */
    public record Keeps(int containerId, int storage) implements CustomPacketPayload {
        public static final Type<Keeps> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "food_keeps"));
        public static final StreamCodec<FriendlyByteBuf, Keeps> CODEC = StreamCodec.of(
                (buf, k) -> { buf.writeVarInt(k.containerId); buf.writeVarInt(k.storage); },
                buf -> new Keeps(buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What this client was last told. Plain data, safe on either side. */
    private static volatile Keeps client = new Keeps(-1, -1);

    private StoredRoom() {}

    @SubscribeEvent
    public static void onPayloads(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Keeps.TYPE, Keeps.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> client = msg));
    }

    /** The storage class food in a container block ages at: its room's, as {@link StoredFood#settle} reads it. */
    static Spoilage.Storage of(Level level, BlockEntity be) {
        Spoilage.Storage room = RoomClimates.nearby(level, be.getBlockPos(), false, RoomClimate.AVERAGE_SUN).storage();
        // a graded store (#3436): a Rough one is draughty, a Fine one sealed
        if (be instanceof com.cybersicilian.exile_core.storage.StorageBoxBlockEntity box && box.getBlockState().getBlock()
                instanceof com.cybersicilian.exile_core.storage.StorageBoxBlock b && b.graded()) {
            return com.cybersicilian.exile_core.storage.StorageGrade.keeps(room, box.grade());
        }
        return room;
    }

    /** Tells {@code p} where the food in its open menu {@code containerId}, behind {@code be}, keeps. Server side. */
    static void tell(ServerPlayer p, int containerId, BlockEntity be) {
        if (ToClient.canReceive(p, Keeps.TYPE)) ToClient.send(p, new Keeps(containerId, of(p.level(), be).ordinal()));
    }

    /** Where the food in the local player's menu {@code containerId} keeps, or null when the server has not said. Client side. */
    public static @Nullable Spoilage.Storage keeps(int containerId) {
        Keeps k = client;
        Spoilage.Storage[] all = Spoilage.Storage.values();
        return k.containerId() == containerId && k.storage() >= 0 && k.storage() < all.length ? all[k.storage()] : null;
    }
}

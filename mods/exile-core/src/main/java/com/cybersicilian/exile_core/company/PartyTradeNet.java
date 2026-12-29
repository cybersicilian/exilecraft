package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile_core.ExileCore;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Wire messages for party trade. All decisions and inventory changes happen on the server. */
public final class PartyTradeNet {
    private PartyTradeNet() {}
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** request uses the target character as id; all other actions use the server's session id. */
    public record Action(UUID id, int operation, int slot, int revision) implements CustomPacketPayload {
        public static final int REQUEST = 0, OFFER = 1, ACCEPT = 2, CANCEL = 3;
        public static final Type<Action> TYPE = PartyTradeNet.type("party_trade_action");
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.of((b, a) -> {
            b.writeUUID(a.id); b.writeVarInt(a.operation); b.writeVarInt(a.slot); b.writeVarInt(a.revision);
        }, b -> new Action(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A view contains only the two offers, never the other player's inventory. */
    public record View(UUID id, String other, int revision, int slot, ItemStack mine, ItemStack theirs,
                       boolean accepted, boolean otherAccepted, int status) implements CustomPacketPayload {
        public static final int OPEN = 0, FINISHED = 1, CANCELLED = 2, FULL = 3, START = 4, INVITE = 5, EMPTY = 6;
        // Sent only to the editing side. A peer update must not acknowledge an outstanding click.
        public static final int OFFERED = 7, RETRY = 8, REFUSED = 9;
        public static final Type<View> TYPE = PartyTradeNet.type("party_trade_view");
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of((b, v) -> {
            b.writeUUID(v.id); b.writeUtf(v.other, 64); b.writeVarInt(v.revision); b.writeVarInt(v.slot);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(b, v.mine); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, v.theirs);
            b.writeBoolean(v.accepted); b.writeBoolean(v.otherAccepted); b.writeVarInt(v.status);
        }, b -> new View(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(b), ItemStack.OPTIONAL_STREAM_CODEC.decode(b),
                b.readBoolean(), b.readBoolean(), b.readVarInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public static volatile Consumer<View> onView = v -> {};
    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("2")
                .playToServer(Action.TYPE, Action.CODEC, (m, c) -> c.enqueueWork(() -> {
                    if (c.player() instanceof ServerPlayer p) PartyTrade.action(p, m);
                }))
                .playToClient(View.TYPE, View.CODEC, (m, c) -> c.enqueueWork(() -> onView.accept(m))));
    }
}

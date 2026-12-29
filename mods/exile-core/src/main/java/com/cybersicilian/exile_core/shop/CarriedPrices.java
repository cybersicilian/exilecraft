package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * A packed sheet may live only in the server's backpack storage. Send just the player's latest sheets,
 * while Plan or Sharp Eye needs them. Each side owns its map on its game thread. A new player object
 * after respawn or reconnect starts with no previous town prices.
 */
final class CarriedPrices {
    private static final int INTERVAL = 20;
    private static final Map<Player, View> CLIENT = new WeakHashMap<>();
    private static final Map<ServerPlayer, View> SERVER = new WeakHashMap<>();

    private CarriedPrices() {}

    private static final class View {
        int tick = -INTERVAL;
        boolean received;
        List<PriceSlip> sheets = List.of();
    }

    static List<PriceSlip> client(Player player) {
        View view = CLIENT.computeIfAbsent(player, ignored -> new View());
        if (player.tickCount < view.tick || player.tickCount - view.tick >= INTERVAL) {
            view.tick = player.tickCount;
            PacketDistributor.sendToServer(new Ask(!view.received));
        }
        return view.sheets;
    }

    private static void refresh(ServerPlayer player, boolean initial) {
        View view = SERVER.computeIfAbsent(player, ignored -> new View());
        if (player.tickCount >= view.tick && player.tickCount - view.tick < INTERVAL / 2) return;
        view.tick = player.tickCount;
        List<PriceSlip> carried = PriceSlip.carried(player);
        if ((initial || !carried.equals(view.sheets)) && ToClient.send(player, new Sheets(carried))) view.sheets = carried;
    }

    private record Ask(boolean initial) implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "prices_ask"));
        static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Ask::initial, Ask::new);
        @Override public Type<Ask> type() { return TYPE; }
    }

    private record Sheets(List<PriceSlip> slips) implements CustomPacketPayload {
        static final Type<Sheets> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "prices_carried"));
        static final StreamCodec<RegistryFriendlyByteBuf, Sheets> CODEC = StreamCodec.composite(
                PriceSlip.STREAM_CODEC.apply(ByteBufCodecs.list()), Sheets::slips, Sheets::new);
        @Override public Type<Sheets> type() { return TYPE; }
    }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) refresh(player, msg.initial());
                }))
                .playToClient(Sheets.TYPE, Sheets.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    View view = CLIENT.computeIfAbsent(ctx.player(), ignored -> new View());
                    view.sheets = List.copyOf(msg.slips());
                    view.received = true;
                })));
    }
}

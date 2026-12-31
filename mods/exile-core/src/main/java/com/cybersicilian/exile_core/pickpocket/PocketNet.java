package com.cybersicilian.exile_core.pickpocket;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The pocket view's messages (#1430): the server shows a pocket, the client lifts, plants or leaves. */
public final class PocketNet {
    private PocketNet() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /**
     * Server to client: a mark's pocket. {@code items} holds each pocket, then the hands; a pocket the thief can't see
     * into (no Light Touch) is sent empty with occupancy and optional Window Shop shape in {@code full}. {@code ticks} is how long a lift takes.
     */
    public record View(int entity, Component name, List<ItemStack> items, int full, int hands, boolean plant, int ticks)
            implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(id("pocket_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeVarInt(v.entity);
            ComponentSerialization.STREAM_CODEC.encode(buf, v.name);
            ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(buf, v.items);
            buf.writeVarInt(v.full);
            buf.writeVarInt(v.hands);
            buf.writeBoolean(v.plant);
            buf.writeVarInt(v.ticks);
        }, buf -> new View(buf.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                buf.readVarInt()));

        /** Whether pocket {@code i} holds something, seen or only felt. */
        public boolean holds(int i) {
            return !items.get(i).isEmpty() || (full & (1 << i)) != 0;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the lift broke off or was caught; the view closes. */
    public record Close(int entity) implements CustomPacketPayload {
        public static final Type<Close> TYPE = new Type<>(id("pocket_close"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Close> CODEC =
                ByteBufCodecs.VAR_INT.map(Close::new, Close::entity).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * Client to server: lift pocket {@code slot} ({@code slot >= 0}), plant hotbar slot {@code hotbar} into the
     * first empty pocket ({@code hotbar >= 0}), or leave (both below 0).
     */
    public record Act(int entity, int slot, int hotbar) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(id("pocket_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Act::entity, ByteBufCodecs.VAR_INT, Act::slot, ByteBufCodecs.VAR_INT, Act::hotbar,
                Act::new);

        public static Act leave(int entity) { return new Act(entity, -1, -1); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<View> onView = v -> {};
    public static volatile Consumer<Close> onClose = c -> {};

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(View.TYPE, View.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onView.accept(msg)))
                .playToClient(Close.TYPE, Close.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onClose.accept(msg)))
                .playToServer(Act.TYPE, Act.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) Pickpocket.act(p, msg);
                })));
    }
}

package com.cybersicilian.exile_core.holder;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Holders on the belt (docs/holders.md): the first {@link #MAX} kinds of holder you carry hang at your waist, hotbar
 * first, so a gardener reads as a gardener from across the field. No slot: it is drawn from what you carry. Other
 * players' inventories never reach a client, so the server sends each player's belt (the holders' items, not what is
 * in them) to everyone who sees them, when it changes. {@code client/HolderBelt} draws it.
 */
public final class BeltSync {
    public static final int MAX = 3;
    static final int EVERY = 20;

    /** Server to client: the holder items {@code entity} wears at the waist, in order. */
    public record Belt(int entity, List<Item> items) implements CustomPacketPayload {
        public static final Type<Belt> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "holder_belt"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Belt> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Belt::entity,
                ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list(MAX)), Belt::items, Belt::new);

        @Override
        public Type<Belt> type() { return TYPE; }
    }

    /** Server: the belt last sent for each player. */
    private static final Map<UUID, List<Item>> SENT = new ConcurrentHashMap<>();
    /** Client: the belt heard for each entity id. */
    private static final Map<Integer, List<Item>> HEARD = new ConcurrentHashMap<>();

    private BeltSync() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Belt.TYPE, Belt.CODEC, (msg, ctx) -> HEARD.put(msg.entity(), msg.items())));
        NeoForge.EVENT_BUS.addListener(BeltSync::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer wearer && e.getEntity() instanceof ServerPlayer watcher) {
                List<Item> b = SENT.get(wearer.getUUID());
                if (b != null && !b.isEmpty()) ToClient.send(watcher, new Belt(wearer.getId(), b));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** Client: the holder items heard for this entity, as stacks to draw; empty when none. */
    public static List<ItemStack> heard(int entity) {
        List<Item> items = HEARD.get(entity);
        if (items == null) return List.of();
        List<ItemStack> out = new ArrayList<>(items.size());
        for (Item i : items) out.add(new ItemStack(i));
        return out;
    }

    /** The holder items {@code inv} shows at the waist: the first {@link #MAX} kinds, hotbar first. Alchemy's quick drink reads it. */
    public static List<Item> belt(Inventory inv) {
        List<Item> out = new ArrayList<>(MAX);
        for (ItemStack s : inv.items) {
            if (out.size() == MAX) break;
            if (HolderItem.is(s) && !HolderItem.lines(s).isEmpty() && !out.contains(s.getItem())) out.add(s.getItem());
        }
        return out;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        List<Item> now = belt(p.getInventory());
        List<Item> last = SENT.put(p.getUUID(), now);
        if (last == null ? !now.isEmpty() : !last.equals(now))
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Belt(p.getId(), now));
    }
}

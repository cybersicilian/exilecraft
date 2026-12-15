package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Fitted implants as others see them (#2967): implants are saved with the player on the server and never reach a
 * client, so the server sends each player's fitted implants, by body part, to everyone who sees them (and to the
 * wearer), when they change. {@code client/ImplantWornLayer} draws them on the body model. Core's own implants and the
 * adapter slots come from the {@link ImplantData loadout}; CelesTech's come through {@link CelestechImplants}, each
 * shown on the part its zone sits in (an arm or leg implant on both sides). As {@code holder/BeltSync} does for holders.
 */
public final class ImplantSync {
    /** The most implants sent for one player: every part's slots with the frame fitted, and CelesTech's families. */
    public static final int MAX = 48;
    static final int EVERY = 20;

    /** One fitted implant: the part it sits in and the item that is the implant. */
    public record Worn(BodyPart part, Item item) {
        static final StreamCodec<RegistryFriendlyByteBuf, Worn> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(i -> BodyPart.values()[i], BodyPart::ordinal), Worn::part,
                ByteBufCodecs.registry(Registries.ITEM), Worn::item, Worn::new);
    }

    /** Server to client: what {@code entity} has fitted, in part order then slot order. */
    public record Fitted(int entity, List<Worn> worn) implements CustomPacketPayload {
        public static final Type<Fitted> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "implants_worn"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fitted> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fitted::entity,
                Worn.CODEC.apply(ByteBufCodecs.list(MAX)), Fitted::worn, Fitted::new);

        @Override
        public Type<Fitted> type() { return TYPE; }
    }

    /** Server: what was last sent for each player (the entity id too: a respawned body is a new entity). */
    private static final Map<UUID, Fitted> SENT = new ConcurrentHashMap<>();
    /** Client: what was heard for each entity id. */
    private static final Map<Integer, List<Worn>> HEARD = new ConcurrentHashMap<>();

    private ImplantSync() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Fitted.TYPE, Fitted.CODEC, (msg, ctx) -> {
                    if (msg.worn().isEmpty()) HEARD.remove(msg.entity());
                    else HEARD.put(msg.entity(), msg.worn());
                }));
        NeoForge.EVENT_BUS.addListener(ImplantSync::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer wearer && e.getEntity() instanceof ServerPlayer watcher) {
                Fitted f = SENT.get(wearer.getUUID());
                if (f != null && !f.worn().isEmpty()) ToClient.send(watcher, new Fitted(wearer.getId(), f.worn()));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** Client: the implants heard for this entity; empty when none. */
    public static List<Worn> heard(int entity) {
        return HEARD.getOrDefault(entity, List.of());
    }

    /** What {@code p} has fitted that has an item to show, part by part: Core's slots first, then CelesTech's. */
    public static List<Worn> worn(ServerPlayer p) {
        List<Worn> out = new ArrayList<>();
        ImplantData d = Implants.data(p);
        for (BodyPart part : BodyPart.values()) {
            for (String id : d.loadout.at(part)) {
                ResourceLocation key = ResourceLocation.tryParse(id);
                Item item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
                if (item != Items.AIR && out.size() < MAX) out.add(new Worn(part, item));
            }
            for (CelestechImplants.Entry e : CelestechImplants.installedIn(p, part)) {
                Item item = CelestechImplants.item(e.familyId(), e.tier()).orElse(Items.AIR);
                if (item != Items.AIR && out.size() < MAX) out.add(new Worn(part, item));
            }
        }
        return out;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        if (!ToClient.canReceive(p, Fitted.TYPE)) return;   // a GameTest's mock player or a FakePlayer: nobody to show
        Fitted now = new Fitted(p.getId(), worn(p));
        Fitted last = SENT.put(p.getUUID(), now);
        if (last == null ? !now.worn().isEmpty() : !last.equals(now))
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, now);
    }
}

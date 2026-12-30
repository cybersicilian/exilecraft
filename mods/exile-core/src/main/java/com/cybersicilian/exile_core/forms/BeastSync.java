package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.VampireSight;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Which forms show on whose body, told to everyone who sees them: the werewolf's beast shape (#1110,
 * {@link com.cybersicilian.exile_core.forms.client.BeastLook}) and the vampire's pallor and red eyes (#2838,
 * {@link com.cybersicilian.exile_core.forms.client.VampireLook}). The server checks each player once a second and sends
 * a change only; a watcher who starts tracking someone showing a form is told at once, and a respawn or a change of
 * dimension (a new entity id) is told again.
 */
public final class BeastSync {
    static final int EVERY = 20;

    /** What a body shows, as bits of {@link Look#shows}. */
    public static final int BEAST = 1, PALE = 2;

    /** Server to client: entity {@code entity} shows the forms in {@code shows} ({@link #BEAST}, {@link #PALE}), and no others. */
    public record Look(int entity, int shows) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "form_look"));
        public static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Look::entity, ByteBufCodecs.VAR_INT, Look::shows, Look::new);

        @Override
        public Type<Look> type() { return TYPE; }
    }

    /** Server: what each player was last told to show (absent for nothing). */
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();
    /** Client: what each entity id was heard to show (absent for nothing). */
    private static final Map<Integer, Integer> HEARD = new ConcurrentHashMap<>();

    private BeastSync() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Look.TYPE, Look.CODEC, (msg, ctx) -> {
                    if (msg.shows() != 0) HEARD.put(msg.entity(), msg.shows());
                    else HEARD.remove(msg.entity());
                }));
        NeoForge.EVENT_BUS.addListener(BeastSync::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer shown && e.getEntity() instanceof ServerPlayer watcher) {
                Integer shows = SENT.get(shown.getUUID());
                if (shows != null) ToClient.send(watcher, new Look(shown.getId(), shows));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> SENT.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> SENT.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            if (net.neoforged.fml.ModList.get().isLoaded("geckolib"))   // the drawn werewolf is a GeckoLib model (#2837)
                com.cybersicilian.exile_core.forms.client.BeastLook.init(modBus);
            com.cybersicilian.exile_core.forms.client.VampireLook.init();
            com.cybersicilian.exile_core.forms.client.BeastCoat.init();   // Werewolves' forms on each species (#3059)
        }
    }

    /** Client: whether this entity was last heard to be in beast shape. */
    public static boolean heard(int entity) { return (HEARD.getOrDefault(entity, 0) & BEAST) != 0; }

    /** Client: whether this entity was last heard to show a vampire's pallor. */
    public static boolean pale(int entity) { return (HEARD.getOrDefault(entity, 0) & PALE) != 0; }

    public static int sight(int id) { return HEARD.getOrDefault(id, 0); }

    /** Client: forgets everything heard (leaving a server). */
    public static void forget() { HEARD.clear(); }

    /** What this player's body shows now, as {@link Look#shows} bits. */
    static int shows(ServerPlayer p) {   // a bridged werewolf is drawn by Werewolves itself, so BeastLook stands down (#3056)
        return (!Forms.bridged(Werewolf.FORM) && Werewolf.beast(p) ? BEAST : 0) | (Forms.has(p, Vampire.FORM) ? PALE | VampireSight.look(p) : 0);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (p.tickCount % EVERY == 0 || (SENT.getOrDefault(p.getUUID(), 0) & PALE) != 0) refresh(p);
    }

    public static void refresh(ServerPlayer p) {
        int now = shows(p);
        if (now == SENT.getOrDefault(p.getUUID(), 0)) return;
        if (now != 0) SENT.put(p.getUUID(), now);
        else SENT.remove(p.getUUID());
        Look msg = new Look(p.getId(), now);
        ToClient.send(p, msg);
        PacketDistributor.sendToPlayersTrackingEntity(p, msg);
    }
}

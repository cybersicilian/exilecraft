package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The skills that sharpen what the HUD tells you (docs/progression/skills-niche-12.md): Navigation the compass bar,
 * Self Awareness the four vitals, Precision the figures you read (another session's, skills-niche-13.md). {@link com.cybersicilian.exile.rules.sense.Fidelity} holds the rules; this tells the
 * client its levels (at login, on respawn, and when either changes, so nothing rides a tick) and pays the acts:
 * {@link #NAVIGATE} by distance travelled with a compass ({@code event/NicheTicks}), {@link #HURT} by the damage you
 * take (here) and {@link #WINDED} when stamina runs dry ({@code stamina/Stamina}).
 */
public final class Senses {
    public static final String NAVIGATION = "navigation", SELF_AWARENESS = "self_awareness", PRECISION = "precision";
    public static final ResourceLocation NAVIGATE = act("navigate"), HURT = act("hurt"), WINDED = act("winded");
    /**
     * Self Awareness's Inner Ear perks the HUD acts on itself ({@code hud.client.InnerEar}; known there through
     * {@link FightSync}). Steady Breathing and Last Reserves are the server's, in {@code stamina/Stamina}.
     */
    public static final String GUT_FEELING = "self_awareness.gut_feeling", PINS_AND_NEEDLES = "self_awareness.pins_and_needles",
            BODY_CLOCK = "self_awareness.body_clock";
    /** The most damage one hit counts for: a fall into the void teaches no more than a bad fall. */
    static final int HURT_CAP = 20;

    /** Server to client: the levels the HUD and tooltips read (Precision: docs/progression/skills-niche-13.md). */
    public record Sync(int navigation, int selfAwareness, int precision) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(act("senses"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> { buf.writeVarInt(s.navigation); buf.writeVarInt(s.selfAwareness); buf.writeVarInt(s.precision); },
                buf -> new Sync(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final Map<UUID, Sync> SENT = new ConcurrentHashMap<>();
    /** What this client was last told; level 0 until the server says otherwise. Plain data, safe on either side. */
    private static volatile Sync client = new Sync(0, 0, 0);

    private Senses() {}

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> client = msg)));
        NeoForge.EVENT_BUS.register(new Senses());
        ExileXp.onTrained((p, s) -> {
            if (NAVIGATION.equals(s.id()) || SELF_AWARENESS.equals(s.id()) || PRECISION.equals(s.id())) sync(p, false);
        });
    }

    /** The local player's Navigation level, as the server last said. Client side. */
    public static int navigation() { return client.navigation; }

    /** The local player's Self Awareness level, as the server last said. Client side. */
    public static int selfAwareness() { return client.selfAwareness; }

    /** The local player's Precision level, as the server last said. Client side. */
    public static int precision() { return client.precision; }

    static int level(ServerPlayer p, String id) {
        return Skill.byId(id).map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** Tells the client its levels when they changed since it was last told, or always when {@code force}. */
    static void sync(Player player, boolean force) {
        if (!(player instanceof ServerPlayer p)) return;
        Sync next = new Sync(level(p, NAVIGATION), level(p, SELF_AWARENESS), level(p, PRECISION));
        if (!force && next.equals(SENT.get(p.getUUID()))) return;
        SENT.put(p.getUUID(), next);
        ToClient.send(p, next);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) { sync(e.getEntity(), true); }

    /** Also a handing over between sleepers, which respawns the body (character.SleeperSwap). */
    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) { sync(e.getEntity(), true); }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { SENT.remove(e.getEntity().getUUID()); }

    /** Self Awareness: being hurt teaches you how hurt you are, by the damage taken. */
    @SubscribeEvent
    public void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getNewDamage() < 1) return;
        ActXpTable.award(p, HURT, null, Math.min(HURT_CAP, Math.round(e.getNewDamage())));
    }
}

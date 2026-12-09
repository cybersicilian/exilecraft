package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The local player's Archery, Throwing and Gunnery levels and whether they have Hold Breath, sent to their client when one changes (#2473), so the
 * crosshair can sway as widely as {@link RangedAim}'s shots stray ({@code combat/client/AimSway}). Same shape as
 * {@code agility.AgilitySync}.
 */
public record AimSync(int archery, int throwing, int gunnery, boolean holdBreath) implements CustomPacketPayload {
    public static final Type<AimSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "aim_levels"));
    public static final StreamCodec<FriendlyByteBuf, AimSync> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AimSync::archery, ByteBufCodecs.VAR_INT, AimSync::throwing,
            ByteBufCodecs.VAR_INT, AimSync::gunnery, ByteBufCodecs.BOOL, AimSync::holdBreath, AimSync::new).cast();
    private static final int CHECK_TICKS = 40;
    private static final Map<UUID, AimSync> SENT = new ConcurrentHashMap<>();
    /** The local player's levels; 0 (a novice's sway) until the server says. */
    private static volatile AimSync client = new AimSync(0, 0, 0, false);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** The local player's level in a ranged skill (Archery, Throwing or Gunnery; 0 for any other or before the server says). */
    public static int clientLevel(Skill skill) {
        AimSync c = client;
        if (skill == Skill.ARCHERY) return c.archery();
        if (skill == Skill.THROWING) return c.throwing();
        return skill == Skill.GUNNERY ? c.gunnery() : 0;
    }

    /** Whether the local player holds a full draw steady (Archery's Hold Breath). */
    public static boolean clientHoldsBreath() { return client.holdBreath(); }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(TYPE, CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> client = msg)));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % CHECK_TICKS == 0) send(sp, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) send(sp, true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    private static void send(ServerPlayer sp, boolean always) {
        var xp = ExileXp.of(sp);
        AimSync now = new AimSync(xp.level(Skill.ARCHERY), xp.level(Skill.THROWING), xp.level(Skill.GUNNERY),
                com.cybersicilian.exile_core.skills.ExileSkills.has(sp, RangedAim.HOLD_BREATH));
        if (!always && now.equals(SENT.get(sp.getUUID()))) return;
        if (ToClient.send(sp, now)) SENT.put(sp.getUUID(), now);
    }
}

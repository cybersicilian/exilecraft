package com.cybersicilian.exile_core.agility;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile.rules.agility.AgilityRules.Move;
import com.cybersicilian.exile.rules.agility.AgilityRules.Verdict;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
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
 * The moves a player may do now, one bit per {@link Move}, their Agility level and the perk-opened ParCool actions, one
 * bit per {@link AgilityRules#PARCOOL_PERKS} entry, sent to that player's client when any changes. Client-side movement
 * mods ask {@link #clientAllowed} (Jump Over Fences' hop, #670), {@link #clientLevel} (ParCool's actions, #933) or
 * {@link #clientPerk} (Vault and Kick Off, #98).
 */
public record AgilitySync(int allowed, int level, int perks) implements CustomPacketPayload {
    public static final Type<AgilitySync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "agility_moves"));
    public static final StreamCodec<FriendlyByteBuf, AgilitySync> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AgilitySync::allowed, ByteBufCodecs.VAR_INT, AgilitySync::level,
            ByteBufCodecs.VAR_INT, AgilitySync::perks, AgilitySync::new).cast();
    private static final int CHECK_TICKS = 20;
    private static final Map<UUID, AgilitySync> SENT = new ConcurrentHashMap<>();
    /** The local player's moves and level; nothing until the server says. */
    private static volatile AgilitySync client = new AgilitySync(0, 0, 0);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static boolean clientAllowed(Move move) { return (client.allowed() & bit(move)) != 0; }

    /** The local player's Agility level (0 until the server says). */
    public static int clientLevel() { return client.level(); }

    /** Whether the local player has the perk that opens the ParCool action {@code path} (false until the server says). */
    public static boolean clientPerk(String path) {
        List<Map.Entry<String, String>> perks = AgilityRules.PARCOOL_PERKS;
        for (int i = 0; i < perks.size(); i++) if (perks.get(i).getKey().equals(path)) return (client.perks() & 1 << i) != 0;
        return false;
    }

    static int bit(Move move) { return 1 << move.ordinal(); }

    /** The bits for every perk-opened ParCool action the player has the perk for. */
    static int perkMask(ServerPlayer player) {
        int m = 0;
        List<Map.Entry<String, String>> perks = AgilityRules.PARCOOL_PERKS;
        for (int i = 0; i < perks.size(); i++) if (ExileSkills.has(player, perks.get(i).getValue())) m |= 1 << i;
        return m;
    }

    /** The bits for every move {@link Agility#allowed} lets the player do now. */
    static int mask(ServerPlayer player) {
        int m = 0;
        for (Move move : Move.values()) if (Agility.allowed(player, move) == Verdict.ALLOWED) m |= bit(move);
        return m;
    }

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
        AgilitySync now = new AgilitySync(mask(sp), ExileXp.of(sp).level(Skill.AGILITY), perkMask(sp));
        if (!always && now.equals(SENT.get(sp.getUUID()))) return;
        if (ToClient.send(sp, now)) SENT.put(sp.getUUID(), now);
    }
}

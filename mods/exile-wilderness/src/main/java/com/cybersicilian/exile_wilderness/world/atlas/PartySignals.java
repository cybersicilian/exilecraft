package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.CompanyRegister;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Send one bounded snapshot on change only. A party can see its own dimension, never another party's book. */
public record PartySignals(UUID party, String dimension, List<PartyMap.Entry> entries) implements CustomPacketPayload {
    public static final UUID NONE = new UUID(0, 0);
    private static final PartySignals EMPTY = new PartySignals(NONE, "", List.of());
    private static final Type<PartySignals> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "party_atlas"));
    static final StreamCodec<ByteBuf, PartySignals> WIRE = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, PartySignals::party,
            ByteBufCodecs.STRING_UTF8, PartySignals::dimension,
            PartyMap.Entry.WIRE.apply(ByteBufCodecs.list(PartyMap.LIMIT + 32)), PartySignals::entries, PartySignals::new);
    private static volatile PartySignals received = EMPTY;
    private static final Map<UUID, PartySignals> SENT = new HashMap<>();
    private static final SavedData.Factory<PartyMap> FACTORY = new SavedData.Factory<>(PartyMap::new, PartyMap::load, null);
    private static boolean changed;

    @Override public Type<PartySignals> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, WIRE, (msg, ctx) -> ctx.enqueueWork(() -> received = msg));
    }

    static void unload(LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) received = EMPTY;
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) SENT.remove(p.getUUID());
    }

    static void changedWorld(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) SENT.remove(p.getUUID());
    }

    static void clonePlayer(PlayerEvent.Clone e) {
        if (e.getEntity() instanceof ServerPlayer p) SENT.remove(p.getUUID());
    }

    static void stop(ServerStoppedEvent e) {
        changed = false;
        SENT.clear();
    }

    public static List<PartyMap.Entry> visible(UUID current, String dim) {
        return received.forViewer(current, dim);
    }

    List<PartyMap.Entry> forViewer(UUID current, String dim) {
        return party.equals(current) && dimension.equals(dim) ? entries : List.of();
    }

    private static PartyMap data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "exile_party_atlas");
    }

    static boolean publish(ServerPlayer p, UUID party, AtlasPin pin, AtlasPin.Action action) {
        var map = data(p.server);
        UUID author = Characters.id(p);
        String name = Characters.name(p);
        if (name.length() > 64) name = name.substring(0, 64);
        boolean accepted = switch (action) {
            case SHARE -> map.share(party, author, name, pin);
            case PING -> map.ping(party, author, name, pin, p.level().getGameTime());
            case WITHDRAW -> map.withdraw(party, author, pin);
            default -> false;
        };
        if (accepted && action == AtlasPin.Action.PING) {
            for (var other : Fellows.partyAwake(p)) {
                if (other.level() == p.level() && !other.isSpectator()) {
                    other.displayClientMessage(Component.translatable("screen.exile_wilderness.atlas.ping_notice", name), true);
                }
            }
        }
        changed |= accepted;
        return accepted;
    }

    static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (!changed && server.getTickCount() % 10 != 0) return;
        changed = false;
        var map = data(server);
        if (map.empty() && SENT.isEmpty()) return;
        var companies = CompanyRegister.get(server).all();
        map.prune(server.overworld().getGameTime(), (party, author) ->
                companies.get(party).map(c -> c.has(author)).orElse(false));

        // Construct each party/dimension view once per pass. Empty snapshots clear the last marker on leave.
        record Key(UUID party, String dim) {}
        Map<Key, PartySignals> views = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            var party = Fellows.party(p);
            var last = SENT.get(p.getUUID());
            PartySignals next = EMPTY;
            if (party.isPresent() && !p.isSpectator()) {
                var key = new Key(party.get().id(), p.level().dimension().location().toString());
                next = views.computeIfAbsent(key, k -> {
                    var marks = map.entries(k.party()).stream().filter(m -> m.pin().dimension().equals(k.dim())).toList();
                    return marks.isEmpty() ? EMPTY : new PartySignals(k.party(), k.dim(), marks);
                });
            }
            if ((next == EMPTY && last == null) || next.equals(last)) continue;
            if (ToClient.send(p, next)) {
                if (next == EMPTY) SENT.remove(p.getUUID());
                else SENT.put(p.getUUID(), next);
            }
        }
    }
}

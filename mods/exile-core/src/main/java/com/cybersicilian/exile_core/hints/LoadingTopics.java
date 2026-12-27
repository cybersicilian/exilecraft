package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.DiscoveryDeck;
import com.cybersicilian.exile.rules.hints.DiscoveryDeck.Lead;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperWokeEvent;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.Leases;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.recipes.Met;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import io.netty.buffer.ByteBuf;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only public topic keys go over the wire. Never send a character's inventory, Diary or identity. */
public record LoadingTopics(boolean reset, List<String> tickets) implements CustomPacketPayload {
    public static final Type<LoadingTopics> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "loading_topics"));
    private static final StreamCodec<ByteBuf, LoadingTopics> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, LoadingTopics::reset,
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(512)), LoadingTopics::tickets, LoadingTopics::new);
    public static final List<Lead> LEADS = read();
    public static volatile Consumer<LoadingTopics> receive = ignored -> {};
    private record Sent(UUID character, List<String> tickets) {}
    private static final Map<UUID, Sent> SENT = new ConcurrentHashMap<>();

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    private static List<Lead> read() {
        try (InputStream in = LoadingTopics.class.getResourceAsStream("/assets/exile_core/lore/loading_discoveries.txt")) {
            if (in == null) return List.of();
            return DiscoveryDeck.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Could not load discovery clues", e);
            return List.of();
        }
    }

    static void init(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(TYPE, CODEC, (msg, ctx) -> ctx.enqueueWork(() -> receive.accept(msg))));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) sync(p);
        });
        NeoForge.EVENT_BUS.addListener((SleeperWokeEvent e) -> sync(e.player()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    static void sync(ServerPlayer p) {
        if (LEADS.isEmpty() || !ToClient.canReceive(p, TYPE)) return;
        UUID character = Characters.id(p);
        var met = p.getData(Met.THINGS);
        var firsts = ExileXp.of(p).progress();
        var hints = p.getData(ExileHints.SEEN);
        Set<String> facts = new HashSet<>();
        if (Fellows.party(p).isPresent()) facts.add("party");
        if (Fellows.house(p).isPresent()) facts.add("house");
        if (Leases.held(p).isPresent()) facts.add("lease");
        var home = HouseData.get(p.server).of(character);
        if (home != null && home.found()) {
            facts.add("home");
            for (var room : home.rooms) {
                facts.add("room/" + room.type());
                if (room.reading().assessed()) facts.add("appraisal");
            }
        }
        // Reading records distinct signs via NicheMakes.firstTime. Inspect without creating a memo.
        if (!p.getPersistentData().getCompound("exile_niche").getList("signs", Tag.TAG_STRING).isEmpty()) {
            facts.add("read_sign");
        }
        var study = p.getData(Hearing.STUDY);
        if (Tongues.all().keySet().stream().anyMatch(id -> study.points(id) > 0)) facts.add("language");

        // Tutorial prompts belong to the account. They lower priority less than this character's
        // own tools and actions. Clearing the visible journal doesn't erase either signal.
        List<String> weights = DiscoveryDeck.tickets(LEADS, hints::has,
                signal -> facts.contains(signal) || met.has(signal) || firsts.seen(signal));
        Sent before = SENT.get(p.getUUID());
        boolean reset = before == null || !before.character().equals(character);
        if (!reset && before.tickets().equals(weights)) return;
        if (ToClient.send(p, new LoadingTopics(reset, weights))) SENT.put(p.getUUID(), new Sent(character, weights));
    }
}

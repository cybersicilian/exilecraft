package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Decree;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Entry;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Present;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Reserve;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Request;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.cybersicilian.exile_core.world.TableSides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned proposals. A request names a line the player saw, never an arbitrary house, town or price. */
final class CouncilDesk {
    private record Origin(ResourceKey<Level> level, Optional<BlockPos> table, Optional<PlayerOrder> letter) {
        boolean valid(ServerPlayer p) {
            if (!p.isAlive() || !level.equals(p.level().dimension())) return false;
            if (table.isEmpty()) return letter.filter(o -> RealmLetters.carries(p, o.kind(), o.target())).isPresent();
            var at = table.get();
            return p.canInteractWithBlock(at, 1.0) && p.serverLevel().hasChunkAt(at)
                    && hosts(p.serverLevel().getBlockState(at));
        }

        boolean permits(Entry entry) {
            return letter.isEmpty() || entry.action() instanceof Decree d && letter.get().equals(d.order());
        }
    }

    private record Session(long token, long expires, UUID who, Origin source, ItemStack hand, CouncilFolio book) {}
    private static final Map<UUID, Session> OPEN = new HashMap<>();
    private static final Map<UUID, Long> READ_AT = new HashMap<>();

    private CouncilDesk() {}

    /** Every desk from the pack's survey tag, plus the original table in pre-retirement saves. */
    static boolean hosts(BlockState desk) {
        return TableSides.MAP.hosts(desk) || desk.is(Blocks.CARTOGRAPHY_TABLE);
    }

    /** Keep desk sides for map work. Crouch-use the top with a proposed gift or an empty hand. */
    static boolean opens(BlockState desk, Direction face) {
        return desk.is(Blocks.CARTOGRAPHY_TABLE) || face == Direction.UP && TableSides.MAP.hosts(desk);
    }

    static void close(UUID id) { OPEN.remove(id); READ_AT.remove(id); }
    static void clear() { OPEN.clear(); READ_AT.clear(); }

    private static boolean ready(ServerPlayer p) {
        long now = p.server.overworld().getGameTime();
        if (now < READ_AT.getOrDefault(p.getUUID(), 0L)) return false;
        READ_AT.put(p.getUUID(), now + 4);
        return true;
    }

    static void open(ServerPlayer p, BlockPos table) {
        Origin source = new Origin(p.level().dimension(), Optional.of(table.immutable()), Optional.empty());
        if (!source.valid(p) || !ready(p)) return;
        CouncilFolio book = read(p, source);
        Tab start = !book.hasCharter
                && RealmOrders.signingHouse(p).isPresent() ? Tab.TITLES : Tab.TOWNS;
        begin(p, 0, source, book, start, 0, "");
    }

    /** Old books cannot spend by command. A warning or claim may review just that decision away from the table. */
    static boolean letter(ServerPlayer p, String raw, int target) {
        if (!ready(p)) return false;
        var h = RealmOrders.signingHouse(p);
        String key = raw.toUpperCase(Locale.ROOT);
        if (h.isPresent() && (key.equals("DECLARE") || key.equals("EXPOSE") || key.equals("HOLD_PEACE"))) {
            PlayerOrder order = new PlayerOrder(h.get(), PlayerOrder.Kind.valueOf(key), target);
            Origin source = new Origin(p.level().dimension(), Optional.empty(), Optional.of(order));
            if (!source.valid(p)) {
                Words.read(p, Component.literal("Carry the matching letter or visit a Survey Desk."));
                return false;
            }
            CouncilFolio book = read(p, source);
            for (Tab t : Tab.values()) {
                List<Entry> entries = book.rows(t);
                for (int i = 0; i < entries.size(); i++) {
                    if (!source.permits(entries.get(i))) continue;
                    begin(p, 0, source, book, t, i, "Review the reply before signing.");
                    return true;
                }
            }
        }
        Words.read(p, Component.literal("Review current orders by crouch-using the top of a Survey Desk."));
        return false;
    }

    static CouncilFolio read(ServerPlayer p) {
        return read(p, new Origin(p.level().dimension(), Optional.empty(), Optional.empty()));
    }

    private static CouncilFolio read(ServerPlayer p, Origin source) {
        CouncilFolio book = new CouncilFolio("Council Map Folio", ExileServices.sim().turn());
        if (source.letter().isEmpty()) CouncilTowns.read(p, book);
        CouncilPolitics.read(p, book);
        for (Tab t : Tab.values()) {
            if (source.letter().isPresent()) book.rows(t).removeIf(row -> !source.permits(row));
            if (book.rows(t).isEmpty()) book.note(t, "Map Table", "Council",
                    "Crouch-use the top of a Survey Desk to see all current business. An old letter may have expired.");
        }
        return book;
    }

    private static void begin(ServerPlayer p, long previous, Origin origin, CouncilFolio book, Tab tab, int index, String message) {
        Session s = new Session(UUID.randomUUID().getLeastSignificantBits(), p.server.overworld().getGameTime() + 3600,
                Characters.id(p), origin, p.getMainHandItem().copy(), book);
        OPEN.put(p.getUUID(), s);
        send(p, s, previous, tab, index, message);
    }

    private static void send(ServerPlayer p, Session s, long previous, Tab tab, int index, String message) {
        PacketDistributor.sendToPlayer(p, s.book.page(s.token, previous, tab, index, message));
    }

    static void turn(ServerPlayer p, CouncilNetwork.Turn msg) {
        Session s = OPEN.get(p.getUUID());
        if (s == null || msg.token() != s.token || msg.tab() < 0 || msg.tab() >= Tab.values().length
                || msg.request() < 0 || msg.request() >= Request.values().length) return;
        Request request = Request.values()[msg.request()];
        if (request == Request.CLOSE) { OPEN.remove(p.getUUID()); return; }
        if (s.expires < p.server.overworld().getGameTime() || !s.who.equals(Characters.id(p)) || !s.source.valid(p)) {
            OPEN.remove(p.getUUID());
            PacketDistributor.sendToPlayer(p, CouncilNetwork.Book.closed(s.token, msg.tab()));
            return;
        }
        Tab t = Tab.values()[msg.tab()];
        int i = msg.index();
        List<Entry> entries = s.book.rows(t);
        if (request == Request.BROWSE) { send(p, s, s.token, t, i, ""); return; }
        if (i < 0 || i >= entries.size()) return;
        if (!ready(p)) { send(p, s, s.token, t, i, "Wait a moment before signing."); return; }
        OPEN.remove(p.getUUID()); // every review token is single-use, including stale and failed decisions
        CouncilFolio current = read(p, s.source);
        if (request == Request.REFRESH) { begin(p, s.token, s.source, current, t, i, "Updated"); return; }
        Entry prior = entries.get(i);
        boolean unchanged = !p.isSpectator() && s.source.permits(prior)
                && permits(prior, s.book.season, current, t, ItemStack.matches(s.hand, p.getMainHandItem()));
        String result = "Conditions changed. Review the new figures before signing.";
        if (unchanged) {
            boolean signed = sign(p, prior);
            if (signed) {
                result = switch (prior.action()) {
                    case Reserve r -> "Reserve changed · " + CouncilFolio.words(r.change().good()) + " · " + r.change().after();
                    case Present ignored -> "Gift sent · " + prior.text().title();
                    case Decree ignored -> "Queued for next season · " + prior.text().verb();
                    case CouncilFolio.Appointment a -> CouncilFolio.words(a.office().name()) + " · "
                            + (a.next().isPresent() ? prior.text().title() : "Ruler advises");
                };
                current = read(p, s.source);
            }
        }
        begin(p, s.token, s.source, current, t, i, result);
    }

    static boolean permits(Entry prior, int season, CouncilFolio current, Tab tab, boolean sameHand) {
        if (prior.action() == null || !current.rows(tab).contains(prior)) return false;
        if (prior.action() instanceof Reserve) return true;
        return current.season == season && (!(prior.action() instanceof Present) || sameHand);
    }

    static boolean sign(ServerPlayer p, Entry prior) {
        return switch (prior.action()) {
            case Reserve r -> CouncilTowns.enact(p, r);
            case CouncilFolio.Appointment a -> RealmOrders.appoint(p, a);
            case Present g -> RealmOrders.gift(p, g);
            case Decree d -> RealmOrders.submit(p, d.order(), prior.text().verb() + " · " + prior.text().title());
        };
    }
}

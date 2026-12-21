package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.Gift;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.roads.RealmEnvoys;
import com.cybersicilian.exile_legends.roads.RoadGoods;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Realm orders from play (#2310, docs/plans/ck3-layer.md C2): players issue {@link PlayerOrder}s
 * ({@code DECLARE}, {@code FABRICATE}, {@code SCHEME}, {@code STEAL}, {@code MARRY}, {@code ACCEPT},
 * {@code GRANT}/{@code REFUSE}, {@code HOLD_PEACE}, {@code SWEAR}, {@code ABDUCT}, {@code EXPOSE})
 * diegetically from their seat's map table (sneak-right-clicking a Cartography Table opens a Council Map Folio
 * with clickable orders) or by answering signed realm letters ({@link RealmLetters}). Orders are queued locally
 * for {@code WorldView.orders} and sent to Core's sim outbox via {@code ExileServices.sim().deed(...)}.
 */
public final class RealmOrders {
    public static final String COMMAND = "exile_realm_order";

    private static final Map<HouseId, List<PlayerOrder>> LOCAL = new ConcurrentHashMap<>();

    /** The word after the order command that sends a gift (#1918): not an order, coin given now. */
    static final String GIFT = "gift";
    /** Copper in one gift from the Folio: ten topaz. Gifts to one realm in a season add up. */
    static final long GIFT_COPPER = 1000;

    private RealmOrders() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> registerCommand(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(RealmOrders::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> LOCAL.clear());
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(COMMAND)
                .then(Commands.argument("kind", StringArgumentType.word())
                        .then(Commands.argument("target", IntegerArgumentType.integer(0))
                                .executes(ctx -> {
                                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                                    String raw = StringArgumentType.getString(ctx, "kind");
                                    int target = IntegerArgumentType.getInteger(ctx, "target");
                                    if (raw.equalsIgnoreCase(GIFT)) return gift(player, target) ? 1 : 0;
                                    PlayerOrder.Kind kind;
                                    try {
                                        kind = PlayerOrder.Kind.valueOf(raw.toUpperCase(Locale.ROOT));
                                    } catch (IllegalArgumentException ex) {
                                        Cue.no(player, Why.CHOOSE);
                                        return 0;
                                    }
                                    return submit(player, kind, target).isPresent() ? 1 : 0;
                                }))));
    }

    /** Sneak-right-clicking a Cartography Table opens the house's Council Map Folio of legal realm orders. */
    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isShiftKeyDown()) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(Blocks.CARTOGRAPHY_TABLE)) return;
        if (openMapTable(player)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /** Resolves {@code player}'s seated house id from the current realm records, or empty if unseated. */
    public static Optional<HouseId> playerHouse(ServerPlayer player) {
        Optional<RealmState> optState = ExileServices.sim().records();
        if (optState.isEmpty()) return Optional.empty();
        RealmState state = optState.get();
        String me = Characters.id(player).toString();
        for (Seat s : state.seats()) {
            if (!s.character().equals(me)) continue;
            for (Person p : state.people()) {
                if (p.id().equals(s.person()) && p.alive()) return Optional.of(p.house());
            }
        }
        return Optional.empty();
    }

    /**
     * Submits a {@link PlayerOrder} for {@code player}'s seated house: records it locally for {@code WorldView.orders}
     * and sends it as an idempotent deed to {@code ExileServices.sim().deed(...)}.
     */
    public static Optional<PlayerOrder> submit(ServerPlayer player, PlayerOrder.Kind kind, int target) {
        Optional<HouseId> optHouse = playerHouse(player);
        if (optHouse.isEmpty()) {
            Cue.no(player, Why.MISSING);
            return Optional.empty();
        }
        HouseId house = optHouse.get();
        int turn = ExileServices.sim().turn();
        PlayerOrder order = new PlayerOrder(house, kind, target);
        String deedId = "order:" + turn + ":" + house.v() + ":" + kind.name().toLowerCase(Locale.ROOT) + ":" + target;
        ExileServices.sim().deed(deedId, order);
        LOCAL.computeIfAbsent(house, k -> new CopyOnWriteArrayList<>()).add(order);
        RealmTrade.ordersChanged();
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.9F, 0.85F);
        Cue.done(player.serverLevel(), player.blockPosition());
        return Optional.of(order);
    }

    /** Locally queued orders for {@code house} this season. */
    /**
     * Gives the realm whose top holding is {@code realm} a gift (#1918, #3456): the stack of trade goods in the
     * player's hand at its worth, else a purse of {@link #GIFT_COPPER} from their own coin. It leaves the player now
     * and sets out with an envoy from their court ({@link RealmEnvoys#send}); the realm reads the gift the season
     * after it comes in, and one its seat notices leaves goodwill between the two houses. A gift lost on the road is
     * lost. Where no envoy can walk it is handed over at once, as before. Refused, with nothing taken, when the
     * player has no house, the realm is their own or unheld, or there are no goods in hand and the purse is short.
     */
    public static boolean gift(ServerPlayer player, int realm) {
        Optional<HouseId> mine = playerHouse(player);
        Optional<HouseId> theirs = ExileServices.sim().records().flatMap(st -> holderHouse(st, realm));
        if (mine.isEmpty() || theirs.isEmpty() || mine.get().equals(theirs.get())) {
            Cue.no(player, Why.MISSING);
            return false;
        }
        // Goods in hand are the gift, at their worth (#3456); else a purse of coin.
        ItemStack held = player.getMainHandItem();
        Optional<String> good = held.isEmpty() ? Optional.empty() : RoadGoods.INSTANCE.commodity(held.getItem());
        Map<String, Integer> goods = good.map(g -> Map.of(g, held.getCount())).orElse(Map.of());
        long copper = goods.isEmpty() ? GIFT_COPPER : 0;
        if (goods.isEmpty()) {
            if (!Purse.pay(player, GIFT_COPPER)) {
                Cue.no(player, Why.MISSING);
                return false;
            }
        } else {
            held.setCount(0);
        }
        // An envoy walks it there and the realm hears of it when it comes in; with no envoy to send, it is handed over.
        if (!RealmEnvoys.send(player.server, mine.get(), theirs.get(), copper, goods)) {
            String deedId = "gift:" + ExileServices.sim().turn() + ":" + mine.get().v() + ":" + theirs.get().v() + ":"
                    + player.serverLevel().getGameTime();
            ExileServices.sim().deed(deedId, new Gift(mine.get(), theirs.get(), copper + RealmEnvoys.worth(goods)));
        }
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.9F, 0.85F);
        Cue.done(player.serverLevel(), player.blockPosition());
        return true;
    }

    /** The house that holds the free holding {@code id}, if it is a realm's top holding with a living holder. */
    static Optional<HouseId> holderHouse(RealmState state, int id) {
        for (Holding g : state.holdings()) {
            if (g.id().v() != id || g.liege().isPresent() || g.holder().isEmpty()) continue;
            for (Person p : state.people()) {
                if (p.id().equals(g.holder().get()) && p.alive()) return Optional.of(p.house());
            }
        }
        return Optional.empty();
    }

    public static List<PlayerOrder> queued(HouseId house) {
        List<PlayerOrder> list = LOCAL.get(house);
        return list == null ? List.of() : List.copyOf(list);
    }

    /** All locally queued orders across all player houses for {@code WorldView.orders}. */
    public static List<PlayerOrder> allQueued() {
        List<PlayerOrder> out = new ArrayList<>();
        for (List<PlayerOrder> l : LOCAL.values()) out.addAll(l);
        return List.copyOf(out);
    }

    /** Clears locally queued orders once a season has turned. */
    static void clearTurn() {
        LOCAL.clear();
        RealmTrade.ordersChanged();
    }

    /**
     * Hands {@code player} a sealed Council Map Folio ({@link Words#letter}) listing the legal realm orders their
     * house can give right now — pressing claims, forging new claims, exposing signed plots, intrigue, diplomacy,
     * vassal answers, and holding peace.
     */
    public static boolean openMapTable(ServerPlayer player) {
        Optional<RealmState> optState = ExileServices.sim().records();
        Optional<HouseId> optHouse = playerHouse(player);
        if (optState.isEmpty() || optHouse.isEmpty()) {
            Cue.no(player, Why.MISSING);
            return false;
        }
        RealmState state = optState.get();
        HouseId h = optHouse.get();
        Map<PersonId, Person> peopleById = new HashMap<>();
        for (Person p : state.people()) peopleById.put(p.id(), p);
        Map<HoldingId, Holding> holdingsById = new HashMap<>();
        for (Holding g : state.holdings()) holdingsById.put(g.id(), g);
        Map<HouseId, House> housesById = new HashMap<>();
        for (House ho : state.houses()) housesById.put(ho.id(), ho);

        List<Words.Reply> replies = new ArrayList<>();
        Set<HoldingId> claimed = new HashSet<>();

        // 1. Press existing claims (including FORGED claims) -> DECLARE
        for (Claim c : state.claims()) {
            if (!c.house().equals(h)) continue;
            claimed.add(c.on());
            Holding on = holdingsById.get(c.on());
            if (on == null) continue;
            HouseId holderHouse = on.holder().map(peopleById::get).map(Person::house).orElse(null);
            if (h.equals(holderHouse)) continue;
            String label = holdingLabel(on, housesById, peopleById);
            replies.add(reply(Component.translatable("exile_legends.order.declare", label),
                    PlayerOrder.Kind.DECLARE, on.id().v()));
        }

        // 2. Expose signed plots against our house -> EXPOSE
        for (Plot pl : state.plots()) {
            if (pl.against().equals(h) && pl.sign().isPresent() && !pl.struck()) {
                replies.add(reply(Component.translatable("exile_legends.order.expose",
                                Component.translatable("exile_legends.order.sign." + pl.sign().get().name().toLowerCase(Locale.ROOT))),
                        PlayerOrder.Kind.EXPOSE, pl.id().v()));
            }
        }

        // 3. Forge claims on rival baronies not yet claimed -> FABRICATE (up to 3)
        int forgeAdded = 0;
        for (Holding g : state.holdings()) {
            if (forgeAdded >= 3) break;
            if (g.rank() != Rank.BARONY || claimed.contains(g.id())) continue;
            HouseId holderHouse = g.holder().map(peopleById::get).map(Person::house).orElse(null);
            if (holderHouse == null || h.equals(holderHouse)) continue;
            replies.add(reply(Component.translatable("exile_legends.order.fabricate",
                            holdingLabel(g, housesById, peopleById)),
                    PlayerOrder.Kind.FABRICATE, g.id().v()));
            forgeAdded++;
        }

        // 4. Scheme murder against a grudged rival house's ruler -> SCHEME (up to 2)
        int schemesAdded = 0;
        for (Grudge gr : state.grudges()) {
            if (schemesAdded >= 2) break;
            if (!gr.holder().equals(h)) continue;
            Optional<Person> ruler = state.holdings().stream()
                    .flatMap(g -> g.holder().stream())
                    .map(peopleById::get)
                    .filter(p -> p != null && p.alive() && p.house().equals(gr.against()))
                    .findFirst();
            if (ruler.isPresent()) {
                replies.add(reply(Component.translatable("exile_legends.order.scheme", ruler.get().given()),
                        PlayerOrder.Kind.SCHEME, ruler.get().id().v()));
                schemesAdded++;
            }
        }

        // 5. Steal an heirloom made by our house held abroad -> STEAL (up to 2)
        int stealsAdded = 0;
        for (Artifact a : state.artifacts()) {
            if (stealsAdded >= 2) break;
            Person maker = peopleById.get(a.maker());
            if (maker == null || !maker.house().equals(h)) continue;
            if (a.holder().isEmpty() || a.holder().get().equals(h)) continue;
            replies.add(reply(Component.translatable("exile_legends.order.steal",
                            a.form().name().toLowerCase(Locale.ROOT)),
                    PlayerOrder.Kind.STEAL, a.id().v()));
            stealsAdded++;
        }

        // 6. Diplomacy: MARRY an eligible untitled NPC adult / ACCEPT a match for own member
        state.people().stream()
                .filter(p -> p.alive() && p.house().equals(h) && p.spouse().isEmpty())
                .findFirst()
                .ifPresent(m -> replies.add(reply(Component.translatable("exile_legends.order.accept", m.given()),
                        PlayerOrder.Kind.ACCEPT, m.id().v())));
        state.people().stream()
                .filter(p -> p.alive() && !p.house().equals(h) && p.spouse().isEmpty()
                        && state.holdings().stream().noneMatch(g -> g.holder().equals(Optional.of(p.id()))))
                .findFirst()
                .ifPresent(o -> replies.add(reply(Component.translatable("exile_legends.order.marry", o.given()),
                        PlayerOrder.Kind.MARRY, o.id().v())));

        // 6b. Other realms (up to 3): treat for open roads (#1916) -> TREAT; send a gift (#1918)
        int realmsAdded = 0;
        for (Holding g : state.holdings()) {
            if (realmsAdded >= 3) break;
            if (g.liege().isPresent()) continue;
            HouseId holderHouse = g.holder().map(peopleById::get).filter(Person::alive).map(Person::house).orElse(null);
            if (holderHouse == null || h.equals(holderHouse)) continue;
            String label = houseLabel(holderHouse, housesById);
            replies.add(reply(Component.translatable("exile_legends.order.treat", label),
                    PlayerOrder.Kind.TREAT, g.id().v()));
            replies.add(new Words.Reply(Component.translatable("exile_legends.order.gift", label),
                    "/" + COMMAND + " " + GIFT + " " + g.id().v()));
            realmsAdded++;
        }

        // 7. Vassal unrest answers (GRANT / REFUSE) when our house is liege to any holding
        Set<HoldingId> ownHoldings = new HashSet<>();
        for (Holding g : state.holdings()) {
            if (g.holder().map(peopleById::get).map(p -> p.house().equals(h)).orElse(false)) {
                ownHoldings.add(g.id());
            }
        }
        boolean hasVassals = state.holdings().stream()
                .anyMatch(g -> g.liege().map(ownHoldings::contains).orElse(false));
        if (hasVassals) {
            replies.add(reply(Component.translatable("exile_legends.order.grant"), PlayerOrder.Kind.GRANT, 0));
            replies.add(reply(Component.translatable("exile_legends.order.refuse"), PlayerOrder.Kind.REFUSE, 0));
        }

        // 8. Always offer HOLD_PEACE
        replies.add(reply(Component.translatable("exile_legends.order.hold_peace"), PlayerOrder.Kind.HOLD_PEACE, 0));

        String houseName = houseLabel(h, housesById);
        MutableComponent body = Component.translatable("exile_legends.order.table.body",
                houseName, claimed.size(), queued(h).size());
        Words.letter(player,
                Component.translatable("exile_legends.order.table.title", houseName).getString(),
                houseName, body, replies);
        return true;
    }

    static Words.Reply reply(Component line, PlayerOrder.Kind kind, int target) {
        return new Words.Reply(line, "/" + COMMAND + " " + kind.name().toLowerCase(Locale.ROOT) + " " + target);
    }

    static String houseLabel(HouseId id, Map<HouseId, House> houses) {
        House h = houses.get(id);
        return h == null ? "House " + id.v() : h.nameKey().replaceFirst("^house\\.", "");
    }

    static String holdingLabel(Holding g, Map<HouseId, House> houses, Map<PersonId, Person> people) {
        String rank = g.rank().name().toLowerCase(Locale.ROOT);
        String holder = g.holder().map(people::get).map(p -> houseLabel(p.house(), houses)).orElse("");
        return holder.isEmpty() ? rank + " #" + g.id().v() : rank + " of " + holder;
    }
}

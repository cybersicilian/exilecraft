package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.company.Company.Rank;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.Gift;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.sim.SimEvents;
import com.cybersicilian.exile_legends.roads.RealmEnvoys;
import com.cybersicilian.exile_legends.roads.RoadGoods;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** The Survey Desk and signed letters share one server-reviewed path to the seasonal outbox. */
public final class RealmOrders {
    public static final String COMMAND = "exile_realm_order";
    static final long GIFT_COPPER = 1000;
    private static CouncilRegister register = new CouncilRegister();

    private RealmOrders() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> registerCommand(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(RealmOrders::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e)
                -> CouncilDesk.close(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            register = new CouncilRegister();
            CouncilDesk.clear();
        });
        SimEvents.register(new SimEvents.Listener() {
            @Override public void opened(MinecraftServer server, SimService.Opened opened) {
                register = CouncilRegister.open(server, opened.state());
                RealmTrade.ordersChanged();
            }
        });
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(COMMAND)
                .then(Commands.argument("kind", StringArgumentType.word())
                        .then(Commands.argument("target", IntegerArgumentType.integer(0))
                                .executes(ctx -> {
                                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                                    String raw = StringArgumentType.getString(ctx, "kind");
                                    int target = IntegerArgumentType.getInteger(ctx, "target");
                                    return CouncilDesk.letter(player, raw, target) ? 1 : 0;
                                }))));
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()
                || !CouncilDesk.opens(event.getLevel().getBlockState(event.getPos()), event.getHitVec().getDirection())) return;
        if (event.getEntity() instanceof ServerPlayer p) CouncilDesk.open(p, event.getPos());
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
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

    /** A character can change house between two seasons. An old seat cannot sign in the previous house's name. */
    static Optional<HouseId> signingHouse(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) return Optional.empty();
        SimService sim = ExileServices.sim();
        if (sim.status().state() != SimService.State.LIVE) return Optional.empty();
        return playerHouse(p).filter(h -> sim.records().filter(st -> st.turn() == sim.turn() && belongs(p, st, h)).isPresent());
    }

    static boolean belongs(ServerPlayer p, RealmState state, HouseId h) {
        String company = Fellows.house(p).map(c -> c.id().toString()).orElse(RealmCompanies.ALONE + Characters.id(p));
        return state.companies().stream().anyMatch(c -> c.house().equals(h) && company.equals(c.company()));
    }

    /** A lone character leads their own house. Read the current rank even if the last season still names an old leader. */
    static Rank authority(ServerPlayer p) {
        return Fellows.house(p).map(c -> c.member(Characters.id(p)).map(m -> m.rank()).orElse(Rank.MEMBER))
                .orElse(Rank.LEADER);
    }

    static boolean appoint(ServerPlayer player, CouncilFolio.Appointment a) {
        if (signingHouse(player).filter(a.house()::equals).isEmpty() || !authority(player).above(Rank.MEMBER))
            return false;
        var index = RealmTrade.index(player.server);
        if (index.isEmpty() || a.next().isPresent()
                && !CourtAdvice.eligible(index.get(), a.house(), a.next().get())) return false;
        if (!register.appoint(a)) return false;
        seal(player);
        return true;
    }

    /** Called only after a matching current desk proposal has been reviewed. */
    static boolean submit(ServerPlayer player, PlayerOrder order, String title) {
        if (signingHouse(player).filter(order.house()::equals).isEmpty()
                || !CouncilFolio.authorized(authority(player), order.kind())) return false;
        int turn = ExileServices.sim().turn();
        if (!register.add(turn, order, title)) return false;
        String deedId = "order:" + turn + ":" + order.house().v() + ":" + order.kind().name().toLowerCase(Locale.ROOT)
                + ":" + order.target();
        ExileServices.sim().deed(deedId, order);
        RealmTrade.ordersChanged();
        seal(player);
        return true;
    }

    /** The reviewed stack or the player's personal purse, never an implicit fallback or a companion's coin. */
    static boolean gift(ServerPlayer player, CouncilFolio.Present gift) {
        if (signingHouse(player).filter(gift.house()::equals).isEmpty() || gift.house().equals(gift.receiver())
                || ExileServices.sim().records().flatMap(st -> holderHouse(st, gift.holding()))
                .filter(gift.receiver()::equals).isEmpty()) return false;
        ItemStack held = player.getMainHandItem();
        Map<String, Integer> goods = Map.of();
        long copper = 0;
        if (gift.units() > 0) {
            if (held.isEmpty() || held.getCount() != gift.units() || !held.getComponentsPatch().isEmpty()
                    || RoadGoods.INSTANCE.commodity(held.getItem()).filter(gift.commodity()::equals).isEmpty()) return false;
            goods = Map.of(gift.commodity(), gift.units());
            if (RealmEnvoys.worth(goods) != gift.value()) return false;
            held.shrink(gift.units());
        } else {
            copper = GIFT_COPPER;
            if (gift.value() != copper || !Purse.free(player) && Purse.balance(player) < copper
                    || !Purse.take(player, copper)) return false;
        }
        if (!RealmEnvoys.send(player.server, gift.house(), gift.receiver(), copper, goods)) {
            ExileServices.sim().deed("gift:" + UUID.randomUUID(), new Gift(gift.house(), gift.receiver(), gift.value()));
        }
        seal(player);
        return true;
    }

    private static void seal(ServerPlayer player) {
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.9F, 0.85F);
        Cue.done(player.serverLevel(), player.blockPosition());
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

    static CouncilRegister register() { return register; }
    public static List<PlayerOrder> queued(HouseId house) { return register.queued(house); }
    public static List<PlayerOrder> allQueued() { return register.all(); }

    static void season(SimService.Season season) {
        register.resolve(season);
        RealmTrade.ordersChanged();
    }

    static CouncilRegister swapForTest(CouncilRegister next) {
        CouncilRegister old = register;
        register = next;
        RealmTrade.ordersChanged();
        return old;
    }

    static Words.Reply reply(Component line, PlayerOrder.Kind kind, int target) {
        return new Words.Reply(line, command(kind, target));
    }

    static String command(PlayerOrder.Kind kind, int target) {
        return "/" + COMMAND + " " + kind.name().toLowerCase(Locale.ROOT) + " " + target;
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

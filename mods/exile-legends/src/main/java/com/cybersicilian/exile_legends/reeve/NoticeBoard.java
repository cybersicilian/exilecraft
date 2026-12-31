package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile.rules.ask.Spread;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.law.watch.WantedNotices;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.BuildAsks;
import com.cybersicilian.exile_commons.world.ErrandBoard;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownBook;
import com.cybersicilian.exile_commons.world.TownWaste;
import com.cybersicilian.exile_commons.law.fence.FenceJob;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.QuestPins;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.story.Undertakings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/**
 * What is pinned on a town's notice board, and what using a sheet does (Ian, 2026-12-16: "wanted posters and other
 * posters ... that describe wants and needs", "look more like a board than the crafting menu"). Every sheet comes from
 * the town's real state: relief, the reeve's asks, outlaws, raid leaders at large ({@link LairAsks}), bounties
 * ({@link Bounties}) and great hunts ({@link GreatHunts}), townsfolk's own notes ({@link ErrandBoard}, #2279), what the
 * builders wait on ({@link BuildAsks}), undertakings, and the town's news ({@link TownNotices}). They are dealt round
 * the sorts in turn ({@link Spread}), so the first page shows some of each. Use a sheet to take it on (the quest tracker
 * follows it); use it again with the goods on you to hand them in.
 */
public final class NoticeBoard {
    /** How near the board's foot a pick must come from. */
    private static final double REACH = 9;

    public static final String REGISTER = "town_register";

    private NoticeBoard() {}

    /** What using a sheet does now, as its last line says it. */
    static Component hint(boolean taken, boolean ready) {
        return Component.translatable("exile_legends.poster.hint." + (ready ? "hand_in" : taken ? "taken" : "take"));
    }

    /** A sheet used on the board at {@code m.pos()}: taken on, or handed in; the board is pinned afresh either way. */
    public static void pick(ServerPlayer player, NoticePayloads.Pick m) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = m.pos();
        if (!level.isLoaded(pos) || player.distanceToSqr(Vec3.atCenterOf(pos)) > REACH * REACH
                || !(level.getBlockEntity(pos) instanceof NoticeBoardBlockEntity board)) return;
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty()) {
            Cue.no(player, pos, Why.PLACE);
            return;
        }
        if (REGISTER.equals(m.id())) {
            if (!TownBook.open(player, town.get(), TownBook.Tab.TOWN)) Cue.no(player, pos, Why.MISSING);
            return;
        }
        use(level, pos, player, town.get(), m.id(), m.deliver());
        board.show(player);
    }

    private static void use(ServerLevel level, BlockPos pos, ServerPlayer player, SettlementData.Town town, String id, boolean deliver) {
        if (id.isEmpty()) {   // the board itself, goods in hand: they go toward the first ask they count for
            ItemStack held = player.getMainHandItem();
            if (!held.isEmpty() && !ReeveHooks.deliver(level, pos, player, held)) Cue.no(player, pos, Why.MISSING);
        } else if (id.startsWith(Bounties.PREFIX)) {
            Bounties.pick(level, pos, player, town, id, deliver);
        } else if (id.startsWith(GreatHunts.PREFIX)) {   // its quarry is found a place and spawned fresh (#1472)
            if(ReeveRules.hasReeve(town.settlement)) GreatHunts.pick(level, pos, player, town, id);
        } else if (id.startsWith(LairAsks.PREFIX)) {
            LairAsks.pick(level, pos, player, town, id, false);
        } else if (id.equals(FenceJob.ID)) {
            if (!deliver) return;
            if (FenceJob.take(player,town.settlement.id)) Cue.took(level,pos);
            else Cue.no(player,pos,Why.MISSING);
        } else if (id.equals(TownWaste.HAUL)) {
            if (!deliver) return;
            if (TownWaste.take(player, town)) Cue.took(level, pos);
            else Cue.no(player,pos,Why.MISSING);
        } else if (id.startsWith(ErrandBoard.PREFIX)) {   // promised here, handed in to the giver, who pays
            if (!deliver && ErrandBoard.shipment(id)) return; // a review never withdraws the cargo
            if (ErrandBoard.take(player, town, id)) Cue.took(level, pos);
            else Cue.no(player, pos, Why.MISSING);
        } else if (id.startsWith(BuildAsks.PREFIX)) {   // construction goods stay with the builders
            if (!deliver) return; // A crouched read only refreshes the board through pick().
            if (BuildAsks.deliver(player, town, id, deliver)) Cue.took(level, pos);
            else Cue.no(player, pos, Why.MISSING);
        } else if (id.startsWith(Undertakings.BOARD)) {   // an undertaking taken up (#1660)
            if (Undertakings.pick(player, id)) Cue.took(level, pos);
            else Cue.no(player, pos, Why.EMPTY);
        } else {
            ask(level, pos, player, town, id, deliver);
        }
    }

    private static void ask(ServerLevel level, BlockPos pos, ServerPlayer player, SettlementData.Town town, String id, boolean deliver) {
        ReeveData data = ReeveData.get(level.getServer());
        Ask ask = data.open(town.settlement.id).stream().filter(a -> a.id.equals(id)).findFirst().orElse(null);
        if (ask == null) return;
        if (deliver) {
            if (!handIn(level, pos, player, town, ask)) Cue.no(player, pos, Why.MISSING);
        } else if (ask.takers.add(Characters.id(player))) {
            data.setDirty();
            Cue.took(level, pos);
        }
    }

    /** Everything {@code player} carries toward {@code ask}, stack by stack until it is met; false when none went in. */
    private static boolean handIn(ServerLevel level, BlockPos pos, Player player, SettlementData.Town town, Ask ask) {
        Inventory inv = player.getInventory();
        boolean any = false;
        for (int i = 0; i < inv.getContainerSize() && !ask.met(); i++) {
            any |= ReeveHooks.hand(level, pos, player, town, ask, inv.getItem(i));
        }
        return any;
    }

    /** Every sheet pinned up for {@code player}: those they took on first, then the sorts dealt round in turn. */
    static List<Poster> posters(ServerLevel level, SettlementData.Town town, ServerPlayer player) {
        MinecraftServer server = level.getServer();
        Settlement s = town.settlement;
        long today = Towns.day(server);
        long shift = WorldCalendar.today(server) - today;
        List<Poster> all = new ArrayList<>();
        asks(server, s, player, today, shift, all);
        wanted(level, s, all);
        all.addAll(LairAsks.posters(level, town, player));   // raid leaders at large (#2939); none without a reeve
        if (ReeveRules.hasReeve(s)) {
            all.addAll(Bounties.posters(level, s, player, today, shift));
            all.addAll(GreatHunts.posters(level, town, player));   // one per monster, by act (#1472)
        }
        if (FenceJob.posted(player,s.id)) {
            boolean taken = FenceJob.taken(player);
            all.add(new Poster(FenceJob.ID,Poster.Kind.ERRAND,Component.literal("A Fence’s Job"),
                    Component.literal("Sell marked goods or contraband to this town’s fence for four extra garnet beads."),
                    Component.literal(s.name),Component.literal(taken ? "Visit the Fence" : "Take Job"),
                    new ItemStack(net.minecraft.world.item.Items.TRIPWIRE_HOOK),ItemStack.EMPTY,
                    "",1,FenceJob.BONUS,1,taken,false));
        }
        var load=TownWaste.request(player,town);
        if (load!=null) {
            var icon=new ItemStack(com.cybersicilian.exile_core.garbage.GarbageRegistry.GARBAGE_ITEM.get());
            boolean ready=load.remaining()==0;
            String text=ready ? "Return here to collect your pay." : "Bury "+load.remaining()+" garbage in a landfill by hand, then return here.";
            String action=ready ? "Collect Payment" : load.taken() ? "Haul in Progress" : "Pick Up Garbage";
            all.add(new Poster(TownWaste.HAUL,Poster.Kind.ERRAND,Component.literal("Garbage Haul"),
                    Component.literal(text),Component.literal(s.name),Component.literal(action),icon,ItemStack.EMPTY,
                    "",load.remaining(),load.price(),1,load.taken(),ready));
        }
        for (ErrandBoard.Posting p : ErrandBoard.postings(player, town)) all.add(errand(p));
        List<BuildAsks.Posting> orders = BuildAsks.postings(player, town);
        for (BuildAsks.Posting p : orders) all.add(build(town, p));
        for (Undertakings.Card c : Undertakings.cards(player, town.center)) {   // what the town has word of (#1660)
            all.add(new Poster(c.id(), Poster.Kind.TALE, c.title(), c.hook(), Component.empty(), hint(false, false), c.icon(),
                    ItemStack.EMPTY, "", 0, 0, 0, false, false));
        }
        all.addAll(TownNotices.of(server, town));
        all.sort(Comparator.comparing(Poster::kind));   // stable: each sort keeps its own order
        List<Poster> out = new ArrayList<>(all.stream().filter(p -> p.taken() || FenceJob.ID.equals(p.id()) || TownWaste.HAUL.equals(p.id())).toList());
        all.removeIf(p -> p.taken() || FenceJob.ID.equals(p.id()) || TownWaste.HAUL.equals(p.id()));
        out.addAll(Spread.of(all, Poster::kind, NoticePayloads.MOST, Math.max(0, NoticePayloads.MOST - out.size())));
        // Crouching remains a free review on the rack and the wall.
        for (BuildAsks.Posting p : orders) {
            int n = p.smallerHandIn();
            if (n == 0) continue;
            for (int i = 0; i < out.size(); i++) {
                if (!out.get(i).id().equals(p.id())) continue;
                long pay = p.lot().payment(n);
                Component what = p.icon().getHoverName();
                insertOption(out, i, new Poster(p.smallerId(), Poster.Kind.BUILD,
                        Component.translatable("exile_legends.poster.half", what),
                        Component.translatable("exile_legends.poster.keep", town.settlement.name, n, what, p.onHand() - n),
                        Component.empty(), Component.translatable("exile_legends.poster.hint.sell_load", n, Coins.format(pay)),
                        p.icon(), ItemStack.EMPTY, "", n, pay, 0, false, true));
                break;
            }
        }
        return out;
    }

    /** Keep the full price, every claimed job and the other original orders.
     * Give up the last optional notice if the board is already full. */
    static void insertOption(List<Poster> visible, int order, Poster option) {
        if (visible.size() > NoticePayloads.MOST) return;
        if (visible.size() == NoticePayloads.MOST) {
            int drop = visible.size() - 1;
            while (drop >= 0 && (visible.get(drop).taken() || visible.get(drop).kind() == Poster.Kind.BUILD
                    || FenceJob.ID.equals(visible.get(drop).id()) || TownWaste.HAUL.equals(visible.get(drop).id()))) drop--;
            if (drop < 0) return;
            visible.remove(drop);
            if (drop < order) order--;
        }
        visible.add(order + 1, option);
    }

    /** Relief, then the reeve's asks while the town has one: what it is short of, how many, and by when. */
    private static void asks(MinecraftServer server, Settlement s, ServerPlayer player, long today, long shift, List<Poster> out) {
        ReeveData data = ReeveData.get(server);
        List<Ask> asks = new ArrayList<>(data.relief(s.id));
        if (ReeveRules.hasReeve(s)) asks.addAll(data.ordinary(s.id));
        UUID me = Characters.id(player), reeve = data.reeve(s.id);
        Component by = reeve == null ? Component.empty() : Component.literal(FolkData.get(server).name(reeve));
        for (Ask a : asks) {
            boolean taken = a.takers.contains(me), ready = carried(player, a) > 0;
            Component goods = Component.translatableWithFallback("commodity.exile_legends." + a.commodity, a.commodity.replace('_', ' '));
            out.add(new Poster(a.id, a.isRelief() ? Poster.Kind.RELIEF : Poster.Kind.NEED, goods,
                    Component.translatable("exile_legends.poster.need", s.name, ReeveHooks.line(a, today, shift)), by, hint(taken, ready),
                    icon(a.commodity), ItemStack.EMPTY, "", a.remaining(), 0, 0, taken, ready));
        }
    }

    /** The watch's posters: whoever is wanted here, their face and the price on it. Read, not taken. */
    private static void wanted(ServerLevel level, Settlement s, List<Poster> out) {
        for (WantedNotices.Posted w : WantedNotices.posted(level, s.id)) {
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, new ResolvableProfile(w.player().getGameProfile()));
            out.add(new Poster("", Poster.Kind.WANTED, Component.literal(w.name()), w.line(), Component.empty(), Component.empty(),
                    ItemStack.EMPTY, head, "", 0, w.bounty(), 0, false, false));
        }
    }

    /** A townsperson's note: goods on a slip, a pest on a poster with its portrait. Handed in to whoever wrote it. */
    private static Poster errand(ErrandBoard.Posting p) {
        Component hint = p.taken() ? Component.translatable("exile_commons.errand.board_taken", p.giver()) : hint(false, false);
        if (p.errand().to() != null) hint = Component.translatableWithFallback(
                "exile_legends.poster.hint.shipment", "Use to collect cargo. Crouch to review.");
        return new Poster(p.id(), p.fight() ? Poster.Kind.HUNT : Poster.Kind.ERRAND, p.wanted(), p.words(),
                p.giver(), hint, p.icon().copyWithCount(1), p.face(), ErrandBoard.quarry(p.errand()), p.errand().ask().remaining(),
                p.errand().pay(), p.errand().stars(), p.taken(), p.ready(), p.tally());
    }

    private static Poster build(SettlementData.Town town, BuildAsks.Posting p) {
        Component what = p.icon().getHoverName();
        Component action = p.ready()
                ? Component.translatable("exile_legends.poster.hint.sell_load", p.handIn(), Coins.format(p.lot().payment(p.handIn())))
                : Component.translatable("exile_legends.poster.hint." + (p.onHand() == 0 ? "bring_plain" : "no_trade"));
        return new Poster(p.id(), Poster.Kind.BUILD, what,
                Component.translatable("exile_legends.poster.build", town.settlement.name, p.remaining(), what,
                        Coins.format(p.each())), Component.empty(), action, p.icon(), ItemStack.EMPTY,
                "", p.remaining(), p.lot().payment(p.remaining()), 0, false, p.ready());
    }

    static Asks.Held handIn(Asks.Held row, Optional<SettlementData.Town> town) {
        if (!row.ready() || town.isEmpty()) return row;
        var t = town.get();
        return row.at(t.dimension, t.center.getX(), t.center.getZ(),
                row.giver().copy().append(" · ").append(row.where()), QuestPins.Rank.RETURN);
    }

    /** The asks {@code player} took on at a board and that still stand, for the quest tracker (#2683), bounties last. */
    static List<Asks.Held> held(ServerPlayer player) {
        MinecraftServer server = player.server;
        UUID me = Characters.id(player);
        ReeveData data = ReeveData.get(server);
        List<Asks.Held> out = new ArrayList<>();
        for (Ask a : data.asks()) {
            if (a.met() || !a.takers.contains(me)) continue;
            UUID reeve = data.reeve(a.town);
            Component giver = reeve == null ? Component.translatable("block.exile_legends.notice_board")
                    : Component.literal(FolkData.get(server).name(reeve));
            var town = SettlementData.get(server).town(a.town);
            String where = town.map(t -> t.settlement.name).orElse(null);
            ItemStack icon = icon(a.commodity).copyWithCount(Math.max(1, Math.min(99, a.remaining())));
            out.add(handIn(new Asks.Held(a.asAsk(reeve), giver, where == null ? Component.empty() : Component.literal(where),
                    icon, carried(player, a) >= a.remaining()), town));
        }
        out.addAll(Bounties.held(player));
        out.addAll(GreatHunts.held(player));
        out.addAll(LairAsks.held(player));
        return out;
    }

    /** The goods an ask wants, as a picture: the first item that counts toward it. */
    static ItemStack icon(String commodity) {
        return ReeveHooks.picture(commodity).orElseGet(() -> new ItemStack(Items.PAPER));
    }

    /** How many of an ask's goods {@code player} carries. */
    static int carried(Player player, Ask a) {
        Inventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (ReeveHooks.counts(st, a.commodity)) n += st.getCount();
        }
        return n;
    }
}

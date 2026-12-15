package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.law.watch.WantedNotices;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.BuildAsks;
import com.cybersicilian.exile_commons.world.ErrandBoard;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.reeve.NoticePayloads.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The notice board as a world board (#2146, the third after the card rack and the tally): using it stands the town's
 * asks up on it as cards, relief first, then the reeve's, then townsfolk's own errands ({@link ErrandBoard}, #2279), then
 * the goods the town's builders wait on ({@link BuildAsks}; sneak-pick to hand them in, paid from the treasury), then
 * the reeve's bounties ({@link Bounties}), the great hunts ({@link GreatHunts}) and the camps of raid leaders who got away ({@link LairAsks}), then the
 * watch's wanted notices. Each card is the goods'
 * picture and how many are still wanted, lit while you carry some. Pick a card to take the ask on (the quest tracker
 * follows it); sneak-pick to hand in what you carry for it. Everyone within the board relay's reach sees it.
 */
public final class NoticeBoard {
    /** How near the board a pick must come from. */
    private static final double REACH = 8;

    private NoticeBoard() {}

    /** Using the board: its cards for {@code player}, or a refusal when it stands outside a town or is bare. */
    public static void open(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty()) {
            Cue.no(player, pos, Why.PLACE);
            return;
        }
        List<Row> rows = rows(level, town.get(), player);
        if (rows.isEmpty()) Cue.no(player, pos, Why.EMPTY);
        else ToClient.send(player, new NoticePayloads.View(pos, rows));
    }

    /** A card picked on the board at {@code m.pos()}: taken on, or handed in; the board is rewritten either way. */
    public static void pick(ServerPlayer player, NoticePayloads.Pick m) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = m.pos();
        if (!level.getBlockState(pos).is(ReeveInit.NOTICE_BOARD.get())
                || player.distanceToSqr(Vec3.atCenterOf(pos)) > REACH * REACH) return;
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty()) return;
        if (m.id().startsWith(Bounties.PREFIX)) {
            Bounties.pick(level, pos, player, town.get(), m.id(), m.deliver());
            ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
            return;
        }
        if (m.id().startsWith(GreatHunts.PREFIX)) {   // a great hunt: its quarry is found a place and spawned fresh (#1472)
            if (m.deliver()) Cue.no(player, pos, Why.MISSING);
            else GreatHunts.pick(level, pos, player, town.get(), m.id());
            ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
            return;
        }
        if (m.id().startsWith(ErrandBoard.PREFIX)) {   // promised here, handed in to the giver, who pays
            if (ErrandBoard.take(player, town.get(), m.id())) Cue.took(level, pos);
            else Cue.no(player, pos, Why.EMPTY);
            ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
            return;
        }
        if (m.id().startsWith(BuildAsks.PREFIX)) {   // building goods: handed straight into the town's stores, paid for
            if (BuildAsks.deliver(player, town.get(), m.id())) Cue.took(level, pos);
            else Cue.no(player, pos, Why.MISSING);
            ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
            return;
        }
        if (m.id().startsWith(com.cybersicilian.exile_legends.story.Undertakings.BOARD)) {   // an undertaking taken up (#1660)
            if (com.cybersicilian.exile_legends.story.Undertakings.pick(player, m.id())) Cue.took(level, pos);
            else Cue.no(player, pos, Why.EMPTY);
            ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
            return;
        }
        if (m.id().startsWith(LairAsks.PREFIX)) {
            LairAsks.pick(level, pos, player, town.get(), m.id(), m.deliver());
            ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
            return;
        }
        ReeveData data = ReeveData.get(level.getServer());
        Ask ask = data.open(town.get().settlement.id).stream().filter(a -> a.id.equals(m.id())).findFirst().orElse(null);
        if (ask != null && m.deliver()) {
            if (!handIn(level, pos, player, town.get(), ask)) Cue.no(player, pos, Why.MISSING);
        } else if (ask != null && ask.takers.add(Characters.id(player))) {
            data.setDirty();
            Cue.took(level, pos);
        }
        ToClient.send(player, new NoticePayloads.View(pos, rows(level, town.get(), player)));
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

    /** The board's cards for {@code player}: relief, the reeve's asks and bounties (while the town has one), then wanted notices. */
    static List<Row> rows(ServerLevel level, SettlementData.Town town, ServerPlayer player) {
        MinecraftServer server = level.getServer();
        Settlement s = town.settlement;
        ReeveData data = ReeveData.get(server);
        long today = Towns.day(server);
        long shift = WorldCalendar.today(server) - today;
        UUID me = Characters.id(player);
        List<Ask> asks = new ArrayList<>(data.relief(s.id));
        if (ReeveRules.hasReeve(s)) asks.addAll(data.ordinary(s.id));
        List<Row> rows = new ArrayList<>();
        for (Ask a : asks) {
            MutableComponent line = ReeveHooks.line(a, today, shift);
            if (a.takers.contains(me)) line.append(Component.translatable("exile_legends.notice.taken"));
            rows.add(new Row(a.id, icon(a.commodity), a.remaining(), carried(player, a) > 0, line));
        }
        for (ErrandBoard.Posting p : ErrandBoard.postings(player, town)) {
            rows.add(new Row(p.id(), p.icon(), p.remaining(), p.ready(), p.line()));
        }
        for (BuildAsks.Posting p : BuildAsks.postings(player, town)) {   // what the town's builders wait on
            rows.add(new Row(p.id(), p.icon(), p.remaining(), p.ready(), p.line()));
        }
        if (ReeveRules.hasReeve(s)) rows.addAll(Bounties.rows(level, s, player, today, shift));
        if (ReeveRules.hasReeve(s)) rows.addAll(GreatHunts.rows(level, player));   // one per monster, by act (#1472)
        // the undertakings the town has word of (#1660): a card each, taken up by picking it
        for (com.cybersicilian.exile_legends.story.Undertakings.Card c
                : com.cybersicilian.exile_legends.story.Undertakings.cards(player, town.center)) {
            rows.add(new Row(c.id(), c.icon(), 0, false, c.line()));
        }
        rows.addAll(LairAsks.rows(level, town, player));   // escaped raid leaders' camps (#2939); empty without a reeve
        List<Component> wanted = WantedNotices.lines(level, s.id);
        for (Component w : wanted.subList(Math.min(1, wanted.size()), wanted.size())) {   // the first is their heading
            rows.add(new Row("", new ItemStack(Items.PAPER), 0, true, w));
        }
        return rows;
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
            String where = SettlementData.get(server).town(a.town).map(t -> t.settlement.name).orElse(null);
            ItemStack icon = icon(a.commodity).copyWithCount(Math.max(1, Math.min(99, a.remaining())));
            out.add(new Asks.Held(a.asAsk(reeve), giver, where == null ? Component.empty() : Component.literal(where), icon,
                    carried(player, a) >= a.remaining()));
        }
        out.addAll(Bounties.held(player));
        out.addAll(GreatHunts.held(player));
        out.addAll(LairAsks.held(player));
        return out;
    }

    /** The goods an ask wants, as a picture: the first item that counts toward it. */
    static ItemStack icon(String commodity) {
        return BuiltInRegistries.ITEM.getTag(ReeveHooks.tag(commodity)).flatMap(set -> set.stream().findFirst())
                .map(ItemStack::new).orElseGet(() -> new ItemStack(Items.PAPER));
    }

    /** How many of an ask's goods {@code player} carries. */
    static int carried(Player player, Ask a) {
        Inventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(ReeveHooks.tag(a.commodity))) n += st.getCount();
        }
        return n;
    }
}

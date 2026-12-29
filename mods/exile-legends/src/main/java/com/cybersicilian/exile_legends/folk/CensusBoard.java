package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.look.FolkFace;
import com.cybersicilian.exile_commons.town.GrowthReport;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.TownBook;
import com.cybersicilian.exile_commons.world.TownRoll;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_legends.dead.DeadData;
import com.cybersicilian.exile_legends.dead.Departed;
import com.cybersicilian.exile_legends.reeve.NoticePayloads;
import com.cybersicilian.exile_legends.reeve.NoticePayloads.Row;
import com.cybersicilian.exile_legends.reeve.ReeveData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The census board as a world board (#2146, the fourth after the card rack, the tally and the notice board): using it
 * stands the town up on it as cards. Each resident is their own face ({@link FolkFace}, drawn from the look kit), and
 * pointing at one writes their line on the board: name, work and what is on their mind. Before them stand the holdings
 * the town lies in (#1420: its barony, the titles it is sworn to, the baronies sworn to it). After the residents the letters left by
 * those who went, the dead in shade (a skull, a zombie's head for the risen), and who waits to move in, lit when they
 * would come now; Gossip's Busybody (#1904) also reads each resident's ties and what they hope for (#1899). Read only: a pick does nothing.
 * Everyone near sees it. The cards go as the notice board's
 * ({@link NoticePayloads.View}), where a card with no ask id is read, never taken.
 */
public final class CensusBoard {
    private CensusBoard() {}

    /** Using the board: the town's cards for {@code player}, or a refusal when it stands outside a town. */
    public static void open(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty()) {
            Cue.no(player, pos, Why.PLACE);
            return;
        }
        if (player.isShiftKeyDown() && TownBook.open(player, town.get(), TownBook.Tab.TOWN)) return;
        List<Row> rows = rows(level, town.get(), Gossip.busybody(player));
        if (rows.isEmpty()) Cue.no(player, pos, Why.EMPTY);
        else ToClient.send(player, new NoticePayloads.View(pos, rows));
    }

    /**
     * The board's cards: residents, letters, the dead, then who waits ({@link NoticePayloads#MOST} at most go). A
     * Busybody ({@link Gossip#busybody}) also reads who each resident is tied to.
     */
    static List<Row> rows(ServerLevel level, SettlementData.Town town, boolean busybody) {
        MinecraftServer server = level.getServer();
        Settlement s = town.settlement;
        long day = Towns.day(server);
        UUID reeve = ReeveData.get(server).reeve(s.id);
        // Put capacity and the boundary before portraits. The unabridged roll is in the book, even past MOST.
        List<Row> rows = new ArrayList<>();
        GrowthReport report = GrowthReport.of(s, DailyTick.goods);
        rows.add(new Row("", new ItemStack(Items.RED_BED), report.openings(), report.openings() > 0, TownRoll.capacity(report)));
        rows.add(new Row("", new ItemStack(Items.MAP), 0, true, TownRoll.boundary(town, report)));
        rows.addAll(com.cybersicilian.exile_legends.realm.RealmHoldings.rows(server, s.id));
        FolkData data = FolkData.get(server);
        for (Townsperson p : s.people) {
            MutableComponent line = FolkHooks.resident(server, s, p, reeve, day, false);
            Folk f = data.folk.get(p.id);
            if (busybody && f != null) {
                Gossip.ties(data, f).ifPresent(line::append);
                hope(f).ifPresent(line::append);
            }
            rows.add(new Row("", FolkFace.of(level, town, p).stack(), 0, true, line));
        }
        for (Breaks.Letter l : FolkData.get(server).letters) {
            if (l.town().equals(s.id) && l.posted(day)) rows.add(new Row("", new ItemStack(Items.PAPER), 0, true, FolkHooks.letter(l, false)));
        }
        for (Departed d : DeadData.get(server).ofTown(s.id)) {
            Component line = FolkHooks.departed(d, day, false);
            if (line != null) rows.add(new Row("", new ItemStack(d.risen ? Items.ZOMBIE_HEAD : Items.SKELETON_SKULL), 0, false, line));
        }
        rows.addAll(CensusWaiting.rows(level, town));
        return rows;
    }

    /**
     * What a Busybody reads of someone's hope (#1899), after their ties; empty between hopes. Here rather than in
     * WantHooks, which plain JUnit loads and so must name no Minecraft type.
     */
    static Optional<Component> hope(Folk f) {
        if (f.want == null) return Optional.empty();
        return Optional.of(Component.literal("; ")
                .append(Component.translatable("exile_legends.want." + f.want.kind().id(), f.want.detail())));
    }
}

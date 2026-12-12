package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Townsfolk's errands pinned on their town's notice board (#2279): each grown townsperson at home who has an errand for
 * the player posts it, with their name, its stars and what it asks, in the form's own words. Picking a card promises
 * it, as taking it in talk does (a carry's goods are handed over then); it is handed in to the giver, who pays from
 * their own purse. The board (Exile Legends' {@code NoticeBoard}) reads it through here, so the errands stay Commons'.
 */
public final class ErrandBoard {
    /** The id prefix of an errand's card on the board. */
    public static final String PREFIX = "errand|";
    /** The most errand cards one board shows, so the reeve's asks and bounties keep their room. */
    public static final int MOST = 12;

    private ErrandBoard() {
    }

    /** One errand's card: its id, the thing wanted, how many are still wanted, whether the player can meet it, its line. */
    public record Posting(String id, ItemStack icon, int remaining, boolean ready, MutableComponent line) {
    }

    /** The errands {@code town}'s folk post for {@code player}, at most {@link #MOST}. */
    public static List<Posting> postings(ServerPlayer player, SettlementData.Town town) {
        Errands book = Errands.get(player.server);
        UUID who = Characters.id(player);
        List<Posting> out = new ArrayList<>();
        for (Found f : found(player, town)) {
            if (out.size() >= MOST) break;
            Errand x = f.errand();
            MutableComponent line = Component.translatable("exile_commons.errand.board_line", f.name(),
                    TownErrands.stars(x.stars()), TownTongues.dressBoard(player, town, TownErrands.describe(player, x)));
            if (book.promised(who, x.ask().id())) {
                line.append(" ").append(Component.translatable("exile_commons.errand.board_taken", f.name()));
            }
            out.add(new Posting(PREFIX + x.ask().id(), TownErrands.icon(x.ask()), x.ask().remaining(),
                    TownErrands.ready(player, x.ask()), line));
        }
        return out;
    }

    /** A card picked: the player promises its errand (a lapse now costs regard). False when it no longer stands. */
    public static boolean take(ServerPlayer player, SettlementData.Town town, String cardId) {
        if (!cardId.startsWith(PREFIX)) return false;
        String askId = cardId.substring(PREFIX.length());
        Errands book = Errands.get(player.server);
        UUID who = Characters.id(player);
        for (Found f : found(player, town)) {
            Errand x = f.errand();
            if (!x.ask().id().equals(askId)) continue;
            if (book.promised(who, askId)) return false;
            book.promise(who, x, f.name().getString());
            if (x.to() != null) TownCarries.handOver(player, town, x);
            return true;
        }
        return false;
    }

    /** A giver's errand and their name as the player would know them. */
    private record Found(Errand errand, Component name) {
    }

    /** Every grown townsperson at home with an errand for {@code player}, in the town's own order. */
    private static List<Found> found(ServerPlayer player, SettlementData.Town town) {
        Settlement s = town.settlement;
        List<Found> out = new ArrayList<>();
        for (Townsperson p : List.copyOf(s.people)) {
            if (p.isChild(s.day) || Absences.away(s, p)) continue;
            Optional<Errand> x = TownErrands.errand(player, town, p);
            x.ifPresent(e -> out.add(new Found(e, TownCarries.name(player.server, p.id, s.id))));
        }
        return out;
    }
}

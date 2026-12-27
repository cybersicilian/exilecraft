package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.ask.Spread;
import com.cybersicilian.exile_commons.look.FolkFace;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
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
 * the player posts it, with their name, its stars and what it asks, in the form's own words. The board is spread over
 * what is wanted ({@link Spread}): at most {@link #SAME} notes ask for one good or one pest, however many want it.
 * Picking a note promises
 * it, as taking it in talk does (a carry's goods are handed over then); it is handed in to the giver, who pays from
 * their own purse. The board (Exile Legends' {@code NoticeBoard}) reads it through here, so the errands stay Commons'.
 */
public final class ErrandBoard {
    /** The id prefix of an errand's card on the board. */
    public static final String PREFIX = "errand|";

    public static boolean shipment(String id) {
        return id.startsWith(PREFIX) && id.indexOf('|', PREFIX.length()) >= 0;
    }
    /** The most errand cards one board shows, so the reeve's asks and bounties keep their room. */
    public static final int MOST = 12;
    /** The most notes that ask for the same good, pest or place. */
    public static final int SAME = 2;

    private ErrandBoard() {
    }

    /**
     * One errand's note: its id, the errand, who asks and their face, the thing wanted, whether the player can meet it
     * and has promised it, what it wants in a word or two, how many as its writer writes it, and what it asks in the
     * form's own words.
     */
    public record Posting(String id, Errand errand, Component giver, ItemStack face, ItemStack icon, boolean ready,
                          boolean taken, Component wanted, Component tally, MutableComponent words) {
        /** Whether it asks for heads or a place cleared, not goods. */
        public boolean fight() {
            return errand.ask().kind() == Ask.Kind.HUNT || errand.ask().kind() == Ask.Kind.CLEAR;
        }
    }

    /** The errands {@code town}'s folk post for {@code player}: those promised first, then at most {@link #MOST} in all. */
    public static List<Posting> postings(ServerPlayer player, SettlementData.Town town) {
        Errands book = Errands.get(player.server);
        UUID who = Characters.id(player);
        List<Found> taken = new ArrayList<>(), open = new ArrayList<>();
        for (Found f : found(player, town)) (book.promised(who, f.errand().ask().id()) ? taken : open).add(f);
        List<Found> shown = new ArrayList<>(taken);
        shown.addAll(Spread.of(open, f -> f.errand().ask().want(), SAME, Math.max(0, MOST - taken.size())));
        List<Posting> out = new ArrayList<>();
        for (Found f : shown) {
            Errand x = f.errand();
            MutableComponent words = TownTongues.dressBoard(player, town, TownErrands.describe(player, x));
            out.add(new Posting(PREFIX + CarryTransfer.selection(x), x, f.name(), FolkFace.of(player.serverLevel(), town, f.person()).stack(),
                    TownErrands.icon(x.ask()), x.to() == null && TownErrands.ready(player, x.ask()), taken.contains(f),
                    TownTongues.dressTitle(player, town, wanted(x)),
                    TownTongues.dressCount(player, town, x.ask().remaining()), words));
        }
        return out;
    }

    /**
     * What a hunt's note shows of its quarry: the pest's entity type id, or empty for any other errand.
     */
    public static String quarry(Errand x) {
        return x.ask().kind() == Ask.Kind.HUNT ? x.ask().want() : "";
    }

    /** The name of what an errand wants: the good, the pest or the place, as its words name it. */
    private static Component wanted(Errand x) {
        return switch (x.ask().kind()) {
            case HUNT -> TownPests.name(x.ask().want());
            case CLEAR -> Component.translatable("exile_commons.errand.board_place");
            default -> TownErrands.icon(x.ask()).getHoverName();
        };
    }

    /** A card picked: the player promises its errand (a lapse now costs regard). False when it no longer stands. */
    public static boolean take(ServerPlayer player, SettlementData.Town town, String cardId) {
        if (!cardId.startsWith(PREFIX)) return false;
        String askId = cardId.substring(PREFIX.length());
        Errands book = Errands.get(player.server);
        UUID who = Characters.id(player);
        for (Found f : found(player, town)) {
            Errand x = f.errand();
            if (!CarryTransfer.selection(x).equals(askId)) continue;
            if (book.met(who, x.ask().id()) || book.promised(who, x.ask().id())) return false;
            if (x.to() != null) {
                CarryTransfer.Result result = CarryTransfer.accept(player, town, x, f.name().getString());
                Cue.read(player, List.of(result.words()));
                return result == CarryTransfer.Result.ISSUED;
            }
            book.promise(who, x, f.name().getString());
            return true;
        }
        return false;
    }

    /** A giver, their errand and their name as the player would know them. */
    private record Found(Townsperson person, Errand errand, Component name) {
    }

    /** Every grown townsperson at home with an errand for {@code player}, in the town's own order. */
    private static List<Found> found(ServerPlayer player, SettlementData.Town town) {
        Settlement s = town.settlement;
        List<Found> out = new ArrayList<>();
        for (Townsperson p : List.copyOf(s.people)) {
            if (p.isChild(s.day) || Absences.away(s, p)) continue;
            Optional<Errand> x = TownErrands.errand(player, town, p);
            x.ifPresent(e -> out.add(new Found(p, e, TownCarries.name(player.server, p.id, s.id))));
        }
        return out;
    }
}

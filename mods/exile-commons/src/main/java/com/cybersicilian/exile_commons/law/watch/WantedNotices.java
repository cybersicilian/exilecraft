package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The wanted notices a town posts (docs/crime/watch.md § Wanted notices): a heading and one line per player in the
 * world who is wanted there or an outlaw, with the bounty, hottest first. Empty when nobody is. For a board that
 * already shows a town's page, such as Exile Legends' reeve board.
 */
public final class WantedNotices {
    /** A wanted player by name, and the court whose warrant it is when theirs here is colder than it. */
    private record Notice(String name, Standing standing, java.util.Optional<Component> court) {}

    private WantedNotices() {}

    public static List<Component> lines(ServerLevel level, UUID town) {
        List<Notice> wanted = new ArrayList<>();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            UUID who = Characters.id(p);
            Standing s = Law.standing(level, town, who);
            if (s.band().ordinal() < Heat.Band.WANTED.ordinal()) continue;
            java.util.Optional<Component> court = Law.ownHeat(level, town, who) >= s.heat() ? java.util.Optional.empty()
                    : Law.courts(level, town).stream().filter(c -> Law.warrant(level, c.id(), who) == s.heat())
                    .findFirst().map(com.cybersicilian.exile_commons.law.Courts.Court::name);
            wanted.add(new Notice(Characters.name(p), s, court));
        }
        if (wanted.isEmpty()) return List.of();
        wanted.sort(Comparator.comparingInt((Notice n) -> n.standing().heat()).reversed());
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("exile_commons.watch.notice.head"));
        for (Notice n : wanted) {
            String bounty = Coins.format(n.standing().bountyCopper());
            if (n.court().isPresent()) {   // a realm's warrant posted here (docs/crime/realm.md)
                out.add(Component.translatable("exile_commons.watch.notice.warrant", n.name(), n.court().get(), bounty));
                continue;
            }
            String band = n.standing().band() == Heat.Band.OUTLAW ? "outlaw" : "wanted";
            out.add(Component.translatable("exile_commons.watch.notice." + band, n.name(), bounty));
        }
        return out;
    }
}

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
    private record Notice(ServerPlayer player, String name, Standing standing, java.util.Optional<Component> court) {}

    private WantedNotices() {}

    /** A wanted player for a poster with their face on it: who, their name, whether an outlaw, the bounty, and its one line. */
    public record Posted(ServerPlayer player, String name, boolean outlaw, long bounty, Component line) {}

    /** The players wanted in {@code town}, hottest first, for its board's posters. */
    public static List<Posted> posted(ServerLevel level, UUID town) {
        return wanted(level, town).stream().map(n -> new Posted(n.player(), n.name(),
                n.standing().band() == Heat.Band.OUTLAW, n.standing().bountyCopper(), line(n))).toList();
    }

    public static List<Component> lines(ServerLevel level, UUID town) {
        List<Notice> wanted = wanted(level, town);
        if (wanted.isEmpty()) return List.of();
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable("exile_commons.watch.notice.head"));
        for (Notice n : wanted) out.add(line(n));
        return out;
    }

    private static List<Notice> wanted(ServerLevel level, UUID town) {
        List<Notice> wanted = new ArrayList<>();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            UUID who = Characters.id(p);
            Standing s = Law.standing(level, town, who);
            if (s.band().ordinal() < Heat.Band.WANTED.ordinal()) continue;
            java.util.Optional<Component> court = Law.ownHeat(level, town, who) >= s.heat() ? java.util.Optional.empty()
                    : Law.courts(level, town).stream().filter(c -> Law.warrant(level, c.id(), who) == s.heat())
                    .findFirst().map(com.cybersicilian.exile_commons.law.Courts.Court::name);
            wanted.add(new Notice(p, Characters.name(p), s, court));
        }
        wanted.sort(Comparator.comparingInt((Notice n) -> n.standing().heat()).reversed());
        return wanted;
    }

    private static Component line(Notice n) {
        String bounty = Coins.format(n.standing().bountyCopper());
        if (n.court().isPresent()) {   // a realm's warrant posted here (docs/crime/realm.md)
            return Component.translatable("exile_commons.watch.notice.warrant", n.name(), n.court().get(), bounty);
        }
        String band = n.standing().band() == Heat.Band.OUTLAW ? "outlaw" : "wanted";
        return Component.translatable("exile_commons.watch.notice." + band, n.name(), bounty);
    }
}

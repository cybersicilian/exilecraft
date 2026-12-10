package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import org.jetbrains.annotations.Nullable;

/**
 * A party as a vanilla scoreboard team (docs/companies.md § The party, #3013), so everything that asks "allied?"
 * through vanilla teams sees the party: area blows, spells and verbs that spare allies ({@code isAlliedTo}), Superb
 * Warfare's IFF markers, crime's Share and Divide the Spoils. Teams are the account's (its scoreboard name), so the
 * awake character's party decides; {@link Fellows#refresh} keeps it current at login, at a wake and at every change.
 * A team an admin made with {@code /team} stands: the party leaves that account alone. A party shares no lock keys
 * through its team ({@code Locks.keyHolder}); a house does.
 */
public final class PartyTeams {
    /** Every party team's name starts so; a team named otherwise is not ours. */
    public static final String PREFIX = "party_";

    private PartyTeams() {}

    /** Whether {@code t} is a party's team. */
    public static boolean ours(@Nullable Team t) { return t != null && t.getName().startsWith(PREFIX); }

    static String name(Company party) { return PREFIX + party.id().toString().substring(0, 8); }

    /** Puts {@code p}'s account on its party's team, or takes it off a party team it no longer belongs to. */
    static void sync(ServerPlayer p) {
        ServerScoreboard board = p.server.getScoreboard();
        String who = p.getScoreboardName();
        PlayerTeam now = board.getPlayersTeam(who);
        if (now != null && !ours(now)) return;   // an admin's /team stands
        String want = Fellows.party(p).map(PartyTeams::name).orElse(null);
        if (now != null && now.getName().equals(want)) return;
        if (now != null) {
            board.removePlayerFromTeam(who, now);
            if (now.getPlayers().isEmpty()) board.removePlayerTeam(now);
        }
        if (want == null) return;
        PlayerTeam team = board.getPlayerTeam(want);
        if (team == null) {
            team = board.addPlayerTeam(want);
            team.setAllowFriendlyFire(false);   // the party's own rule (FellowEvents), said the vanilla way too
            team.setSeeFriendlyInvisibles(true);
        }
        board.addPlayerToTeam(who, team);
    }
}

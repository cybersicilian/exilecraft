package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.company.Companies;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Member;
import com.cybersicilian.exile.rules.company.Company.Rank;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.character.Characters;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Parties in play (docs/companies.md § The party): a shared ask credits the party near the one who met it (#1847),
 * goods handed in credit only the giver, and a party rides one vanilla scoreboard team (#3013).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CompanyGameTest {
    private CompanyGameTest() {}

    @GameTest(template = "empty")
    public static void onlyJoiningAndWakingReplaySharedProgress(GameTestHelper h) {
        ServerPlayer lead = player(h, "co_early"), mate = player(h, "co_late");
        MockPlayers.check(h, List.of(lead, mate), () -> {
            var tabs = com.cybersicilian.exile_core.progress.ProgressTabs.INSTANCE;
            for (var tab : tabs.tabs()) {
                if (!tabs.sharedIds().contains(tab.root()) || !tabs.sharedIds().containsAll(tab.nodes()))
                    return "missing shared tab root or node";
                for (var id : tab.nodes()) {
                    var adv = lead.server.getAdvancements().get(id);
                    if (adv == null) continue;
                    for (String key : adv.value().criteria().keySet()) {
                        var progress = mate.getAdvancements().getOrStartProgress(adv).getCriterion(key);
                        if (progress == null || progress.isDone()) continue;
                        lead.getAdvancements().award(adv, key);
                        party(lead, mate);
                        try {
                            var company = Fellows.party(lead).orElseThrow();
                            FellowEvents.merge(lead.server, company);
                            if (!progress.isDone()) return "missing criterion after join";
                            mate.getAdvancements().revoke(adv, key);
                            Fellows.levelChanged(mate);
                            if (progress.isDone()) return "level change replayed shared progress";
                            Fellows.saw(mate);
                            return progress.isDone() ? null : "wake failed to catch up";
                        } finally {
                            part(lead, mate);
                        }
                    }
                }
            }
            return "no unearned shared criterion to test";
        });
    }

    private static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = MockPlayers.join(h, name);
        p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        return p;
    }

    private static Member member(ServerPlayer p) {
        return new Member(Characters.id(p), p.getUUID(), Characters.name(p), 1, Rank.MEMBER, System.currentTimeMillis());
    }

    /** Puts {@code a} and {@code b} in one party as the gesture does (an offer, then the same back), and refreshes them. */
    private static void party(ServerPlayer a, ServerPlayer b) {
        Companies all = Fellows.all(a.server);
        long now = System.currentTimeMillis();
        all.reach(member(a), member(b), Kind.PARTY, now, CompanyConfig.partySize(), UUID::randomUUID);
        all.reach(member(b), member(a), Kind.PARTY, now, CompanyConfig.partySize(), UUID::randomUUID);
        Fellows.refresh(a.server, Set.of(Characters.id(a), Characters.id(b)));
    }

    /** Ends the party the test made, so the register and the scoreboard are as they were. */
    private static void part(ServerPlayer a, ServerPlayer b) {
        Companies all = Fellows.all(a.server);
        all.leave(Characters.id(a), Kind.PARTY);
        all.leave(Characters.id(b), Kind.PARTY);
        Fellows.refresh(a.server, Set.of(Characters.id(a), Characters.id(b)));
    }

    @GameTest(template = "empty")
    public static void aSharedAskCreditsThePartyNear(GameTestHelper h) {
        ServerPlayer p = player(h, "co_hunter"), mate = player(h, "co_mate"), stranger = player(h, "co_stranger");
        MockPlayers.check(h, List.of(p, mate, stranger), () -> {
            party(p, mate);
            try {
                List<ServerPlayer> hunt = Asks.credited(p, Ask.Kind.HUNT, p.position());
                if (!hunt.contains(mate)) return "a hunt did not credit the party member near";
                if (hunt.contains(stranger)) return "a hunt credited someone outside the party";
                if (!Asks.credited(p, Ask.Kind.DELIVERY, p.position()).equals(List.of(p))) return "a delivery credited more than its giver";
                Errands book = Errands.get(p.server);
                String id = "co_test_hunt_" + UUID.randomUUID();
                Ask ask = new Ask(Ask.Kind.HUNT, id, null, null, "minecraft:zombie", 2, 0, Long.MAX_VALUE);
                Errand e = new Errand(ask, null, null, 0, 0, 0, 0, 0, null, List.of(), List.of());
                book.promise(Characters.id(p), e, "Test");
                book.promise(Characters.id(mate), e, "Test");
                Asks.advance(p, Ask.Kind.HUNT, p.position(), a -> a.want().equals("minecraft:zombie"));
                boolean shared = book.progress(Characters.id(mate), id) == 1 && book.progress(Characters.id(p), id) == 1;
                book.done(Characters.id(p), e);
                book.done(Characters.id(mate), e);
                return shared ? null : "a head did not count on both members' promises";
            } finally {
                part(p, mate);
            }
        });
    }

    @GameTest(template = "empty")
    public static void aPartyIsOneVanillaTeam(GameTestHelper h) {
        ServerPlayer p = player(h, "co_lead"), mate = player(h, "co_fellow");
        MockPlayers.check(h, List.of(p, mate), () -> {
            party(p, mate);
            boolean together = PartyTeams.ours(p.getTeam()) && p.getTeam() == mate.getTeam() && p.isAlliedTo(mate);
            part(p, mate);
            if (!together) return "the party's members were not on one party team";
            return p.getTeam() == null && mate.getTeam() == null ? null : "a member stayed on the team after the party ended";
        });
    }
}

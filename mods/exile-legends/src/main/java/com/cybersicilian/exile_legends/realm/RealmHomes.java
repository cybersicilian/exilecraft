package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile.rules.realm.calc.SiteNames;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.character.Homes;
import com.cybersicilian.exile_core.naming.PeopleNames;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * The history's settlements as homes (docs/characters.md § Home settlements): every seat and hamlet still standing when
 * the world was made, by the name its people gave it, where it stands, and folk led by its builders' people. One a Commons
 * town already stands on is left to Commons, which offers that town. A settlement taken as a home is planned to be raised
 * when its ground loads ({@link RealmHamlets}), under its own name and with its own folk, so the home is a real town
 * when its character gets there.
 */
final class RealmHomes {
    private static final String KEY = "site:";

    private RealmHomes() {}

    static void init() {
        Homes.register(new Homes.Source() {
            @Override
            public List<Folk.Place> places(MinecraftServer server) {
                return RealmHomes.places(server);
            }

            @Override
            public void chosen(MinecraftServer server, Folk.Place place) {
                if (!place.key().startsWith(KEY)) return;
                int id = Integer.parseInt(place.key().substring(KEY.length()));
                RealmData.get(server).plan(new RealmData.Hamlet(id, place.x(), place.z()));
            }
        });
    }

    private static List<Folk.Place> places(MinecraftServer server) {
        Optional<RealmData.Made> made = RealmData.get(server).made();
        if (made.isEmpty()) return List.of();
        long seed = server.overworld().getSeed();
        SettlementData towns = SettlementData.get(server);
        String overworld = Level.OVERWORLD.location().toString();
        List<Folk.Place> out = new ArrayList<>();
        for (Site s : made.get().sites()) {
            if (!standingSettlement(s)) continue;
            LandSurvey.Spot at = made.get().survey().at(s);
            if (towns.nearest(server.overworld(), new BlockPos(at.x(), 0, at.z()), SettlementData.TOWN_RADIUS * 2.0).isPresent()) continue;
            String name = name(seed, s);
            if (name.isEmpty()) continue;
            out.add(new Folk.Place(KEY + s.id().v(), name, overworld, at.x(), at.z(), folk(seed, s)));
        }
        return out;
    }

    private static boolean standingSettlement(Site s) {
        return (s.kind() == Site.Kind.SEAT || s.kind() == Site.Kind.HAMLET) && s.fell().isEmpty();
    }

    /** A settlement of the history the world was made with, by its site id. */
    static Optional<Site> site(MinecraftServer server, int id) {
        return RealmData.sites(server).stream().filter(s -> s.id().v() == id && standingSettlement(s)).findFirst();
    }

    /** The name the settlement bears now; empty when its people have no naming data. */
    static String name(long seed, Site s) {
        return SiteNames.current(PeopleNames.peoples(), seed, s);
    }

    /** Its folk: led by its builders' people, the same for a world's seed and site every time. */
    static List<Folk.Share> folk(long seed, Site s) {
        return Folk.mix(Folk.seed(seed, s.id().v()), s.builder().v(), CharacterTable.species().values());
    }
}

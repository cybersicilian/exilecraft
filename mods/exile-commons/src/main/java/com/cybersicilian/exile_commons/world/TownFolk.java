package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.Homes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The species of a town's folk (docs/characters.md § Home settlements). A town gets a mix when first seen, led by a
 * Settler species (Commons' towns are Settler-built; a settlement the history raised keeps its builders' mix), and each
 * townsperson takes the kind their town is furthest short of ({@link Folk#next}), kept on the ledger and drawn by
 * {@code FolkRenderer}. The towns are offered as homes to new characters, and a townsperson starts friendly to a
 * character of their own species or one whose home is their town.
 */
public final class TownFolk {
    /** The people whose species lead a Commons town. */
    static final String CULTURE = "settler";

    private TownFolk() {}

    /** Call after Commons sets prejudice ({@link Relationship#firstImpression}), which this builds on. */
    public static void init() {
        Relationship.FirstImpression prejudice = Relationship.firstImpression;
        Relationship.firstImpression = (person, player) -> {
            int felt = prejudice.of(person, player);
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null && felt < Species.KIN_REGARD && (ownKind(server, person, player) || fromHere(server, person, player))) {
                felt = Species.KIN_REGARD;
            }
            return com.cybersicilian.exile_core.skills.TradePerks.greeting(server, player, felt);   // Trade's Warm Greeting
        };
        Homes.register(TownFolk::places);
        VillageHomes.init();   // the villages near the hall, before anyone has founded a town on them
    }

    /** The species of a townsperson, given them now if they have none; "" for a specialist, whose look is their own. */
    public static String species(MinecraftServer server, SettlementData.Town town, Townsperson person) {
        if (person.isSpecialist()) return "";
        if (!person.species.isEmpty()) return person.species;
        mix(server, town);
        Map<String, Integer> counts = new HashMap<>();
        for (Townsperson p : town.settlement.people) {
            if (!p.isSpecialist() && !p.species.isEmpty()) counts.merge(p.species, 1, Integer::sum);
        }
        person.species = Folk.next(town.settlement.folk, counts);
        SettlementData.get(server).setDirty();
        return person.species;
    }

    /** A town's mix, drawn now from the world seed and the town's id if it has none yet. */
    public static List<Folk.Share> mix(MinecraftServer server, SettlementData.Town town) {
        if (town.settlement.folk.isEmpty()) {
            UUID id = town.settlement.id;
            long seed = Folk.seed(server.overworld().getSeed(), id.getMostSignificantBits() ^ id.getLeastSignificantBits());
            town.settlement.folk.addAll(Folk.mix(seed, CULTURE, CharacterTable.species().values()));
            SettlementData.get(server).setDirty();
        }
        return town.settlement.folk;
    }

    /** Commons' towns with anyone living in them, as homes. */
    private static List<Folk.Place> places(MinecraftServer server) {
        List<Folk.Place> out = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            if (t.settlement.population() == 0) continue;
            out.add(new Folk.Place("town:" + t.settlement.id, t.settlement.name, t.dimension, t.center.getX(), t.center.getZ(),
                    mix(server, t)));
        }
        return out;
    }

    private static boolean ownKind(MinecraftServer server, Townsperson person, UUID character) {
        if (person.species.isEmpty()) return false;
        Species s = Characters.species(server, character);
        return s != null && s.id().equals(person.species);
    }

    /** Whether the person lives in the town the character calls home. */
    private static boolean fromHere(MinecraftServer server, Townsperson person, UUID character) {
        return Homes.of(server, character).flatMap(h -> town(server, h)).map(t -> t.settlement.person(person.id).isPresent())
                .orElse(false);
    }

    /** The town standing at a home: the one there, or the one raised there since (a history's settlement). */
    public static Optional<SettlementData.Town> town(MinecraftServer server, Homes.Home home) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(home.dimension())));
        if (level == null) return Optional.empty();
        return SettlementData.get(server).nearest(level, new BlockPos(home.x(), 0, home.z()), SettlementData.TOWN_RADIUS * 2.0);
    }
}

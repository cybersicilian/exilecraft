package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.RingActs;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.role.growth.SitePoints;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.TownNames;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * What town growth reads of a Commons town (#2508): where its hall stands, its Peoples culture, its districts, what
 * it lacks (bedrooms; trades whose goods ran short on its last day, from {@code TownWants}), and its act: the first act
 * of the globe ring its hall stands in (#2535), so it never raises blocks a player there cannot have yet. Only called once
 * {@code ModList} says Commons is loaded. Read-only: growth writes nothing into Commons.
 */
public final class CommonsTowns {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private CommonsTowns() {}

    /**
     * A town's Peoples culture, which picks its layout. Every town names in the Settler culture today
     * ({@code TownNames}, {@code TownFolk}); a lane that gives towns their own culture (seed-derived Peoples, #2199)
     * sets this.
     */
    public static volatile Function<SettlementData.Town, String> culture = t -> TownNames.CULTURE;

    /** The act of a town in a place with no ring (no globe layout installed, or a ringless level): growth is not capped. */
    public static final int ANY_ACT = Integer.MAX_VALUE;

    /**
     * A town as growth sees it; {@code act} is the latest act its buildings' stages may be ({@link #ANY_ACT}: any) and
     * {@code radius} its ground, grown with its tier (#2977).
     */
    public record View(UUID id, BlockPos hall, String culture, VillageGrowth.Needs needs, Districts districts, int act,
                       int radius) {
        public View(UUID id, BlockPos hall, String culture, VillageGrowth.Needs needs, Districts districts, int act) {
            this(id, hall, culture, needs, districts, act, TownGround.RADIUS);
        }

        public boolean contains(int x, int z) {
            return TownGround.inColumn(hall.getX(), hall.getZ(), x, z, radius);
        }
    }

    /** Every town standing in this level. */
    public static List<View> in(ServerLevel level) {
        List<View> out = new ArrayList<>();
        String dim = level.dimension().location().toString();
        for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
            if (!t.dimension.equals(dim)) continue;
            out.add(new View(t.settlement.id, t.center, culture.apply(t), needs(t.settlement), t.districts, act(level, t.center),
                    t.radius()));
        }
        return out;
    }

    /** The first act of the ring {@code at} stands in, or {@link #ANY_ACT} where there is no ring. */
    public static int act(ServerLevel level, BlockPos at) {
        return RingActs.firstAct(ExileServices.ring(level, at)).orElse(ANY_ACT);
    }

    /**
     * Wires the stall points of the buildings towns raise (#2519) into Commons: at the market hour, in a town with no
     * Market Hall, a shopkeeper stands at the first stall whose building houses their trade.
     */
    public static void installStalls() {
        com.cybersicilian.exile_commons.world.MarketHalls.stalls = (town, person) -> {
            ServerLevel level = levelOf(town);
            if (level == null) return java.util.Optional.empty();
            List<String> trades = new ArrayList<>();
            if (person.profession != null) trades.add(person.profession);
            if (person.specialist != null) trades.add(person.specialist);
            return SitePoints.stall(level, town.settlement.id, trades);
        };
        // Traders' own shops: an emporium goes in a market building the town has raised, and none on a building's lot.
        com.cybersicilian.exile_commons.world.ShopFronts.marketBuilding = town -> {
            ServerLevel level = levelOf(town);
            return level == null ? java.util.Optional.empty() : SitePoints.market(level, town.settlement.id);
        };
        com.cybersicilian.exile_commons.world.ShopFronts.ground = (level, town, x0, z0, x1, z1) ->
                com.cybersicilian.exile_command.role.growth.Sites.taken(level, town.settlement.id, x0, z0, x1, z1);
    }

    /** The level a town stands in, or null with no server running or no such dimension. */
    private static ServerLevel levelOf(SettlementData.Town town) {
        net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        net.minecraft.resources.ResourceLocation dim = net.minecraft.resources.ResourceLocation.tryParse(town.dimension);
        return server == null || dim == null ? null
                : server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dim));
    }

    /** The ground each trader's shop stands on ({@code x0, z0, x1, z1}), with the row its keeper and its buyers stand in. */
    public static List<int[]> shops(ServerLevel level, UUID town) {
        List<int[]> out = new ArrayList<>();
        SettlementData.get(level.getServer()).town(town).ifPresent(t -> t.shops.values().forEach(f -> {
            for (BlockPos c : f.cells()) out.add(new int[] {c.getX() - 1, c.getZ() - 1, c.getX() + 2, c.getZ() + 2});
        }));
        return out;
    }

    /**
     * Hands Commons' notice board what each town's building waits on ({@code BuildAsks}, Ian 2026-12-11): the goods its
     * works under way and its next project lack from its stores ({@code TownGrowth.wanted}).
     */
    public static void installBuildAsks() {
        com.cybersicilian.exile_commons.world.BuildAsks.wanted = (level, town) ->
                com.cybersicilian.exile_command.role.growth.TownGrowth.funded(level, town.settlement.id, town.center);
        com.cybersicilian.exile_commons.world.BuildAsks.receive = (level, town, item, amount, simulate) ->
                com.cybersicilian.exile_command.role.growth.ConstructionSupply.receive(
                        level, town.settlement.id, town.center, item, amount, simulate);
    }

    /** The work points of the buildings raised by the town whose ground {@code at} is on (#2519); empty in no town. */
    public static List<BlockPos> workSpots(ServerLevel level, BlockPos at) {
        return SettlementData.get(level.getServer()).townAt(level, at)
                .map(t -> SitePoints.of(level, t.settlement.id, SitePoints.WORK).stream().map(SitePoints.At::pos).toList())
                .orElse(List.of());
    }

    /**
     * The town a settlement laid out at generation belongs to (#131): the town whose column {@code hall} stands in
     * ({@code TownGround}: the surface over a cavern town is its ground), else the one within a town's reach (a steading
     * beside a hamlet joins it), else a new one founded there, named by the place ({@code PlaceNamer}, as converted
     * villages are). A {@code cavern} settlement in another town's column is refused (empty; #2661), so two towns never
     * claim one column.
     */
    public static java.util.Optional<UUID> townFor(ServerLevel level, BlockPos hall, boolean cavern) {
        SettlementData data = SettlementData.get(level.getServer());
        java.util.Optional<SettlementData.Town> column = data.townAt(level, hall);
        if (cavern && column.isPresent()) {
            LOG.info("Cavern settlement at {} refused: inside the column of {}", hall.toShortString(), column.get().settlement.name);
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(column.or(() -> data.nearest(level, hall, SettlementData.TOWN_RADIUS)).map(t -> t.settlement.id).orElseGet(() -> {
            List<String> taken = new ArrayList<>();
            data.towns().forEach(t -> taken.add(t.settlement.name));
            String name = com.cybersicilian.exile_commons.town.PlaceNamer.name(level, hall, taken);
            LOG.info("Settlement founded at {}: the town of {}", hall.toShortString(), name);
            return data.found(level, hall, name).settlement.id;
        }));
    }

    /** Found a sea hold only on an unclaimed column; never inherit another town's folk mix. */
    public static java.util.Optional<UUID> seaHold(ServerLevel level, BlockPos hall, boolean capital) {
        SettlementData data = SettlementData.get(level.getServer());
        // Old saves may already contain a Throne Hold even if the placement reservation is absent.
        // Never create another one merely because a new start was generated elsewhere.
        if (capital) {
            String dimension = level.dimension().location().toString();
            for (SettlementData.Town existing : data.towns()) {
                if (existing.dimension.equals(dimension) && existing.capital
                        && existing.settlement.name.equals("Throne Hold")) return java.util.Optional.empty();
            }
        }
        if (data.nearest(level, hall, SettlementData.TOWN_RADIUS + 32).isPresent()) return java.util.Optional.empty();
        java.util.Map<String, Integer> waterfolk = new java.util.TreeMap<>();
        com.cybersicilian.exile_core.character.CharacterTable.species().keySet().stream()
                .filter(com.cybersicilian.exile.rules.sea.WaterBreathers::eligible)
                .forEach(id -> waterfolk.put(id, 1));
        if (waterfolk.isEmpty()) return java.util.Optional.empty();
        java.util.List<String> taken = new ArrayList<>();
        data.towns().forEach(t -> taken.add(t.settlement.name));
        String name = capital ? "Throne Hold" : com.cybersicilian.exile_commons.town.PlaceNamer.name(level, hall, taken);
        SettlementData.Town town = data.found(level, hall, name);
        town.capital = capital;
        people(level, town.settlement.id, waterfolk);
        data.setDirty();
        return java.util.Optional.of(town.settlement.id);
    }

    /** Whether a town's keepers last found its stores too full for the goods on its books (#3340). */
    public static boolean storesFull(UUID town) {
        return com.cybersicilian.exile_commons.world.StoreKeeping.full(town);
    }

    /** The species leading a town's folk (its largest share, drawn now if it has none); empty for no such town (#3339). */
    public static java.util.Optional<String> leadSpecies(ServerLevel level, UUID town) {
        return SettlementData.get(level.getServer()).town(town).flatMap(t -> com.cybersicilian.exile_commons.world.TownFolk
                .mix(level.getServer(), t).stream().max(java.util.Comparator.comparingInt(
                        com.cybersicilian.exile.rules.character.Folk.Share::percent))
                .map(com.cybersicilian.exile.rules.character.Folk.Share::species));
    }

    /**
     * Gives a town its folk drawn by these species weights (a cavern town's deep peoples by its site, #2662,
     * {@code DeepPeoples}), if it has none yet: a town that already has a mix keeps it. Species not on the creation sheet
     * are passed over. Seeded from the world and the town's id, as {@code TownFolk.mix} is, so the same town draws the
     * same folk.
     */
    public static void people(ServerLevel level, UUID town, java.util.Map<String, Integer> weights) {
        people(level, town, weights, null);
    }

    /**
     * As {@link #people(ServerLevel, UUID, java.util.Map)}, led by {@code lead} where it can lead (#2759): a cavern
     * town's kit is cut at generation for the people chosen then ({@code CavernKitPiece#people}), so its folk follow.
     */
    public static void people(ServerLevel level, UUID town, java.util.Map<String, Integer> weights, String lead) {
        SettlementData data = SettlementData.get(level.getServer());
        data.town(town).ifPresent(t -> {
            if (!t.settlement.folk.isEmpty()) return;
            java.util.Map<com.cybersicilian.exile.rules.character.Species, Integer> known = new java.util.LinkedHashMap<>();
            weights.forEach((id, w) -> {
                var sp = com.cybersicilian.exile_core.character.CharacterTable.species().get(id);
                if (sp != null) known.put(sp, w);
            });
            long seed = com.cybersicilian.exile.rules.character.Folk.seed(level.getServer().overworld().getSeed(),
                    town.getMostSignificantBits() ^ town.getLeastSignificantBits());
            List<com.cybersicilian.exile.rules.character.Folk.Share> mix = com.cybersicilian.exile.rules.character.Folk.weighted(seed, known, lead);
            if (mix.isEmpty()) return;
            t.settlement.folk.addAll(mix);
            data.setDirty();
            LOG.info("Town {} peopled: {}", t.settlement.name, mix);
        });
    }

    /**
     * Marks a town's site as a cavern in Commons (#2663): {@code Settlement.CAVERN}, which its folk carry as the
     * {@code site:cavern} trait (the inverted market's appetites) and which lets bunks and takes freed Runehands, and a
     * {@code cavern:} feature for each thing its site scored ({@code SiteScore.Score#marks}), which picks its cave staples
     * ({@link CavernStaples}). Safe to repeat (the backfill, #2765): true only when it added a feature.
     */
    public static boolean cavern(ServerLevel level, UUID town, int marks) {
        SettlementData data = SettlementData.get(level.getServer());
        boolean added = data.town(town).map(t -> t.settlement.features.addAll(CavernStaples.features(marks))).orElse(false);
        if (added) data.setDirty();
        return added;
    }

    /** Mark a sky town for its market basket; safe to repeat for existing towns. */
    public static boolean sky(ServerLevel level, UUID town) {
        SettlementData data = SettlementData.get(level.getServer());
        boolean added = data.town(town).map(t -> t.settlement.features.add(Settlement.SKY)).orElse(false);
        if (added) data.setDirty();
        return added;
    }

    /** Tells a town's books how many lamps it keeps (#2758): its lamplighters are drafted for them. Not saved. */
    public static void lamps(ServerLevel level, UUID town, int lamps) {
        SettlementData.get(level.getServer()).town(town).ifPresent(t -> t.settlement.lamps = lamps);
    }

    /**
     * Whether a lamplighter of the town is on its books and alive in this level (#2758): then its lamps are walked by
     * hand ({@code LampRound}) rather than turned by {@code LampDay}.
     */
    public static boolean lamplighterIn(ServerLevel level, UUID town) {
        return SettlementData.get(level.getServer()).town(town).map(t -> t.settlement.people.stream()
                .anyMatch(p -> com.cybersicilian.exile_commons.town.Duties.LAMPLIGHTER.equals(p.profession)
                        && level.getEntity(p.id) instanceof com.cybersicilian.exile_commons.world.TownspersonEntity e && e.isAlive()))
                .orElse(false);
    }

    /** A settler of {@code profession} (null: none yet) dressed as {@code village}, joining the town nearest {@code at}. */
    public static void settle(ServerLevel level, BlockPos at, String profession, String village) {
        com.cybersicilian.exile_commons.world.VillagerConversion.settle(level.dimension(), at,
                profession != null && DailyTick.professions.containsKey(profession) ? profession : null, village);
    }

    static VillageGrowth.Needs needs(Settlement s) {
        Set<String> shortGoods = new HashSet<>();
        for (Errand.Shortage sh : TownWants.shortages(s, DailyTick.goods, 1.0)) shortGoods.add(sh.good());
        Set<String> trades = new HashSet<>();
        for (Profession p : DailyTick.professions.values()) if (shortGoods.contains(p.product())) trades.add(p.id());
        return new VillageGrowth.Needs(s.freeBedrooms > 0 ? 0 : 1, Set.copyOf(trades));
    }
}

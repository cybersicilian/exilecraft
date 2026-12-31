package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.automata.Automata;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.BeadText;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import com.cybersicilian.exile_commons.town.Settlement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Runs each settlement's daily step and the chunk-keeping upkeep once per in-game day. Settlements simulate
 * from their ledgers, so they need no loaded chunks; a server that was off catches up at most a week.
 */
public final class DailyTick {
    public static final int MAX_CATCH_UP_DAYS = 7;
    // Bootstrap values until the server reloads the datapack tables.
    public static CommodityRegistry goods = CommodityRegistry.defaults();
    public static Map<String, Profession> professions = Profession.defaults();
    public static int serverCap = ChunkKeeping.DEFAULT_SERVER_CAP;
    /** Allows a content mod to supply its own progression flags without Commons depending on it. */
    public static void setArrivalFlagPredicate(BiPredicate<ServerLevel, String> predicate) {
        SpecialistArrivals.setFlagPredicate(predicate);
    }

    private DailyTick() {
    }

    /** Requeue unfinished paid work after NeoForge restored saved tickets. Never bill a second time. */
    @SubscribeEvent
    public static void resumeKeeping(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        SettlementData data = SettlementData.get(server);
        for (ChunkKeeping.Claim c : data.claims()) {
            if (c.keepRequested) level(server, data.claimDimension(c)).ifPresent(l -> Keeping.apply(l, c, true));
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (ServerLevel level : server.getAllLevels()) Keeping.tick(level);
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        SettlementData data = SettlementData.get(server);
        for (SettlementData.Town town : data.towns()) {
            level(server, town.dimension).ifPresent(l -> {
                // the town's prices follow its ring (Q6, 2026-12-16); not saved, so it is set again each second
                town.settlement.market.setRingFactor(com.cybersicilian.exile_commons.economy.RingPrices.factor(
                        com.cybersicilian.exile_core.api.ExileServices.ring(l, town.center)));
                if (server.getTickCount() % 100 == 0 && CampSettlement.welcome(l, town)) data.setDirty();
                spawnPending(l, data, town);
                if (server.getTickCount() % TownRooms.EVERY_TICKS == 0) {
                    TownRooms.refresh(l, town);
                    ShopFronts.tend(l, town);   // each trader's shop, as grand as their trade has made it
                    TownPets.tend(l, data, town); // a stray comes to a pet bed (#1181)
                    TownVehicles.stock(l, town); // carts and barrows in the town yard
                    CarryTransfer.returnGoods(l, town);
                    StoreKeeping.keep(l, town); // the books' goods carried out to the stores; goods gone struck off (Ian, 2026-12-11)
                    data.setDirty();
                }
            });
        }
        if (server.getTickCount() % 1200 == 600) RoadWorks.tend(server, data); // roads pave as their chunks load
        long day = server.overworld().getDayTime() / 24000L;
        if (data.lastDay() < 0) {
            data.setLastDay(day);
            return;
        }
        if (day <= data.lastDay()) {
            if (day == data.lastDay() && CountingHouse.dawn(server, data, day)) {
                EconomyExport.refresh(server, data, day);
            }
            return;
        }
        DawnSchedule.advance(data.lastDay(),day,MAX_CATCH_UP_DAYS,EconomyLink::financeBusy,closing -> {
            runDay(server,data,closing);
            data.setLastDay(closing);
        });
    }

    public static void runDay(MinecraftServer server, SettlementData data, long day) {
        Map<UUID,Map<String,Double>> crops = new java.util.HashMap<>();
        for (SettlementData.Town town : data.towns()) {
            Optional<ServerLevel> world = level(server, town.dimension);
            world.ifPresent(l -> {
                town.settlement.season = com.cybersicilian.exile_core.sky.LocalSeasons.at(l, town.center);
                town.settlement.guards = guards(l, town);
                MarketHalls.check(l, data, town);
                com.cybersicilian.exile_commons.resident.CoreArrivals.survey(l, town);
            });
            com.cybersicilian.exile_commons.economy.Tier was = town.settlement.tier;
            var materials = town.shelves.beforeWork(town.settlement.market.stockView(), goods.workshops()::uses);
            town.settlement.rebuilding.freeRepair = TownRooms.builder(server,town,
                    com.cybersicilian.exile_core.skills.ConstructionCraftPerks.BREACH_MENDER);
            Settlement.DayReport report = town.settlement.step(goods, professions, UUID::randomUUID,
                    () -> world.flatMap(l -> SpecialistArrivals.next(l, town)),
                    () -> world.isPresent() && SiegeStores.feed(world.get(),town));
            town.shelves.afterWork(materials, town.settlement.market.stockView());
            if (!Settlement.SIMULATED.test(town.settlement)) {
                crops.put(town.settlement.id, report.produced());
            }
            world.ifPresent(l -> {
                spawnPending(l, data, town);
                report.migrant().ifPresent(id -> migrate(l, data, town, id));
                dress(l, town);
                ShopFronts.day(l, town);
                if (!town.lastDay.containsKey("cried:specialist")) {
                    town.settlement.people.stream().filter(Townsperson::isSpecialist).findFirst().ifPresent(p -> {
                        ResourceLocation id = ResourceLocation.tryParse(p.specialist);
                        ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
                        Component who = def != null ? Component.translatable(def.name())
                                : Component.translatable("entity.exile_frontier.resident");
                        TownCrier.specialist(l, town, who);
                    });
                }
                if (town.settlement.features.contains("train_station") && !town.lastDay.containsKey("cried:station")) {
                    TownCrier.station(l, town);
                }
                if (data.hasFlag("starfall/second")) {   // set when the crater falls, not at the Dragon's death
                    TownCrier.secondStarfall(l, town);
                }
            });
            if (report.tierChanged()) {
                ExileCommons.LOG.info("{} is now a {}", town.settlement.name, report.tier());
                world.ifPresent(l -> TownCrier.tier(l, town, was, report.tier()));   // someone says so, and what it means
            }
            TownHaggle.dawn(town);   // offences whose days are up are forgiven (#2280)
            ensureTownClaim(server, data, town, day);
        }
        data.stepLinks(server,day);
        RoadWorks.tend(server, data);
        upkeep(server, data);
        CountingHouse.dawn(server, data, day, crops, TownLinks.lastHaul());
        economyDay(server, data, day);
        com.cybersicilian.exile_commons.economy.PriceBook.post(server, data);   // the market boards' prices for today (#2123)
        data.setDirty();
    }

    /** Counts the coin in circulation, moves the server's price level and hands it to every market. */
    static void economyDay(MinecraftServer server, SettlementData data, long day) {
        var params = com.cybersicilian.exile_commons.economy.EconomyData.inflation();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) see(data, p, day);
        var report = data.economy().day(params, data.census(goods.all(), params.holdDays()), day);
        com.cybersicilian.exile_commons.economy.Market.setPriceLevel(report.level());
        EconomyExport.write(server, data, day); // the web view's snapshot (docs/economy.md)
        if (Math.abs(report.inflation()) >= 0.005) {
            ExileCommons.LOG.info("Price level {} ({}{}% today; money {}, demand {})",
                    String.format(java.util.Locale.ROOT, "%.3f", report.level()), report.inflation() >= 0 ? "+" : "",
                    String.format(java.util.Locale.ROOT, "%.1f", report.inflation() * 100),
                    BeadText.readable(Coins.format(report.money())), BeadText.readable(Coins.format(Math.round(report.demand()))));
        }
    }

    /** Notes what a player holds, so their purse counts toward the money supply while they're offline too. */
    static void see(SettlementData data, ServerPlayer p, long day) {
        data.economy().see(Characters.id(p), com.cybersicilian.exile_core.purse.Purse.balance(p),
                com.cybersicilian.exile_core.skills.ExileSkills.progress(p).characterLevel(), day);
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        SettlementData data = SettlementData.get(p.getServer());
        see(data, p, p.getServer().overworld().getDayTime() / 24000L);
        data.setDirty();
    }

    /** Powered guard golems standing in town (loaded ones only; an unloaded town keeps no watch). */
    static int guards(ServerLevel level, SettlementData.Town town) {
        if (!level.hasChunkAt(town.center)) return 0;
        return level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                new net.minecraft.world.phys.AABB(town.center).inflate(SettlementData.TOWN_RADIUS),
                m -> town.contains(level, m.blockPosition()) && Automata.powered(m)
                        && Automata.duty(m).orElse(null) == Automaton.Duty.GUARD).size();
    }

    private static void spawnPending(ServerLevel level, SettlementData data, SettlementData.Town town) {
        if (!level.hasChunkAt(town.center)) return;
        for (Townsperson person : town.settlement.people) {
            if (!person.spawnPending) continue;
            // If a save happened between entity creation and marking the ledger, do not duplicate it.
            if (level.getEntity(person.id) != null) {
                person.spawnPending = false;
                data.setDirty();
                continue;
            }
            Optional<Boolean> body = ResidentBodies.spawn(level, town, person); // another mod's mob (an envoy)
            if (body.isPresent()) {
                if (body.get()) {
                    person.spawnPending = false;
                    data.setDirty();
                }
                continue;
            }
            BlockPos at = person.post == null ? town.center : BlockPos.of(person.post); // a post keeper stands at it (#2746)
            if (person.post != null && !level.hasChunkAt(at)) continue;
            TownspersonEntity entity = CommonsRegistries.TOWNSPERSON.get().create(level);
            if (entity == null) continue;
            if (town.settlement.crew.arrivals().contains(person.id)) {
                // Do not spawn a new resident inside the Charter or a roof over it.
                BlockPos landing = CampInvitations.landing(level, town.center);
                if (landing == null) continue;
                at = landing;
            }
            entity.setVillage(town.village);
            if (person.specialist != null) {
                ResourceLocation id = ResourceLocation.tryParse(person.specialist);
                ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
                if (def == null) continue;
                entity.become(id, def, town.center);
                person.profession = def.profession().orElse(null);
            } else {
                if (person.post != null) entity.keepPost(at);
                else entity.setHome(town.center);
                entity.setOutfit(person.profession);
                entity.setChild(person.isChild(town.settlement.day));
                entity.setSpecies(TownFolk.species(level.getServer(), town, person));
            }
            entity.setUUID(person.id);
            entity.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            if (level.addFreshEntity(entity)) {
                if (person.bed != null) entity.setBed(BlockPos.of(person.bed));
                person.spawnPending = false;
                data.setDirty();
            }
        }
    }

    /** Loaded townspeople wear the trade the ledger gave them today (specialists keep their own skins), and grow up. */
    static void dress(ServerLevel level, SettlementData.Town town) {
        for (Townsperson person : town.settlement.people) {
            if (person.isSpecialist()) continue;
            if (level.getEntity(person.id) instanceof TownspersonEntity entity) {
                entity.setOutfit(person.profession);
                entity.setChild(person.isChild(town.settlement.day)); // comes of age at dawn
                entity.setSpecies(TownFolk.species(level.getServer(), town, person));
            }
        }
    }

    /** Sends a town's migrant of the day ({@code Settlement.DayReport#migrant}) on to the best town in reach; package-private for MigrationGameTest (#2938). */
    static void migrate(ServerLevel level, SettlementData data, SettlementData.Town from, UUID id) {
        if (!(level.getEntity(id) instanceof TownspersonEntity entity) || entity.keepsPost()) return; // a post is kept
        List<Migration.Place> places = new ArrayList<>();
        for (SettlementData.Town town : data.towns()) {
            if (town.dimension.equals(from.dimension)) places.add(place(town));
        }
        if (entity.isMigrating()) return;
        Set<UUID> rail = new java.util.HashSet<>();
        for (var link : data.links()) {
            if (link.built != com.cybersicilian.exile_commons.town.Transport.Kind.TRAIN || !link.inRange()) continue;
            UUID other = link.a.equals(from.settlement.id) ? link.b
                    : link.b.equals(from.settlement.id) ? link.a : null;
            if (other != null && from.settlement.features.contains("train_station")
                    && data.town(other).map(t -> t.settlement.features.contains("train_station")).orElse(false)) rail.add(other);
        }
        Migration.destination(place(from), places, rail, Migration.ties, p -> CountingHouse.local()
                ? from.finance.recruitment.preference(id, p.id(), level.getDayTime() / 24_000L) : 0)
                .flatMap(p -> data.town(p.id()))
                .ifPresent(to -> {
                    from.settlement.person(id).ifPresent(p -> {
                        TownTongues.ensurePerson(level, from, p);
                        TownEvents.setsOut(from.settlement, p, to.settlement);
                    });
                    entity.migrateTo(to.settlement.id);
                });
    }

    private static Migration.Place place(SettlementData.Town town) {
        return new Migration.Place(town.settlement.id, town.center.getX(), town.center.getZ(),
                town.settlement.averageMood(), town.settlement.freeBedrooms);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        // A townsperson, or a specialist's body from another mod (ResidentBodies); a bound captive is no one's yet.
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof TownspersonEntity t ? t.isBound()
                : !(event.getEntity() instanceof net.minecraft.world.entity.Mob m && ResidentBodies.isBody(m))) return;
        net.minecraft.world.entity.LivingEntity entity = event.getEntity();
        SettlementData data = SettlementData.get(level.getServer());
        for (SettlementData.Town town : data.towns()) {
            Optional<Townsperson> removed = town.settlement.remove(entity.getUUID());
            if (removed.isPresent()) {
                Townsperson person = removed.get();
                town.settlement.counterClosed.accept(person);
                if (person.specialist != null) town.specialistReturnDay.put(person.specialist, town.settlement.day + 3);
                if (town.contains(level, entity.blockPosition())) town.settlement.mourn();   // a death in town (#2937)
                data.setDirty();
                return;
            }
        }
    }

    /** A town keeps its own ground by tier; this keeps its claim in step with its tier. */
    private static void ensureTownClaim(MinecraftServer server, SettlementData data, SettlementData.Town town, long day) {
        Settlement s = town.settlement;
        ChunkKeeping.Claim own = null;
        for (ChunkKeeping.Claim c : data.claims()) {
            if (!c.outpost && c.town.equals(s.id)) {
                own = c;
            }
        }
        int radius = s.tier.townKeepSide() == 0 ? -1 : s.tier.townKeepRadius;
        if (radius < 0) {
            if (own != null) {
                ChunkKeeping.Claim gone = own;
                level(server, data.claimDimension(gone)).ifPresent(l -> Keeping.release(l, gone.id));
                data.removeClaim(gone);
            }
            return;
        }
        if (own == null) {
            own = new ChunkKeeping.Claim(UUID.randomUUID(), s.id, s.id, false,
                    SectionPos.blockToSectionCoord(town.center.getX()), SectionPos.blockToSectionCoord(town.center.getZ()),
                    radius, day);
            data.addClaim(own, town.dimension);
        }
        own.radius = radius;
    }

    private static void upkeep(MinecraftServer server, SettlementData data) {
        List<ChunkKeeping.Claim> claims = new ArrayList<>(data.claims());
        // Each claim is brought to exactly what it should hold: a paid, unchanged claim forces and releases nothing,
        // one that shrank releases only its lost ring, a lapsed one releases all (#2864).
        Map<ServerLevel, Set<UUID>> live = new java.util.HashMap<>();
        // A town whose day the database runs pays for its own ground there, at its dawn (#2324, the rules crate's
        // `econ::keeping::ground`): here the fee is only checked against its treasury, and no coin moves.
        java.util.function.Predicate<UUID> paidThere =
                id -> data.town(id).filter(t -> Settlement.DAY_RUN.test(t.settlement)).isPresent();
        ChunkKeeping.Purse purse = (payer, copper) -> paidThere.test(payer)
                ? data.town(payer).get().settlement.market.treasury() >= copper : data.pay(payer, copper);
        for (ChunkKeeping.Outcome o : ChunkKeeping.upkeep(claims, purse, serverCap)) {
            ChunkKeeping.Claim c = o.claim();
            boolean keep = o.status() == ChunkKeeping.Status.KEPT || o.status() == ChunkKeeping.Status.WARNED;
            level(server, data.claimDimension(c)).ifPresent(l -> {
                Keeping.apply(l, c, keep);
                live.computeIfAbsent(l, k -> new java.util.HashSet<>()).add(c.id);
            });
            if (o.paid() > 0 && !(!c.outpost && paidThere.test(c.payer))) {
                data.town(c.town).ifPresent(t -> t.settlement.market.addTreasury(o.paid() - o.sunk()));
            }
            if (c.outpost && o.status() != ChunkKeeping.Status.KEPT) {
                ServerPlayer payer = Characters.awake(server, c.payer);
                if (payer != null) {
                    com.cybersicilian.exile_core.cue.Words.letter(payer, "Outpost upkeep", "The keeper",
                            Component.translatable("message.exile_commons.outpost." + o.status().name().toLowerCase(),
                            c.chunkX, c.chunkZ, Coins.format(c.dailyFee())));
                }
            }
        }
        for (ServerLevel l : server.getAllLevels()) {
            Keeping.releaseAllBut(l, live.getOrDefault(l, Set.of()));   // claims removed since their tickets were placed
        }
    }

    static java.util.Optional<ServerLevel> level(MinecraftServer server, String dimension) {
        if (dimension == null) {
            return java.util.Optional.of(server.overworld());
        }
        ResourceKey<net.minecraft.world.level.Level> key =
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimension));
        return java.util.Optional.ofNullable(server.getLevel(key));
    }
}

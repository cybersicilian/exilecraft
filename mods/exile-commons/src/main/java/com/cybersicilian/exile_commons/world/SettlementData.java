package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every settlement, chunk claim and player account, saved with the overworld. The ledgers are plain
 * {@link Settlement}s; this adds where each town is and the save format.
 */
public final class SettlementData extends SavedData {
    private static final String NAME = ExileCommons.MOD_ID + "_settlements";
    /** Blocks from the town hall that count as "in town". */
    public static final int TOWN_RADIUS = TownGround.RADIUS;

    /** A settlement and where it stands. */
    public static final class Town {
        public final Settlement settlement;
        public final String dimension;
        public final BlockPos center;
        // Latest complete room survey. A saved estimate of free bedrooms is not a count of beds.
        int surveyedBeds = -1;
        public int surveyedBeds() { return surveyedBeds; }
        final StoreCount shelves = new StoreCount();
        final FinanceNotices notices = new FinanceNotices();
        final CounterEscrow counterEscrow = new CounterEscrow();
        final TownAnthem anthem = new TownAnthem();
        com.cybersicilian.exile_commons.finance.Exchange finance = new com.cybersicilian.exile_commons.finance.Exchange();
        public final Map<UUID, Long> accounts = new HashMap<>();

        /** A work offer can check today's ledger without exposing the mutable exchange or scanning other towns. */
        public boolean paidShift(UUID person, long day) {
            return finance.paidShift(person, day);
        }

        /** Specialist definition to the first settlement day on which it may return. */
        public final Map<String, Long> specialistReturnDay = new HashMap<>();
        /** Specialist wares sold today ("exile_frontier:peddler#0" to count), and the settlement day they count for. */
        public final Map<String, Integer> waresSold = new HashMap<>();
        /** The world day something last happened in town, by key ("festival", "pet_arrived"), for whoever paces it. */
        public final Map<String, Long> lastDay = new HashMap<>();
        public long waresDay;
        /** The vanilla village type it was founded from ("desert", "snow"), whose accent its folk wear; "" for none. */
        public String village = "";
        /**
         * Whether the town was founded in a faction capital (the Settler or Starwatch city, {@code VillagerConversion}'s
         * one-town structures): it heads its region's settlement road tree like a generated hub (#1686).
         */
        public boolean capital;
        /** The character who set the town's charter down, or null (towns raised by the world, or older saves; #2309). */
        @javax.annotation.Nullable public UUID charteredBy;
        @javax.annotation.Nullable public UUID guildMerchant;
        public String specialty = "";
        /**
         * Whether {@code player}'s character counts as one of the town's own (#2516): the character who chartered it, or
         * a member of their house (docs/companies.md), so a house shares the town its charter holder raised. A town
         * nobody chartered has no player members.
         */
        public boolean member(net.minecraft.server.level.ServerPlayer player) {
            if (charteredBy == null) return false;
            return charteredBy.equals(com.cybersicilian.exile_core.character.Characters.id(player))
                    || com.cybersicilian.exile_core.company.Fellows.housemate(player, charteredBy);
        }

        /** The fixture (Trading Post) of the town's Market Hall, or null ({@link MarketHalls}). */
        @javax.annotation.Nullable public BlockPos marketHall;
        /** A spot inside the town's tavern, as the last room survey found it, or null. */
        @javax.annotation.Nullable public BlockPos tavern;
        /** A pet bed on the town's ground, as the last room survey found it, or null: where a stray comes to (#1181). */
        @javax.annotation.Nullable public BlockPos petBed;
        /** The town's pet, a stray that moved in ({@link TownPets}), or null. Saved. */
        @javax.annotation.Nullable public UUID pet;
        /** Where each trader's shop stands ({@link ShopFronts}). Saved. */
        public final Map<UUID, ShopFronts.Front> shops = new HashMap<>();
        // Normally empty. A store accepted less back than its own withdrawal simulation promised.
        CarryTransfer.Returning returning;
        /** When each trader last looked for a place to put a shop, in game time. Not saved. */
        final Map<UUID, Long> shopLooked = new HashMap<>();
        /** The districts painted from the Command Post (#2442). */
        public final com.cybersicilian.exile.rules.district.Districts districts = new com.cybersicilian.exile.rules.district.Districts();
        /**
         * Where the town's typed rooms lie, as the last room ledger found them (#2440: the post's town layer), each
         * with its floor's box and whether it is a free bedroom. Not saved: the next ledger rebuilds it.
         */
        public volatile java.util.List<PlacedRoom> placedRooms = java.util.List.of();
        /** Each worker's own workroom from the last room survey (TownRooms.ownWorkrooms): their shop's shelves. Not saved. */
        public volatile java.util.Map<java.util.UUID, PlacedRoom> workrooms = java.util.Map.of();

        /**
         * A typed room's interior box ({@code min..max}), its type id, whether it is a bedroom nobody sleeps in, and
         * whose bedroom it is (the townsperson who sleeps there; null for a free bedroom and every room the town
         * holds in common, docs/houses.md § Whose room).
         */
        public record PlacedRoom(String type, BlockPos min, BlockPos max, boolean freeBed, @javax.annotation.Nullable java.util.UUID owner) {
            public PlacedRoom(String type, BlockPos min, BlockPos max, boolean freeBed) { this(type, min, max, freeBed, null); }

            /** True when {@code pos} lies in the room's box. */
            public boolean holds(BlockPos pos) {
                return pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                        && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
            }
        }

        Town(Settlement settlement, String dimension, BlockPos center) {
            this.settlement = settlement;
            settlement.counterClosed=counterEscrow::lostKeeper;
            settlement.retailReceipt=(keeper,copper)-> {
                CountingHouse.retail(this,keeper,copper);
                settlement.person(keeper).ifPresent(person -> ResidentAccounts.dividend(settlement, person, copper));
            };
            this.dimension = dimension;
            this.center = center;
        }

        /**
         * Where visitors set down (D6 follow-up, #2464): the middle of the town's biggest commercial district, else its
         * centre. Travelling merchants stand here and arriving caravans unload here. Only x and z mean anything.
         */
        public BlockPos square() {
            return districts.largest(com.cybersicilian.exile.rules.district.DistrictKind.COMMERCIAL).map(d -> {
                int[] m = d.cells.middle();
                return new BlockPos(m[0], center.getY(), m[1]);
            }).orElse(center);
        }

        /** Where the town is entered: its centre, or a cavern town's mouth ({@link RoadWorks#gate}, #2661). */
        public BlockPos gate() {
            return RoadWorks.gate.apply(this);
        }

        /** How many blocks under its way in the town's hall stands: a cavern town's depth (#2753); 0 on the ground. */
        public int below() {
            return Math.max(0, gate().getY() - center.getY());
        }

        /** Restocks every specialist's wares on a new settlement day. */
        public void rollWares(long day) {
            if (waresDay == day) return;
            waresSold.clear();
            waresDay = day;
        }

        /** The town's ground, grown with its tier (#2977). */
        public int radius() {
            return TownGround.radius(settlement.tier.ordinal());
        }

        public boolean contains(ServerLevel level, BlockPos pos) {
            return level.dimension().location().toString().equals(dimension)
                    && TownGround.inColumn(center.getX(), center.getZ(), pos.getX(), pos.getZ(), radius());
        }
    }

    private final Map<UUID, Town> towns = new LinkedHashMap<>();
    private final Iterable<Town> townView = java.util.Collections.unmodifiableCollection(towns.values());
    /** An outstanding service refusal: the Wayfinder names the first one ({@code Guide}), the refuser repeats it. */
    public record Refusal(UUID town, UUID person, String reason, String detail) {
        /** What the player must do before the resident serves them, in one sentence. */
        public String objective() {
            return switch (reason) {
                case "relationship" -> "Improve your relationship with this resident to " + detail + ", then return.";
                case "town_need" -> "Supply the town with " + detail.replace(':', ' ') + " days of stock, then return.";
                case "objective" -> "Complete " + detail + ", then return.";
                default -> "Resolve the town's request: " + detail + ", then return.";
            };
        }
    }
    private static final int MAX_REFUSALS_PER_PLAYER = 64;
    private final Map<UUID, List<Refusal>> refusals = new HashMap<>();
    private final List<ChunkKeeping.Claim> claims = new ArrayList<>();
    /** Claim id to the dimension its chunks are in. */
    private final Map<UUID, String> claimDimensions = new HashMap<>();
    private long lastDay = -1;
    // Committed with the balances, never advanced by an unfinished asynchronous round.
    long annalCheckpoint;
    /** Progression flags Commons keeps itself, such as "killed/goety" ({@link BossKills}). */
    private final java.util.Set<String> flags = new java.util.TreeSet<>();
    /** Links between towns, by {@link TownLinks#key} (#171). */
    private final Map<String, com.cybersicilian.exile_commons.town.Transport.Link> links = new LinkedHashMap<>();
    private final com.cybersicilian.exile_commons.economy.WorldEconomy economy =
            new com.cybersicilian.exile_commons.economy.WorldEconomy();

    /** The server-wide economy: price level and the census behind it. */
    public com.cybersicilian.exile_commons.economy.WorldEconomy economy() {
        return economy;
    }

    /** Today's census: coin towns hold (treasuries and accounts) and what their people spend in a holding period. */
    public com.cybersicilian.exile_commons.economy.WorldEconomy.Census census(
            java.util.Collection<com.cybersicilian.exile_commons.economy.Commodity> goods, double holdDays) {
        long money = 0;
        double demand = 0;
        for (Town t : towns.values()) {
            money = Math.addExact(money, CounterEscrow.custody(t));
            money = Math.addExact(money, t.settlement.market.treasury());
            for (var p : t.settlement.people) money = Math.addExact(money, p.purse); // townsfolk's own coin
            demand += t.settlement.population()
                    * com.cybersicilian.exile_commons.economy.PriceLevel.dailySpend(goods, t.settlement.tier) * holdDays;
        }
        return new com.cybersicilian.exile_commons.economy.WorldEconomy.Census(money, demand);
    }

    /** A fresh save starts at the base price level (a world loaded earlier in this JVM may have left another). */
    public SettlementData() {
        com.cybersicilian.exile_commons.economy.Market.setPriceLevel(1.0);
    }

    public static SettlementData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SettlementData::new, SettlementData::load, null), NAME);
    }

    public Iterable<Town> towns() {
        return townView;
    }

    record Resident(Town town, Townsperson person) {}
    private Map<UUID, Resident> residents;
    private final TickRoster<Town, Map<UUID, ShopRoster.Kind>> markerShops = new TickRoster<>();

    /** Only for visual hints. Sleep, closures, quests and each viewer's relationship remain live. */
    Map<UUID, ShopRoster.Kind> markerKeepers(ServerLevel level, Town town) {
        return markerShops.get(level.getServer().getTickCount(), town, t -> TownShops.keepers(level, t));
    }

    /** The reeve calls these only for a new card and the matching marked quarry.
     * Like delve testimony, a witnessed fact carries no settlement permission. */
    public static com.cybersicilian.exile_commons.finance.Expeditions.HuntCard huntCard(Town t,UUID actor,long day,int act) {
        if(!t.finance.writs.carries("p"+actor) || !EconomyLink.financeAccess().localEvidence()) return null;
        return t.finance.writs.card(t.finance,"p"+actor,day,act);
    }
    public int attachHunt(UUID townId,UUID actor,long day,int act) {
        if(!EconomyLink.financeAccess().localEvidence()) return 0;
        Town t=towns.get(townId);
        String officer="p"+actor;
        if(t==null || !t.finance.writs.carries(officer)) return 0;
        var draft=t.finance.draft();
        int id=draft.writs.attachHunt(draft,officer,day,act);
        if(id!=0) {
            t.finance=draft;
            setDirty();
        }
        return id;
    }
    public boolean witnessedHunt(UUID townId,UUID actor,int serial,long taken,long day,boolean lastBlow) {
        if(!EconomyLink.financeAccess().localEvidence()) return false;
        Town t=towns.get(townId);
        if(t==null || !t.finance.writs.carries("p"+actor)) return false;
        var draft=t.finance.draft();
        if(!draft.writs.hunted(draft,"p"+actor,serial,taken,day,lastBlow)) return false;
        t.finance=draft;
        setDirty();
        return true;
    }

    /** A result is carried by the character. No public news until they return. */
    public boolean witnessedDelve(UUID actor,long day,boolean rest,boolean prize,boolean kin,boolean testimony) {
        if(!EconomyLink.financeAccess().localEvidence()) return false;
        String officer="p"+actor;
        for(Town town:towns.values()) if(town.finance.writs.carries(officer)) {
            var draft=town.finance.draft();
            if(!draft.writs.witness(draft,officer,day,rest,prize,kin,testimony)) return false;
            town.finance=draft;
            setDirty();
            return true;
        }
        return false;
    }

    /** Only local facts cross the module boundary. Settlement of stores cover
     * remains in custody until the next authoritative treasury close. */
    public void incident(Town town, com.cybersicilian.exile_commons.finance.Perils.Cause cause, long day, long lost) {
        var access=EconomyLink.financeAccess();
        if(town.notices.loss(access,cause,day,lost)) {
            setDirty();
            if(access.writable()) flushFinance();
        }
    }

    /** Only a death notice proves death. Migration never distributes an estate. */
    public void settleInvestor(UUID deceased, UUID heir, boolean player) {
        var access=EconomyLink.financeAccess();
        if(!access.localEvidence()) return;
        boolean any=false;
        for(Town town:towns.values()) any|=town.notices.death(access,town.finance,deceased,heir,player);
        if(any) {
            setDirty();
            if(access.writable()) flushFinance();
        }
    }

    boolean flushFinance() {
        var access=EconomyLink.financeAccess();
        if(!access.writable()) return false;
        var staged=new HashMap<Town,com.cybersicilian.exile_commons.finance.Exchange>();
        var credits=new HashMap<Town,Map<UUID,Long>>();
        for(Town town:towns.values()) {
            if(town.notices.pending()) staged.put(town,town.notices.stage(access,town.finance));
            if(town.counterEscrow.pending()) credits.put(town,town.counterEscrow.credits(access,town));
        }
        if(staged.isEmpty() && credits.isEmpty()) return false;
        EconomyLink.financeAccess().requireSettlement();
        credits.forEach((town,paid)->{
            town.accounts.putAll(paid);
            town.counterEscrow.delivered();
        });
        staged.forEach((t,b)->{
            t.finance=b;
            t.notices.delivered();
        });
        setDirty();
        return true;
    }

    private void rosterChanged() {
        residents = null;
        markerShops.clear();
    }

    private void registerTown(Town town) {
        towns.put(town.settlement.id, town);
        town.settlement.onRosterChange(this::rosterChanged);
        rosterChanged();
    }

    /** Live objects only. Membership changes discard the index immediately, including mid-tick moves.
     * In case of duplicate ids preserve the old first-in-town-order lookup. */
    Optional<Resident> resident(UUID id) {
        if (residents == null) {
            var index = new HashMap<UUID, Resident>();
            for (Town town : towns.values()) {
                for (Townsperson p : town.settlement.people) index.putIfAbsent(p.id, new Resident(town, p));
            }
            residents = index;
        }
        return Optional.ofNullable(residents.get(id));
    }

    public Optional<Town> town(UUID id) {
        return Optional.ofNullable(towns.get(id));
    }

    public List<Refusal> refusals(UUID player) {
        return List.copyOf(refusals.getOrDefault(player, List.of()));
    }

    public void recordRefusal(UUID player, UUID town, UUID person, String reason, String detail) {
        List<Refusal> entries = refusals.computeIfAbsent(player, ignored -> new ArrayList<>());
        Refusal entry = new Refusal(town, person, reason, detail);
        entries.removeIf(old -> old.town().equals(town) && old.person().equals(person));
        entries.add(entry);
        if (entries.size() > MAX_REFUSALS_PER_PLAYER) entries.remove(0);
        setDirty();
    }

    /** Remove a person's old objective after they agree to serve this player. */
    public void clearRefusal(UUID player, UUID town, UUID person) {
        List<Refusal> entries = refusals.get(player);
        if (entries != null && entries.removeIf(old -> old.town().equals(town) && old.person().equals(person))) {
            if (entries.isEmpty()) refusals.remove(player);
            setDirty();
        }
    }

    public Optional<Town> townAt(ServerLevel level, BlockPos pos) {
        return towns.values().stream().filter(t -> t.contains(level, pos))
                .min(Comparator.comparingDouble(t -> t.center.distSqr(pos)));
    }

    public Optional<Town> nearest(ServerLevel level, BlockPos pos, double maxBlocks) {
        String dim = level.dimension().location().toString();
        return towns.values().stream().filter(t -> t.dimension.equals(dim))
                .filter(t -> t.center.distSqr(pos) <= maxBlocks * maxBlocks)
                .min(Comparator.comparingDouble(t -> t.center.distSqr(pos)));
    }

    public Town found(ServerLevel level, BlockPos center, String name) {
        Settlement s = new Settlement(UUID.randomUUID(), name, 0);
        Town t = new Town(s, level.dimension().location().toString(), center.immutable());
        registerTown(t);
        setDirty();
        TrophyWard.mountHanging(level, t); // trophies already hanging ward the new town (#367)
        PostKeepers.claim(level, t); // the dimension's first town takes on the post keepers who had none (#2746)
        return t;
    }

    /**
     * Takes a town off the books, and nothing else of it: for GameTests, whose finished towns linger in the test world
     * and crowd a test that needs its ground to itself (#2917). Never called in play.
     */
    public void forget(UUID town) {
        Town removed = towns.remove(town);
        if (removed == null) return;
        removed.settlement.onRosterChange(() -> {});
        rosterChanged();
        setDirty();
    }

    public List<ChunkKeeping.Claim> claims() {
        return claims;
    }

    public String claimDimension(ChunkKeeping.Claim c) {
        return claimDimensions.get(c.id);
    }

    public void addClaim(ChunkKeeping.Claim c, String dimension) {
        claims.add(c);
        claimDimensions.put(c.id, dimension);
        setDirty();
    }

    public void removeClaim(ChunkKeeping.Claim c) {
        claims.remove(c);
        claimDimensions.remove(c.id);
        setDirty();
    }

    public void deposit(Town town, UUID player, long copper) {
        town.accounts.merge(player, copper, Long::sum);
        setDirty();
    }

    public long balance(Town town, UUID player) {
        return town.accounts.getOrDefault(player, 0L);
    }

    /** Takes from an account (a player's at a town, or the town's own treasury when payer is the town). */
    public boolean pay(UUID payer, long copper) {
        Town own = towns.get(payer);
        if (own != null) {
            if (own.settlement.market.treasury() < copper) {
                return false;
            }
            own.settlement.market.addTreasury(-copper);
            setDirty();
            return true;
        }
        for (Town t : towns.values()) {
            long have = t.accounts.getOrDefault(payer, 0L);
            if (have >= copper) {
                t.accounts.put(payer, have - copper);
                setDirty();
                return true;
            }
        }
        return false;
    }

    /** Every link between towns, built or still a trail; {@code inRange()} says whether it carries anything yet. */
    public java.util.Collection<com.cybersicilian.exile_commons.town.Transport.Link> links() {
        return java.util.Collections.unmodifiableCollection(links.values());
    }

    /** Puts a link on the books as it stands: for GameTests that need two towns joined without a day's survey. Never called in play. */
    void link(com.cybersicilian.exile_commons.town.Transport.Link link) {
        links.put(TownLinks.key(link.a, link.b), link);
        setDirty();
    }

    /** Takes a link off the books (a GameTest's own, with {@link #link}). */
    void unlink(java.util.UUID a, java.util.UUID b) {
        if (links.remove(TownLinks.key(a, b)) != null) setDirty();
    }

    /** The daily link step (open, plan, build), from {@link DailyTick}. */
    void stepLinks() {
        stepLinks(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer());
    }

    /** The daily link step (open, plan, build) with explicit server context. */
    void stepLinks(@javax.annotation.Nullable net.minecraft.server.MinecraftServer server) {
        stepLinks(server,-1);
    }

    void stepLinks(@javax.annotation.Nullable net.minecraft.server.MinecraftServer server,long day) {
        TownLinks.step(server, this, links,day);
        setDirty();
    }

    public boolean hasFlag(String flag) {
        return flags.contains(flag);
    }

    /** Sets a flag; true when it is new. */
    public boolean setFlag(String flag) {
        boolean added = flags.add(flag);
        if (added) setDirty();
        return added;
    }

    /** Clears a flag; true when it was set. For GameTests that set a world flag and must not leak it (#2850). */
    public boolean clearFlag(String flag) {
        boolean removed = flags.remove(flag);
        if (removed) setDirty();
        return removed;
    }

    public long lastDay() {
        return lastDay;
    }

    public void setLastDay(long day) {
        lastDay = day;
        setDirty();
    }

    // --- save format ---

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Town t : towns.values()) {
            list.add(writeTown(t));
        }
        tag.put("towns", list);
        ListTag refusalList = new ListTag();
        refusals.forEach((player, entries) -> entries.forEach(entry -> {
            CompoundTag refusal = new CompoundTag();
            refusal.putUUID("player", player);
            refusal.putUUID("town", entry.town());
            refusal.putUUID("person", entry.person());
            refusal.putString("reason", entry.reason());
            refusal.putString("detail", entry.detail());
            refusalList.add(refusal);
        }));
        tag.put("refusals", refusalList);
        ListTag cl = new ListTag();
        for (ChunkKeeping.Claim c : claims) {
            CompoundTag ct = new CompoundTag();
            ct.putUUID("id", c.id);
            ct.putUUID("town", c.town);
            ct.putUUID("payer", c.payer);
            ct.putBoolean("outpost", c.outpost);
            ct.putInt("x", c.chunkX);
            ct.putInt("z", c.chunkZ);
            ct.putInt("radius", c.radius);
            ct.putLong("placed", c.placedDay);
            ct.putInt("missed", c.missedDays);
            ct.putBoolean("keeper", c.keeperPresent);
            ct.putBoolean("keepRequested", c.keepRequested);
            ct.putString("dim", claimDimensions.getOrDefault(c.id, "minecraft:overworld"));
            cl.add(ct);
        }
        tag.put("claims", cl);
        tag.put("links", TownLinks.write(links));
        tag.putLong("lastDay", lastDay);
        if (annalCheckpoint > 0) tag.putLong("annalCheckpoint", annalCheckpoint);
        ListTag flagList = new ListTag();
        flags.forEach(f -> flagList.add(StringTag.valueOf(f)));
        tag.put("flags", flagList);
        tag.put("economy", writeEconomy(economy));
        return tag;
    }

    private static SettlementData load(CompoundTag tag, HolderLookup.Provider registries) {
        SettlementData d = new SettlementData();
        for (Tag raw : tag.getList("refusals", Tag.TAG_COMPOUND)) {
            CompoundTag refusal = (CompoundTag) raw;
            if (refusal.hasUUID("player") && refusal.hasUUID("town") && refusal.hasUUID("person")) {
                d.recordRefusal(refusal.getUUID("player"), refusal.getUUID("town"), refusal.getUUID("person"),
                        refusal.getString("reason"), refusal.getString("detail"));
            }
        }
        for (Tag raw : tag.getList("towns", Tag.TAG_COMPOUND)) {
            Town t = readTown((CompoundTag) raw);
            d.registerTown(t);
        }
        for (Tag raw : tag.getList("claims", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) raw;
            ChunkKeeping.Claim c = new ChunkKeeping.Claim(ct.getUUID("id"), ct.getUUID("town"), ct.getUUID("payer"),
                    ct.getBoolean("outpost"), ct.getInt("x"), ct.getInt("z"), ct.getInt("radius"), ct.getLong("placed"));
            c.missedDays = ct.getInt("missed");
            c.keeperPresent = ct.getBoolean("keeper");
            c.keepRequested = ct.getBoolean("keepRequested");
            d.claims.add(c);
            d.claimDimensions.put(c.id, ct.getString("dim"));
        }
        TownLinks.read(tag.getList("links", Tag.TAG_COMPOUND), d.links);
        d.lastDay = tag.getLong("lastDay");
        d.annalCheckpoint = tag.getLong("annalCheckpoint");
        for (Tag f : tag.getList("flags", Tag.TAG_STRING)) d.flags.add(f.getAsString());
        readEconomy(tag.getCompound("economy"), d.economy);
        return d;
    }

    private static CompoundTag writeEconomy(com.cybersicilian.exile_commons.economy.WorldEconomy e) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("level", e.level());
        ListTag history = new ListTag();
        e.history().forEach(v -> history.add(net.minecraft.nbt.DoubleTag.valueOf(v)));
        tag.put("history", history);
        ListTag holders = new ListTag();
        e.holders().forEach((id, h) -> {
            CompoundTag ht = new CompoundTag();
            ht.putUUID("id", id);
            ht.putLong("purse", h.purse());
            ht.putInt("level", h.characterLevel());
            ht.putLong("seen", h.lastSeenDay());
            holders.add(ht);
        });
        tag.put("holders", holders);
        return tag;
    }

    /** Reads the economy (absent in older saves: level 1, nobody seen) and sets the markets' price level. */
    private static void readEconomy(CompoundTag tag, com.cybersicilian.exile_commons.economy.WorldEconomy e) {
        e.setLevel(tag.contains("level") ? tag.getDouble("level") : 1.0);
        List<Double> history = new ArrayList<>();
        for (Tag raw : tag.getList("history", Tag.TAG_DOUBLE)) history.add(((net.minecraft.nbt.DoubleTag) raw).getAsDouble());
        e.restoreHistory(history);
        for (Tag raw : tag.getList("holders", Tag.TAG_COMPOUND)) {
            CompoundTag ht = (CompoundTag) raw;
            if (ht.hasUUID("id")) e.see(ht.getUUID("id"), ht.getLong("purse"), ht.getInt("level"), ht.getLong("seen"));
        }
        com.cybersicilian.exile_commons.economy.Market.setPriceLevel(e.level());
    }

    private static CompoundTag writeTown(Town t) {
        Settlement s = t.settlement;
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", s.id);
        tag.putString("name", s.name);
        tag.putString("dim", t.dimension);
        tag.putLong("center", t.center.asLong());
        if (!t.village.isEmpty()) tag.putString("village", t.village);
        if (t.capital) tag.putBoolean("capital", true);
        if (t.marketHall != null) tag.putLong("marketHall", t.marketHall.asLong());
        if (!t.shops.isEmpty()) tag.put("shops", ShopFronts.save(t.shops));
        if (t.returning != null) tag.put("shipmentReturn", t.returning.save());
        if (t.guildMerchant != null) tag.putUUID("guildMerchant", t.guildMerchant);
        if (!t.specialty.isEmpty()) tag.putString("specialty", t.specialty);
        if (t.charteredBy != null) tag.putUUID("charteredBy", t.charteredBy);
        if (t.tavern != null) tag.putLong("tavern", t.tavern.asLong());
        tag.putLong("treasury", s.market.treasury());
        tag.putInt("freeBedrooms", s.freeBedrooms);
        tag.putInt("freeBeds", s.freeBeds);
        tag.putDouble("safety", s.safety);
        tag.putDouble("community", s.community);
        tag.putString("tier", s.tier.name());
        tag.putLong("day", s.day);
        CompoundTag stock = new CompoundTag();
        s.market.stockView().forEach(stock::putDouble);
        tag.put("stock", stock);
        t.shelves.write(tag);
        CompoundTag rooms = new CompoundTag();
        s.rooms.forEach((k, v) -> rooms.putInt(k.id(), v));
        tag.put("rooms", rooms);
        ListTag features = new ListTag();
        s.features.forEach(f -> features.add(StringTag.valueOf(f)));
        tag.put("features", features);
        CompoundTag accounts = new CompoundTag();
        t.accounts.forEach((k, v) -> accounts.putLong(k.toString(), v));
        tag.put("accounts", accounts);
        t.counterEscrow.write(tag);
        t.anthem.write(tag);
        if (t.notices.pending()) tag.putByteArray("financeNotices", t.notices.save());
        tag.putByteArray("finance", t.finance.save().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        CompoundTag returns = new CompoundTag();
        t.specialistReturnDay.forEach(returns::putLong);
        tag.put("specialistReturns", returns);
        if (t.pet != null) tag.putUUID("pet", t.pet);
        if (!t.lastDay.isEmpty()) {
            CompoundTag last = new CompoundTag();
            t.lastDay.forEach(last::putLong);
            tag.put("lastDay", last);
        }
        CompoundTag sold = new CompoundTag();
        t.waresSold.forEach(sold::putInt);
        tag.put("waresSold", sold);
        tag.putLong("waresDay", t.waresDay);
        ListTag sites = new ListTag();
        s.workSites.forEach(w -> sites.add(StringTag.valueOf(w)));
        tag.put("workSites", sites);
        ListTag biomes = new ListTag();
        s.biomes.forEach(b -> biomes.add(StringTag.valueOf(b)));
        tag.put("biomes", biomes);
        ListTag people = new ListTag();
        for (Townsperson p : s.people) people.add(savePerson(p));
        tag.put("people", people);
        ListTag trophies = new ListTag();
        s.ward.all().forEach((pos, species) -> {
            CompoundTag tt = new CompoundTag();
            tt.putLong("pos", BlockPos.asLong(pos.x(), pos.y(), pos.z()));
            tt.putString("species", species);
            trophies.add(tt);
        });
        tag.put("trophies", trophies);
        ListTag exhibited = new ListTag();
        s.exhibited.forEach(sp -> exhibited.add(StringTag.valueOf(sp)));
        tag.put("exhibited", exhibited);
        if (!s.keeps.isEmpty()) { // keep levels set from a Command Post (#1926)
            CompoundTag keeps = new CompoundTag();
            s.keeps.forEach(keeps::putInt);
            tag.put("keeps", keeps);
        }
        if (s.crew.revision() != 0) tag.put("crew", com.cybersicilian.exile_commons.town.TownJobs.saveCrew(s.crew));
        if (!s.jobs.isEmpty()) tag.put("jobs", com.cybersicilian.exile_commons.town.TownJobs.save(s.jobs)); // the keeper's job book
        if (s.homeTongue != null && !s.homeTongue.isEmpty()) tag.putString("homeTongue", s.homeTongue);
        Map<String, Integer> shortDays = com.cybersicilian.exile_commons.economy.TownWants.shortDays(s);
        if (!shortDays.isEmpty()) { // the days each good has gone short, so the count survives a restart (#2862)
            CompoundTag sd = new CompoundTag();
            shortDays.forEach(sd::putInt);
            tag.put("shortDays", sd);
            tag.putLong("shortOn", com.cybersicilian.exile_commons.economy.TownWants.shortOn(s));
        }
        ListTag folk = new ListTag();
        s.folk.forEach(f -> {
            CompoundTag ft = new CompoundTag();
            ft.putString("species", f.species());
            ft.putInt("percent", f.percent());
            folk.add(ft);
        });
        tag.put("folk", folk);
        if (!t.districts.all().isEmpty()) tag.put("districts", com.cybersicilian.exile_commons.town.TownDistricts.save(t.districts));
        CompoundTag rb = new CompoundTag();
        rb.putLongArray("derelicts", s.rebuilding.derelicts.stream().mapToLong(Long::longValue).toArray());
        rb.putLongArray("plots", s.rebuilding.plots.stream().mapToLong(Long::longValue).toArray());
        long[] jobs = new long[s.rebuilding.pending.size() * 2];
        for (int i = 0; i < s.rebuilding.pending.size(); i++) {
            jobs[2 * i] = s.rebuilding.pending.get(i).kind().ordinal();
            jobs[2 * i + 1] = s.rebuilding.pending.get(i).site();
        }
        rb.putLongArray("pending", jobs);
        rb.putLongArray("current", s.rebuilding.progress());
        tag.put("rebuilding", rb);
        return tag;
    }

    private static Town readTown(CompoundTag tag) {
        Settlement s = new Settlement(tag.getUUID("id"), tag.getString("name"), tag.getLong("treasury"));
        s.freeBedrooms = tag.getInt("freeBedrooms");
        s.freeBeds = tag.contains("freeBeds") ? tag.getInt("freeBeds") : s.freeBedrooms;
        CompoundTag rb = tag.getCompound("rebuilding");
        for (long d : rb.getLongArray("derelicts")) s.rebuilding.derelicts.add(d);
        for (long d : rb.getLongArray("plots")) s.rebuilding.plots.add(d);
        long[] jobs = rb.getLongArray("pending");
        var kinds = com.cybersicilian.exile_commons.town.Rebuilding.Kind.values();
        for (int i = 0; i + 1 < jobs.length; i += 2) {
            if (jobs[i] >= 0 && jobs[i] < kinds.length) {
                s.rebuilding.pending.add(new com.cybersicilian.exile_commons.town.Rebuilding.Job(kinds[(int) jobs[i]], jobs[i + 1]));
            }
        }
        s.rebuilding.restore(rb.getLongArray("current"));
        s.safety = tag.getDouble("safety");
        s.community = tag.getDouble("community");
        try {
            s.tier = Tier.valueOf(tag.getString("tier"));
        } catch (IllegalArgumentException e) {
            s.tier = Tier.HAMLET;
        }
        s.day = tag.getLong("day");
        CompoundTag stock = tag.getCompound("stock");
        for (String k : stock.getAllKeys()) s.market.setStock(k, stock.getDouble(k));
        CompoundTag rooms = tag.getCompound("rooms");
        for (String k : rooms.getAllKeys()) {
            RoomType type = RoomType.byId(k);
            if (type != null) s.rooms.put(type, rooms.getInt(k));
        }
        for (Tag f : tag.getList("features", Tag.TAG_STRING)) s.features.add(f.getAsString());
        Town t = new Town(s, tag.getString("dim"), BlockPos.of(tag.getLong("center")));
        t.shelves.read(tag);
        t.village = tag.getString("village");
        t.capital = tag.getBoolean("capital");
        if (tag.contains("marketHall")) t.marketHall = BlockPos.of(tag.getLong("marketHall"));
        ShopFronts.load(ShopFronts.read(tag), t.shops);
        if (tag.contains("shipmentReturn")) t.returning = CarryTransfer.Returning.load(tag.getCompound("shipmentReturn"));
        if (tag.hasUUID("guildMerchant")) t.guildMerchant = tag.getUUID("guildMerchant");
        t.specialty = tag.getString("specialty");
        if (tag.hasUUID("charteredBy")) t.charteredBy = tag.getUUID("charteredBy");
        if (tag.contains("tavern")) t.tavern = BlockPos.of(tag.getLong("tavern"));
        t.counterEscrow.read(tag);
        t.anthem.read(tag);
        if (tag.contains("financeNotices")) t.notices.restore(tag.getByteArray("financeNotices"));
        if (tag.contains("finance")) t.finance = com.cybersicilian.exile_commons.finance.Exchange.load(
                new String(tag.getByteArray("finance"), java.nio.charset.StandardCharsets.UTF_8));
        CompoundTag accounts = tag.getCompound("accounts");
        for (String k : accounts.getAllKeys()) t.accounts.put(UUID.fromString(k), accounts.getLong(k));
        CompoundTag returns = tag.getCompound("specialistReturns");
        for (String k : returns.getAllKeys()) t.specialistReturnDay.put(k, returns.getLong(k));
        if (tag.hasUUID("pet")) t.pet = tag.getUUID("pet");
        CompoundTag last = tag.getCompound("lastDay");
        for (String k : last.getAllKeys()) t.lastDay.put(k, last.getLong(k));
        CompoundTag sold = tag.getCompound("waresSold");
        for (String k : sold.getAllKeys()) t.waresSold.put(k, sold.getInt(k));
        t.waresDay = tag.getLong("waresDay");
        for (Tag w : tag.getList("workSites", Tag.TAG_STRING)) s.workSites.add(w.getAsString());
        for (Tag b : tag.getList("biomes", Tag.TAG_STRING)) s.biomes.add(b.getAsString());
        for (Tag raw : tag.getList("people", Tag.TAG_COMPOUND)) {
            Townsperson person = loadPerson((CompoundTag) raw);
            // Add missing background slots on old saves. Never rewrite recorded levels, even at zero XP.
            if (!person.isChild(s.day)) person.skills.prepare(person.skillXp);
            s.people.add(person);
        }
        for (Tag raw : tag.getList("trophies", Tag.TAG_COMPOUND)) {
            CompoundTag tt = (CompoundTag) raw;
            BlockPos at = BlockPos.of(tt.getLong("pos"));
            s.ward.mount(tt.getString("species"), new Pos(at.getX(), at.getY(), at.getZ()));
        }
        for (Tag sp : tag.getList("exhibited", Tag.TAG_STRING)) s.exhibited.add(sp.getAsString());
        CompoundTag keeps = tag.getCompound("keeps");
        for (String good : keeps.getAllKeys()) s.setKeep(good, keeps.getInt(good));
        com.cybersicilian.exile_commons.town.TownJobs.load(tag.getCompound("jobs"), s.jobs);
        com.cybersicilian.exile_commons.town.TownJobs.loadCrew(tag.getCompound("crew"), s.crew);
        for (Tag f : tag.getList("folk", Tag.TAG_COMPOUND)) {
            CompoundTag ft = (CompoundTag) f;
            s.folk.add(new com.cybersicilian.exile.rules.character.Folk.Share(ft.getString("species"), ft.getInt("percent")));
        }
        com.cybersicilian.exile_commons.town.TownDistricts.load(tag.getList("districts", Tag.TAG_COMPOUND), t.districts);
        CompoundTag shortDays = tag.getCompound("shortDays");
        if (!shortDays.isEmpty()) {
            Map<String, Integer> days = new HashMap<>();
            for (String good : shortDays.getAllKeys()) days.put(good, shortDays.getInt(good));
            com.cybersicilian.exile_commons.economy.TownWants.restoreShort(s, days, tag.getLong("shortOn"));
        }
        s.homeTongue = tag.getString("homeTongue");
        return t;
    }

    /** One person as a town's ledger keeps them; also how another mod saves someone on the road between two. */
    public static CompoundTag savePerson(Townsperson p) {
        CompoundTag pt = new CompoundTag();
        pt.putUUID("id", p.id);
        if (p.specialist != null) pt.putString("specialist", p.specialist);
        if (!p.species.isEmpty()) pt.putString("species", p.species);
        if (p.profession != null) pt.putString("profession", p.profession);
        if (p.birthTongue != null && !p.birthTongue.isEmpty()) pt.putString("birthTongue", p.birthTongue);
        if (p.commonFluency >= 0) pt.putDouble("commonFluency", p.commonFluency);
        if (p.voice != null && !p.voice.isEmpty()) pt.putString("voice", p.voice);
        pt.putBoolean("spawnPending", p.spawnPending);
        pt.putBoolean("housed", p.housed);
        if (p.founder) pt.putBoolean("founder", true);
        pt.putDouble("homeValue", p.homeValue);
        if (p.purse > 0) pt.putLong("purse", p.purse);
        if (p.turnover > 0) pt.putDouble("turnover", p.turnover);
        if (p.grownOn > 0) pt.putLong("grownOn", p.grownOn);
        if (!p.ownsBedroom) pt.putBoolean("sharesRoom", true);
        if (p.post != null) pt.putLong("post", p.post);
        if (p.bed != null) pt.putLong("bed", p.bed);
        pt.putDouble("food", p.needs.food);
        pt.putDouble("home", p.needs.home);
        pt.putDouble("work", p.needs.work);
        pt.putDouble("safety", p.needs.safety);
        pt.putDouble("community", p.needs.community);
        pt.putDouble("modifier", p.needs.modifier);
        CompoundTag xp = new CompoundTag();
        var routine = p.routine.save();
        if (routine.day() != Long.MIN_VALUE) {
            pt.putLong("routineDay", routine.day());
            pt.putInt("effort", routine.effort());
            pt.putBoolean("rested", routine.rested());
            pt.putBoolean("visited", routine.visited());
            if (routine.friend() != null) pt.putUUID("friend", routine.friend());
            if (!routine.lesson().isEmpty()) pt.putString("lesson", routine.lesson());
        }
        if (p.workPlan.bits() != 0) pt.putInt("workPlan", p.workPlan.bits());
        p.skillXp.forEach(xp::putLong);
        pt.put("xp", xp);
        CompoundTag rel = new CompoundTag();
        p.relationships.forEach((k, v) -> rel.putInt(k.toString(), v));
        pt.put("rel", rel);
        CompoundTag haggles = new CompoundTag();   // an offence still sour, a fixed-price people's memory (#2280)
        p.haggles.forEach((k, m) -> {
            if (!m.hasAccount() && m.sourBy == 0 && m.fixedUntil < 0 && m.spokeDay < 0 && m.counteredDay < 0) return;
            CompoundTag h = new CompoundTag();
            h.putLong("spoke", m.spokeDay);
            h.putLong("countered", m.counteredDay);
            h.putInt("sourBy", m.sourBy);
            h.putLong("sourUntil", m.sourUntil);
            h.putLong("fixedUntil", m.fixedUntil);
            h.putInt("fixedAsk", m.fixedAsk);
            if (m.hasAccount()) {
                h.putBoolean("helped", m.helped);
                h.putLong("invited", m.invited);
                h.putLong("roundDay", m.roundDay);
                h.putInt("warmth", m.warmth);
                h.putInt("shares", m.shares);
                h.putLong("hundredths", m.hundredths);
                if (m.unfunded > 0) h.putLong("unfunded", m.unfunded);
            }
            haggles.put(k.toString(), h);
        });
        if (!haggles.isEmpty()) pt.put("haggles", haggles);
        if (p.employment != null) pt.put("employment", saveEmployment(p.employment));
        else if (p.stationPaidThrough != Long.MIN_VALUE) pt.putLong("stationPaidThrough", p.stationPaidThrough);
        return pt;
    }

    public static Townsperson loadPerson(CompoundTag pt) {
        Townsperson p = new Townsperson(pt.getUUID("id"), pt.contains("specialist") ? pt.getString("specialist") : null);
        p.species = pt.getString("species");
        p.profession = pt.contains("profession") ? com.cybersicilian.exile_commons.town.Profession.renamed(pt.getString("profession")) : null;
        p.birthTongue = pt.getString("birthTongue");
        p.commonFluency = pt.contains("commonFluency") ? pt.getDouble("commonFluency") : -1.0;
        p.voice = pt.getString("voice");
        p.spawnPending = pt.getBoolean("spawnPending");
        p.housed = pt.getBoolean("housed");
        p.founder = pt.getBoolean("founder");
        p.homeValue = pt.getDouble("homeValue");
        p.purse = pt.getLong("purse");
        p.turnover = pt.getDouble("turnover");
        p.grownOn = pt.getLong("grownOn");
        p.ownsBedroom = !pt.getBoolean("sharesRoom");
        p.post = pt.contains("post") ? pt.getLong("post") : null;
        p.bed = pt.contains("bed") ? pt.getLong("bed") : null;
        p.needs.food = pt.getDouble("food");
        p.needs.home = pt.getDouble("home");
        p.needs.work = pt.getDouble("work");
        p.needs.safety = pt.getDouble("safety");
        p.needs.community = pt.getDouble("community");
        p.needs.modifier = pt.getDouble("modifier"); // other mods' mood offsets, so a load doesn't zero them until dawn
        CompoundTag xp = pt.getCompound("xp");
        if (pt.contains("routineDay")) p.routine.load(new com.cybersicilian.exile_commons.town.WorkerDay.State(
                pt.getLong("routineDay"), pt.getInt("effort"), pt.getBoolean("rested"), pt.getBoolean("visited"),
                pt.hasUUID("friend") ? pt.getUUID("friend") : null, pt.getString("lesson")));
        p.workPlan = new com.cybersicilian.exile.rules.work.job.WorkPlan(pt.getInt("workPlan"));
        for (String k : xp.getAllKeys()) p.skillXp.put(k, xp.getLong(k));
        CompoundTag rel = pt.getCompound("rel");
        for (String k : rel.getAllKeys()) p.relationships.put(UUID.fromString(k), rel.getInt(k));
        CompoundTag haggles = pt.getCompound("haggles");
        for (String k : haggles.getAllKeys()) {
            CompoundTag h = haggles.getCompound(k);
            com.cybersicilian.exile_commons.town.HaggleMemory m = new com.cybersicilian.exile_commons.town.HaggleMemory();
            m.spokeDay = h.getLong("spoke");
            m.counteredDay = h.getLong("countered");
            m.sourBy = h.getInt("sourBy");
            m.sourUntil = h.getLong("sourUntil");
            m.fixedUntil = h.getLong("fixedUntil");
            m.fixedAsk = h.getInt("fixedAsk");
            if (h.contains("roundDay")) {
                m.helped = h.getBoolean("helped");
                m.invited = h.getLong("invited");
                m.roundDay = h.getLong("roundDay");
                m.warmth = h.getInt("warmth");
                m.shares = h.getInt("shares");
                m.hundredths = h.getLong("hundredths");
                m.unfunded = h.getLong("unfunded");
                m.funded();
            }
            p.haggles.put(UUID.fromString(k), m);
        }
        if (pt.contains("employment", Tag.TAG_COMPOUND)) p.employment = loadEmployment(pt.getCompound("employment"));
        else if (pt.contains("stationPaidThrough", Tag.TAG_LONG)) p.stationPaidThrough = pt.getLong("stationPaidThrough");
        return p;
    }

    private static CompoundTag saveEmployment(com.cybersicilian.exile_commons.town.Employment e) {
        CompoundTag t = new CompoundTag();
        t.putLong("station", e.station);
        t.putString("dimension", e.dimension);
        t.putUUID("employer", e.employer);
        t.putLong("paidDay", e.account.paidDay());
        t.putLong("missedDay", e.account.missedDay());
        t.putInt("unpaid", e.account.unpaidStreak());
        return t;
    }

    private static com.cybersicilian.exile_commons.town.Employment loadEmployment(CompoundTag t) {
        return new com.cybersicilian.exile_commons.town.Employment(t.getLong("station"), t.getString("dimension"),
                t.getUUID("employer"), new com.cybersicilian.exile.rules.work.Wages.Account(
                        t.getLong("paidDay"), t.getLong("missedDay"), t.getInt("unpaid")));
    }
}

package com.cybersicilian.exile_commons.world;

import static com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.*;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.house.BedBuilders;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.PropertyPerks;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.AABB;

/** Only player-built bed heads establish a landlord. No player leases, absent bodies or hired workers change hands. */
public final class Tenancies implements PropertyPerks.Residents {
    @FunctionalInterface public interface Housemates {
        boolean introduce(MinecraftServer server, Settlement town, List<UUID> ids, boolean commit);
    }
    private static volatile Housemates contacts = (server, town, ids, commit) -> false;

    public static void housemates(Housemates service) { contacts = service; }

    public static void init() {
        PropertyPerks.install(new Tenancies());
        TenantRepairs.init();
    }

    static BlockPos block(Pos p) { return new BlockPos(p.x(), p.y(), p.z()); }
    static Pos pos(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    static int roomOf(HouseScan.House house, BlockPos bed) {
        if (bed != null) for (int i = 0; i < house.rooms().size(); i++)
            if (house.rooms().get(i).interior().contains(pos(bed))) return i;
        return -1;
    }

    static void say(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("exile_core.property." + key), true);
    }

    static boolean built(ServerLevel level, UUID by, BlockPos bed) {
        return bed != null && LoadedBlockGrid.ready(level, bed) && !Houses.isHomeBed(level, bed)
                && BedBuilders.builder(level, bed).filter(by::equals).isPresent();
    }

    static boolean owns(ServerLevel level, Town town, UUID by, RoomScan.Room room) {
        boolean found = false;
        for (var piece : room.furniture()) {
            if (!"bed".equals(piece.spec().category())) continue;
            var bed = block(piece.pos());
            if (!town.contains(level, bed) || !built(level, by, bed)) return false;
            found = true;
        }
        return found;
    }

    private static boolean available(Town town, Townsperson person, TownspersonEntity e) {
        return person != null && !person.isChild(town.settlement.day) && person.post == null && e.isAlive()
                && !e.isSleeping() && !e.isBaby() && !e.isBound() && !e.keepsPost() && !e.isMigrating()
                && !e.isPassenger() && !HiredHands.serving(e.getServer(), e.getUUID()) && !e.isGuard() && e.getTarget() == null && !e.occupied();
    }

    private static boolean newcomer(Town town, Townsperson person) {
        return !person.housed || person.bed == null || person.livesAtHome(town.settlement.day);
    }

    private static List<TownspersonEntity> candidates(ServerLevel level, Town town, BlockPos at) {
        return level.getEntitiesOfClass(TownspersonEntity.class, new AABB(at).inflate(24), e -> {
            var person = town.settlement.person(e.getUUID()).orElse(null);
            return available(town, person, e) && newcomer(town, person) && !e.showing().on()
                    && e.talkTown(level).orElse(null) == town;
        }).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(at.getCenter()))).toList();
    }

    @Override public boolean chest(ServerPlayer p, BlockPos at, boolean stop, boolean execute) {
        return RentDay.use(p, at, stop, execute);
    }

    @Override public boolean vacancy(ServerLevel level, UUID by, BlockPos sign, BlockPos inside, boolean visit) {
        if (!(level.getBlockEntity(sign) instanceof SignBlockEntity marker) || marker.isWaxed()) return false;
        Town town = SettlementData.get(level.getServer()).townAt(level, inside).orElse(null);
        if (town == null || !town.contains(level, sign) || Settlement.SHUT.test(town.settlement)) return false;
        var house = PropertyPerks.scan(level, inside);
        if (house.frontDoors().stream().noneMatch(d -> block(d).closerThan(sign, 2.5))) return false;
        for (var person : town.settlement.people) if (roomOf(house, TownRooms.bedOf(level, person)) >= 0) return false;
        boolean ready = false;
        for (var room : house.rooms()) {
            if (!HomeScore.bedroomProblems(room).isEmpty()) continue;
            if (!owns(level, town, by, room)) return false;
            for (var f : room.furniture()) if ("bed".equals(f.spec().category())) {
                var bed = block(f.pos());
                if (level.getPoiManager().getInRange(h -> h.is(PoiTypes.HOME), bed, 1, PoiManager.Occupancy.HAS_SPACE)
                        .noneMatch(rec -> bed.equals(rec.getPos()))) return false;
                ready = true;
            }
        }
        if (!ready || !visit) return ready;
        var door = house.frontDoors().stream().map(Tenancies::block).min(Comparator.comparingDouble(sign::distSqr)).orElseThrow();
        for (var e : candidates(level, town, sign)) {
            if (e.distanceToSqr(sign.getCenter()) < 9) continue;
            if (e.getNavigation().moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, 0.85)) break;
        }
        return true;
    }

    @Override public boolean act(ServerPlayer p, Mob target, PropertyPerks.Action action, boolean execute) {
        var level = p.serverLevel();
        if (action == PropertyPerks.Action.BOARD) return boarding(p, execute, contacts);
        if (!(target instanceof TownspersonEntity e) || e.level() != level) return false;
        if (action == PropertyPerks.Action.SHOW) {
            if (e.showing().touring(p)) {
                if (execute) { e.showing().end(); say(p, "end"); }
                return true;
            }
            if (e.showing().on() || !mayTour(p, e)) return false;
            if (execute && !judge(p, e)) { e.showing().tour(p); say(p, "tour"); }
            return true;
        }
        var town = e.talkTown(level).orElse(null);
        var person = e.talkPerson(level).orElse(null);
        var by = Characters.id(p);
        if (town == null || !available(town, person, e) || !person.ownsBedroom || !person.housed
                || !town.contains(level, p.blockPosition()) || Settlement.SHUT.test(town.settlement)
                || !built(level, by, e.bed()) || person.bed == null || person.bed != e.bed().asLong()
                || !town.contains(level, e.bed()) || e.showing().on()) return false;
        if (action == PropertyPerks.Action.MOVE) return relocate(p, town, person, e, execute);
        if (action != PropertyPerks.Action.WAIVE
                || !RentDay.waive(level, town, person.id, by, e.bed(), execute)) return false;
        if (execute) {
            person.feel(by, Relationship.Event.RELIEF);
            SettlementData.get(level.getServer()).setDirty();
            say(p, "holiday");
            ExileXp.awardFirst(p, Skill.named("property"), 5, "rent_holiday:" + level.getDayTime() / 24_000L);
        }
        return true;
    }

    static boolean mayTour(ServerPlayer p, TownspersonEntity e) {
        var level = p.serverLevel();
        var town = e.talkTown(level).orElse(null);
        return town != null && town.contains(level, p.blockPosition()) && !Settlement.SHUT.test(town.settlement)
                && available(town, e.talkPerson(level).orElse(null), e) && ExileSkills.has(p, SHOW_ROUND);
    }

    /** Walk together into one real, free room. Deciding whether to move remains a separate conversation. */
    static boolean judge(ServerPlayer p, TownspersonEntity e) {
        var level = p.serverLevel();
        var town = e.talkTown(level).orElse(null);
        var person = e.talkPerson(level).orElse(null);
        if (town == null || !available(town, person, e) || !town.contains(level, p.blockPosition())) return false;
        var house = PropertyPerks.scan(level, p.blockPosition());
        int j = roomOf(house, p.blockPosition());
        if (j < 0 || roomOf(house, e.blockPosition()) != j || !owns(level, town, Characters.id(p), house.rooms().get(j))) return false;
        var offer = RoomOffers.assess(level, town, house.rooms(), j, person, e.bed()).orElse(null);
        if (offer == null) return false;
        say(p, declines(town, person, e, offer) ? "worse" : "suits");
        ExileXp.awardFirst(p, Skill.named("property"), 4, "show_round");
        return true;
    }

    private static boolean declines(Town town, Townsperson person, TownspersonEntity e, RoomOffers.Offer offer) {
        return RoomOffers.turnsDown(person.livesAtHome(town.settlement.day), person.housed,
                e.bed() != null, offer.value(), person.homeValue);
    }

    /** The old room stays theirs until we have secured an acceptable public bedroom outside the building. */
    static boolean relocate(ServerPlayer p, Town town, Townsperson person, TownspersonEntity e, boolean execute) {
        var level = p.serverLevel();
        var old = PropertyPerks.scan(level, e.bed());
        if (!old.valid()) return false;
        var checked = new java.util.HashSet<Pos>();
        var beds = level.getPoiManager().getInSquare(t -> t.is(PoiTypes.HOME), town.center, town.radius(),
                PoiManager.Occupancy.HAS_SPACE).map(PoiRecord::getPos)
                .filter(b -> town.contains(level, b) && LoadedBlockGrid.ready(level, b) && roomOf(old, b) < 0)
                .filter(b -> town.placedRooms.stream().anyMatch(r -> r.freeBed() && r.owner() == null && r.holds(b)))
                .sorted(Comparator.comparingDouble(e.bed()::distSqr)).toList();
        for (var bed : beds) {
            if (checked.contains(pos(bed)) || Houses.isHomeBed(level, bed) || BedBuilders.builder(level, bed).isPresent()) continue;
            var house = PropertyPerks.scan(level, bed);
            int j = roomOf(house, bed);
            if (j < 0 || roomOf(house, e.bed()) >= 0) continue;
            var room = house.rooms().get(j);
            checked.addAll(room.interior());
            if (room.furniture().stream().anyMatch(f -> "bed".equals(f.spec().category())
                    && BedBuilders.builder(level, block(f.pos())).isPresent())) continue;
            var offer = RoomOffers.assess(level, town, house.rooms(), j, person, e.bed()).orElse(null);
            if (offer == null || declines(town, person, e, offer) || !town.contains(level, offer.bed())) continue;
            if (execute) {
                if (!RoomOffers.reserve(level, offer.bed())) return false;
                RoomOffers.move(level, town, e, person, offer);
                say(p, "moved");
                ExileXp.awardFirst(p, Skill.named("property"), 5, "notice");
            }
            return true;
        }
        return false;
    }

    private record Placement(TownspersonEntity body, Townsperson person, RoomOffers.Offer offer) {}

    /** One ticket in each of four distinct bedrooms. Never convert a child's bed or displace a current occupant. */
    static boolean boarding(ServerPlayer p, boolean execute, Housemates contacts) {
        var level = p.serverLevel();
        var town = SettlementData.get(level.getServer()).townAt(level, p.blockPosition()).orElse(null);
        if (town == null || Settlement.SHUT.test(town.settlement)) return false;
        var house = PropertyPerks.scan(level, p.blockPosition());
        if (house.rooms().size() < 4) return false;
        var by = Characters.id(p);
        var residents = new ArrayList<UUID>();
        var open = new ArrayList<Integer>();
        for (int i = 0; i < house.rooms().size() && residents.size() < 4; i++) {
            var room = house.rooms().get(i);
            if (!HomeScore.bedroomProblems(room).isEmpty() || !owns(level, town, by, room)) continue;
            var sleepers = town.settlement.people.stream().filter(t -> {
                var bed = TownRooms.bedOf(level, t);
                return bed != null && room.interior().contains(pos(bed));
            }).toList();
            if (sleepers.isEmpty()) open.add(i);
            else if (sleepers.size() == 1) {
                var who = sleepers.getFirst();
                if (!who.isChild(town.settlement.day) && who.ownsBedroom && who.post == null
                        && built(level, by, TownRooms.bedOf(level, who))) residents.add(who.id);
            }
        }
        if (residents.size() + open.size() < 4) return false;
        var waiting = candidates(level, town, p.blockPosition());
        var placements = new ArrayList<Placement>();
        for (int i : open) {
            if (residents.size() >= 4) break;
            for (var e : waiting) {
                if (residents.contains(e.getUUID()) || roomOf(house, e.bed()) >= 0) continue;
                var person = e.talkPerson(level).orElseThrow();
                var offer = RoomOffers.assess(level, town, house.rooms(), i, person, e.bed()).orElse(null);
                if (offer == null || declines(town, person, e, offer)) continue;
                placements.add(new Placement(e, person, offer));
                residents.add(person.id);
                break;
            }
        }
        if (residents.size() != 4 || !contacts.introduce(level.getServer(), town.settlement, residents, false)) return false;
        if (!execute) return true;
        var reserved = new ArrayList<BlockPos>();
        for (var next : placements) {
            if (!RoomOffers.reserve(level, next.offer().bed())) {
                reserved.forEach(level.getPoiManager()::release);
                return false;
            }
            reserved.add(next.offer().bed());
        }
        for (var next : placements) RoomOffers.move(level, town, next.body(), next.person(), next.offer());
        contacts.introduce(level.getServer(), town.settlement, residents, true);
        say(p, "full");
        ExileXp.awardFirst(p, Skill.named("property"), 6, "boarding_house");
        return true;
    }
}

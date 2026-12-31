package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_core.house.BedBuilders;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.house.OthersBeds;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Runs a townsperson's {@link DayPlan} in the world. It never paths on its own: it moves the person's restriction
 * (anchor and radius) and the existing goals walk them there, so anything holding MOVE at a higher priority (an
 * order from a command post, fleeing) wins. Work sites and beds come from vanilla's point-of-interest index; a
 * person claims one bed and keeps it. A trade with a vehicle fetches one from the town yard first and wheels it back
 * after ({@link TownVehicles}). At the market hour a shopkeeper stands in the town's Market Hall, if it has one; someone with a {@link TownspersonEntity#haunt} (a drinker's tavern, #1720) spends their waking hours there. Guards keep the watch instead: armed all day, walking the town all night.
 * Someone who keeps a post away from town ({@link TownspersonEntity#keepsPost}, #2746) has the day at the post: work
 * sites and beds within {@link #POST_REACH} of it, the market hour at home, and no hall, haunt or yard errand in town.
 * The hours are the town's own ({@link TownClock}: a cavern town's lamp-day, #2758), and a duty may call someone out of
 * bed ({@link TownClock#CALLED_OUT}). A town gathering ({@link Gatherings}: a wedding, a funeral, #1902) takes the
 * place of the day for those who come, for its hour. Checked every two seconds.
 */
final class FolkDay {
    /** How far from home a person looks for a work site or a bed. */
    static final int SEARCH = 48;
    /** How far from their post a post keeper looks for a work site or a bed, and so goes at most (#2746). */
    static final int POST_REACH = 24;
    private static final int CHECK_TICKS = 40;
    /** How widely the watch walks at night. */
    static final int WATCH_ROAM = 24;

    private final TownspersonEntity person;
    private final int offset;
    @Nullable private BlockPos work;
    private DayPlan.Phase phase;
    private TownAnthem.Voice voice;
    private long workFoundDay = -1;
    /** Whether the vehicle mod's goals that freeze a mob while it draws a cart are gone (they come with joining the level). */
    private boolean accustomed;

    FolkDay(TownspersonEntity person) {
        this.person = person;
        this.offset = DayPlan.offset(person.getUUID());
    }

    void tick(ServerLevel level) {
        if (voice!=null && !voice.sing(level,person)) voice=null;
        if (!accustomed) {
            com.cybersicilian.exile_core.vehicle.Vehicles.accustom(person);
            accustomed = true;
        }
        if ((person.tickCount + offset) % CHECK_TICKS != 0 || person.home() == null) return;
        // Their own town's clock (#2758), not whichever town's ground their home is on, which may be an older town on
        // the same spot (#2917); a post keeper's is the post's, away from town.
        SettlementData.Town own = person.keepsPost() ? null : person.town(level).orElse(null);
        long time = own != null ? TownClock.dayTime(level, own) : TownClock.dayTime(level, person.home());
        DayPlan.Phase now = DayPlan.at(time, offset);
        if (now == DayPlan.Phase.SLEEP && Payroll.nightShift(level,person)) now = DayPlan.Phase.WORK;
        boolean called = TownClock.CALLED_OUT.test(level, person);
        if ((now != DayPlan.Phase.SLEEP || called) && person.isSleeping()) wake();
        if (busy()) return;
        phase = now;
        boolean watch = person.isGuard(), post = person.keepsPost();
        UUID townId = own != null ? own.settlement.id : post ? person.town(level).map(t -> t.settlement.id).orElse(null) : null;
        Optional<Gatherings.Gathering> gathering = Gatherings.at(townId, person.getUUID(), watch || post, now, level.getGameTime());
        if (gathering.isPresent()) {
            gather(gathering.get());
            return;
        }
        int search = post ? POST_REACH : SEARCH;
        marketRoam = 0;
        BlockPos anchor = switch (now) {
            case WORK -> Payroll.station(level, person).or(() -> work(level, search)).orElse(person.home()); // a hired hand's station
            case SLEEP -> watch ? person.home() : bed(level, search).orElseGet(() -> spot(level));
            case MARKET -> post ? person.home() : market(level).orElseGet(() -> spot(level));
            case WAKE, EVENING -> post ? person.home() : Optional.ofNullable(person.bed()).orElseGet(() -> spot(level));
        };
        Optional<BlockPos> hall = watch || post ? Optional.empty() : hall(level, now);
        if (!watch && !post && now != DayPlan.Phase.SLEEP && person.haunt() != null) hall = Optional.of(person.haunt());
        if (hall.isPresent()) anchor = hall.get();
        int roam = hall.isPresent() ? MarketHalls.ROAM
                : now == DayPlan.Phase.MARKET && marketRoam > 0 ? marketRoam
                : now == DayPlan.Phase.WORK && work == null ? DayPlan.roam(DayPlan.Phase.WAKE) : DayPlan.roam(now);
        if (watch) roam = now == DayPlan.Phase.SLEEP ? WATCH_ROAM : Math.max(roam, 8); // the night watch walks the town
        Optional<BlockPos> errand = watch || post ? Optional.empty() : TownVehicles.errand(level, person, now == DayPlan.Phase.WORK);
        if (errand.isPresent()) {
            anchor = errand.get();
            roam = 1;
        }
        person.restrictTo(anchor, roam);
        // A bed, hall or barrow is too small a target for a random walk, especially on the way home from a pit.
        boolean bedtime = now == DayPlan.Phase.SLEEP && !watch && !called && !person.isSleeping() && person.bed() != null;
        if ((bedtime || hall.isPresent() || errand.isPresent()) && !person.isWithinRestriction() && person.getNavigation().isDone()) {
            person.getNavigation().moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5, 0.6);
        }
        holdTools(watch ? DayPlan.Phase.WORK : now);
        if (own!=null && voice==null && own.anthem.learned()) {
            boolean working=now==DayPlan.Phase.WORK && !watch && hall.isEmpty() && errand.isEmpty()
                    && (work!=null || Payroll.station(level,person).isPresent())
                    && anchor.closerToCenterThan(person.position(),5);
            voice=own.anthem.begin(level,person,watch,working);
        }
        if (now == DayPlan.Phase.SLEEP && !watch && !called) trySleep(level);
    }

    /** At a gathering (#1902): stand by its spot, tools put away, and walk there outright from across town. */
    private void gather(Gatherings.Gathering g) {
        if (person.isSleeping()) wake(); // a night gathering (#3346) gets them out of bed
        marketRoam = 0;
        BlockPos at = g.at();
        person.restrictTo(at, g.roam(person.getUUID()));
        if (!person.isWithinRestriction() && person.getNavigation().isDone()) {
            person.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.6);
        }
        holdTools(DayPlan.Phase.EVENING);
    }

    /**
     * This person's own spot round their home when they have no bed to go to. Every townsperson's home is the town's
     * centre, so with one shared anchor the bedless all slept within a block of it, a heap in the hall (Ian,
     * 2026-12-10: "why are all the townsfolk clustering here"). Each stands instead on a ring {@link #SPOT_MIN} to
     * {@link #SPOT_MAX} blocks out, at an angle and distance from their id, on the ground there.
     */
    private BlockPos spot(ServerLevel level) {
        BlockPos home = person.home();
        long h = person.getUUID().getLeastSignificantBits() ^ person.getUUID().getMostSignificantBits();
        double angle = (h & 0xFFFF) / 65536.0 * 2 * Math.PI;
        int r = SPOT_MIN + (int) ((h >>> 16) & 0xFF) % (SPOT_MAX - SPOT_MIN + 1);
        int x = home.getX() + (int) Math.round(Math.cos(angle) * r), z = home.getZ() + (int) Math.round(Math.sin(angle) * r);
        BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        // Under a roof (a hall round the centre) the heightmap is the roof: keep the home's floor there instead.
        return Math.abs(ground.getY() - home.getY()) > 6 ? new BlockPos(x, home.getY(), z) : ground;
    }

    /** How far from home a bedless person's own spot is ({@link #spot}). */
    static final int SPOT_MIN = 4, SPOT_MAX = 12;

    /** How far the market hour's crowd wanders round the commercial district's middle; 0 with no district. */
    private int marketRoam;

    /**
     * The middle of the town's commercial district, on the ground (docs/plans/districts.md § 6, D6, #2448): the market
     * hour gathers there instead of round the person's home. Empty when the town has painted none.
     */
    private Optional<BlockPos> market(ServerLevel level) {
        marketRoam = 0;
        return person.town(level).flatMap(t -> t.districts.largest(com.cybersicilian.exile.rules.district.DistrictKind.COMMERCIAL))
                .map(d -> {
                    marketRoam = com.cybersicilian.exile.rules.district.Districts.roam(d);
                    int[] m = d.cells.middle();
                    return level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            new BlockPos(m[0], 0, m[1]));
                });
    }

    /** The town's Market Hall at the market hour, for a person who keeps shop (#1006). */
    private Optional<BlockPos> hall(ServerLevel level, DayPlan.Phase now) {
        if (now != DayPlan.Phase.MARKET) return Optional.empty();
        return person.town(level).flatMap(t -> t.settlement.person(person.getUUID()).flatMap(p -> MarketHalls.anchor(now, t, p)));
    }

    /** Something with MOVE at a higher priority than the day (an order, fleeing) is running. */
    private boolean busy() {
        return person.goalSelector.getAvailableGoals().stream()
                .anyMatch(g -> g.isRunning() && g.getPriority() <= 1 && g.getFlags().contains(Goal.Flag.MOVE));
    }

    private Optional<BlockPos> work(ServerLevel level, int search) {
        String profession = person.outfit();
        long day = level.getDayTime() / 24000L;
        if (work != null && !level.getPoiManager().getType(work).map(h -> Workplaces.INSTANCE.worksAt(profession, h))
                .orElse(false)) work = null; // broken, or the person changed trade
        if (work == null && workFoundDay != day && !profession.isEmpty()) {
            workFoundDay = day;
            work = level.getPoiManager().findClosest(h -> Workplaces.INSTANCE.worksAt(profession, h), person.home(),
                    search, PoiManager.Occupancy.ANY).orElse(null);
        }
        return Optional.ofNullable(work);
    }

    private Optional<BlockPos> bed(ServerLevel level, int search) {
        BlockPos bed = person.bed();
        if (bed != null && !level.hasChunkAt(bed)) return Optional.empty();
        if (bed != null && (!level.getBlockState(bed).is(BlockTags.BEDS) || Houses.isHomeBed(level, bed))) {
            person.setBed(null);
            bed = null;
        }
        // Every settler sleeps in a bed of their own (Ian, 2026-12-11; docs/houses.md § Whose room). A grown settler
        // takes one only in a room nobody else holds, and never makes do in someone else's room; a child sleeps in any
        // free bed (their parents' room, as a rule). One who grew up in someone else's room moves out when a room frees.
        var town = person.town(level).orElse(null);
        boolean ownRoom = town != null && town.settlement.person(person.getUUID()).map(t -> t.ownsBedroom).orElse(false);
        UUID me = person.getUUID();
        // Moving a camp sleeper to a finished room releases their outdoor cot only after the new claim succeeds.
        if (bed != null && ownRoom && town.settlement.crew.arrivals().contains(me)
                && town.settlement.person(me).map(p -> !p.housed).orElse(false)) {
            BlockPos room = level.getPoiManager().take(h -> h.is(PoiTypes.HOME),
                    (h, p) -> level.hasChunkAt(p) && !Houses.isHomeBed(level, p) && !TownRooms.othersRoom(town, p, me)
                            && town.placedRooms.stream().anyMatch(r -> r.freeBed() && r.holds(p)),
                    person.home(), search).orElse(null);
            if (room != null) {
                person.setBed(room);
                BedBuilders.movedIn(level, room, person);
                return Optional.of(room);
            }
        }
        if (bed != null && ownRoom && TownRooms.othersRoom(town, bed, me)) {
            BlockPos own = level.getPoiManager().take(h -> h.is(PoiTypes.HOME),
                    (h, p) -> !Houses.isHomeBed(level, p) && !TownRooms.othersRoom(town, p, me), person.home(), search).orElse(null);
            if (own != null) {
                person.setBed(own);
                BedBuilders.movedIn(level, own, person);
                return Optional.of(own);
            }
        }
        if (bed == null) {
            bed = level.getPoiManager().take(h -> h.is(PoiTypes.HOME),
                    (h, p) -> !Houses.isHomeBed(level, p) && !(ownRoom && TownRooms.othersRoom(town, p, me)), person.home(), search).orElse(null);
            if (bed != null) {
                person.setBed(bed);
                BedBuilders.movedIn(level, bed, person);   // a house a player built: its builder trains Property (#3016)
            }
        }
        return Optional.ofNullable(bed);
    }

    private void trySleep(ServerLevel level) {
        BlockPos bed = person.bed();
        if (bed == null || person.isSleeping() || person.distanceToSqr(bed.getCenter()) > 2.5 * 2.5) return;
        BlockState state = level.getBlockState(bed);
        if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.OCCUPIED)) return;
        person.getNavigation().stop();
        person.startSleeping(bed);
        OthersBeds.sleptIn(level, bed);
        person.goalSelector.disableControlFlag(Goal.Flag.MOVE);
        person.goalSelector.disableControlFlag(Goal.Flag.LOOK);
    }

    private void wake() {
        person.stopSleeping();
        person.goalSelector.enableControlFlag(Goal.Flag.MOVE);
        person.goalSelector.enableControlFlag(Goal.Flag.LOOK);
    }

    /** Work hours: the profession's item in hand. Off hours: put it away (never touching anything else held). */
    private void holdTools(DayPlan.Phase now) {
        Optional<Item> tool = Workplaces.INSTANCE.held(person.outfit());
        ItemStack hand = person.getMainHandItem();
        if (now == DayPlan.Phase.WORK && tool.isPresent() && hand.isEmpty()) {
            person.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool.get()));
        } else if (now != DayPlan.Phase.WORK && tool.isPresent() && hand.is(tool.get())) {
            person.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    DayPlan.Phase phase() {
        return phase;
    }
}

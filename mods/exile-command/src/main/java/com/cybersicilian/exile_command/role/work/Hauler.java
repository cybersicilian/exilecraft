package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreTurrets;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Keeps the town's things where they belong, in this order: what lies loose about the town (a fight's drops, a
 * blast's rubble) goes home into the stores; what a station's out crate holds goes there too; and an in crate with a
 * lid sample gets topped up to a stack of it from the stores (docs/station-work.md, #691), after whatever its station's
 * next step is short of: the rest of one batch, every input of a multi-input order (#2809), each want's whole count in
 * one trip with its ghost shown over the station as the hauler sets off (#2813), and every want of one station in
 * the same trip, of as many kinds as each takes (bowls and pots for one kiln, #2824). A gem bead as the sample keeps
 * a worker's wages stocked. A turret whose card says "fed" (#1924) has the container touching it kept in rounds, before
 * any crate. What doesn't fit is set down and marked, so no hauler picks it up again.
 */
public final class Hauler extends Work {
    /** How far from itself it notices loose items. */
    public static final int RANGE = 24;
    /**
     * How far from itself it looks for its own town's crates and fed turrets: as far as builders fetch, so a workshop
     * or a gun across town is stocked like one by the hall.
     */
    public static final int CRATES = 64;
    /** The drop-off's stores: this far round home (or the town's centre). */
    public static final int STORES = 24;
    /** The stores right at the drop-off, filled before any further out (#784). */
    public static final int NEAR_STORES = 4;
    public static final String UNSTORED = "exile_command.unstored";
    /** A vanished hauler cannot keep a crate or bundle reserved across a reload or in a different dimension. */
    private static final java.util.Map<Hauler, Boolean> CLAIMED = new java.util.WeakHashMap<>();

    private boolean taken(@Nullable ItemEntity loose, @Nullable BlockPos box) {
        for (var hand : CLAIMED.keySet()) {
            if (hand == this || hand.mob.level() != mob.level() || !hand.mob.isAlive() || hand.mob.isRemoved()) continue;
            if (loose != null && hand.target == loose || box != null && box.equals(hand.crate)) return true;
        }
        return false;
    }
    /**
     * Fed turrets' crates whose rounds only the crate itself held among the stores (it stands in their reach), by the
     * game time to try again: a trip there would carry its own rounds round in a circle.
     */
    private static final java.util.Map<BlockPos, Long> SELF_FED = new java.util.HashMap<>();
    static final int SELF_FED_WAIT = 1200;
    /** The most stacks one trip carries (#2824): a station's every want, of mixed kinds, comes together up to this. */
    static final int CARRY = 9;

    /** What this trip is for: a loose item, an out crate to empty, an in crate to stock, or a fed turret's crate. */
    private enum Trip { LOOSE, EMPTY, STOCK, FEED }

    private Trip trip = Trip.LOOSE;
    @Nullable private ItemEntity target;
    @Nullable private BlockPos crate;
    /** What a stocking trip takes from the stores: its station's wants, the sample, or any round a fed turret takes. */
    private List<CoreWork.Want> wanted = List.of();
    @Nullable private BlockPos feedTurret;
    /** What the hauler carries, a stack a kind (#2824); empty between trips. */
    private final List<ItemStack> carried = new ArrayList<>();
    @Nullable private CommonsRoles.Home harvest;
    private long retry;
    private final BlockedStops pickups = new BlockedStops(), stores = new BlockedStops();
    @Nullable private CrewDepot.Stop destination;

    public Hauler(PathfinderMob mob) {
        super(mob);
    }

    /** Only this town's interrupted loads and outputs in its marked districts. Never a player's dropped item. */
    boolean findHarvest(CommonsRoles.Home home) {
        ServerLevel level = (ServerLevel) mob.level();
        long wait = retry - level.getGameTime();
        if (wait > 0 && wait <= 200 || !level.hasChunkAt(home.hall())) return false;
        retry = 0;
        var around = new net.minecraft.world.phys.AABB(home.hall()).inflate(HaulBoard.REACH);
        var loose = level.getEntitiesOfClass(ItemEntity.class, around,
                e -> e.isAlive() && !e.hasPickUpDelay() && e.onGround() && !taken(e, null)
                        && WorkLoad.belongsTo(e, home.town()));
        loose.sort(Comparator.comparingDouble(mob::distanceToSqr));
        for (var e : loose) {
            if (pickups.skip(e.blockPosition(), level.getGameTime()) || !fits(level, home, e.getItem())) continue;
            trip = Trip.LOOSE;
            target = e;
            CLAIMED.put(this, true);
            harvest = home;
            return true;
        }
        if (CoreWork.loaded()) for (CoreWork.Crate c : HaulBoard.of(level, home.hall()).crates(home.hall(), HaulBoard.REACH)) {
            if (!c.out() || !c.holds() || !level.hasChunkAt(c.pos()) || taken(null, c.pos())) continue;
            if (pickups.skip(c.pos(), level.getGameTime()) || !Harvest.output(level, home, c.pos())) continue;
            harvest = home;
            return claim(Trip.EMPTY, c.pos(), List.of());
        }
        retry = level.getGameTime() + 40;
        return false;
    }

    private Optional<CrewDepot.Stop> route(ServerLevel level, CommonsRoles.Home home, ItemStack stack) {
        return CrewDepot.route(level, home, stack, s -> !stores.skip(s.at(), level.getGameTime()));
    }

    private boolean fits(ServerLevel level, CommonsRoles.Home home, ItemStack stack) {
        return route(level, home, stack).isPresent();
    }

    @Override
    public boolean find() {
        if (!carried.isEmpty()) return true;
        ServerLevel level = (ServerLevel) mob.level();
        // Under an alert crates come first; in battle nothing loose is fetched from about the town (#1922).
        boolean crates = CoreWork.loaded();
        if (duty == Alarm.Duty.CRATES_FIRST || duty == Alarm.Duty.CRATES_ONLY) {
            if (crates && findCrate(level)) return true;
            if (duty == Alarm.Duty.CRATES_ONLY) return false;
        }
        Optional<ItemEntity> nearest = level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(RANGE),
                        e -> e.isAlive() && !e.hasPickUpDelay() && e.onGround() && !taken(e, null)
                                && e.getTarget() == null && !e.getPersistentData().hasUUID(WorkLoad.TOWN)
                                && !e.getPersistentData().getBoolean(UNSTORED) && inTown(level, e.blockPosition()))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr));
        if (nearest.isPresent()) {
            trip = Trip.LOOSE;
            target = nearest.get();
            CLAIMED.put(this, true);
            return true;
        }
        return duty == Alarm.Duty.USUAL && crates && findCrate(level);
    }

    /**
     * A fed turret's crate short of rounds the stores have, else an out crate holding something, else an in crate whose
     * station's next step is short of something the stores have (one batch's worth, #2809), else an in crate short of
     * its sample that the stores can top up.
     */
    private boolean findCrate(ServerLevel level) {
        BlockPos drop = dropOff();
        long now = level.getGameTime();
        SELF_FED.values().removeIf(t -> t <= now);
        HaulBoard board = HaulBoard.of(level, drop);
        for (CoreTurrets.Feed f : board.feeds(mob.blockPosition(), CRATES)) {
            if (taken(null, f.crate()) || SELF_FED.containsKey(f.crate()) || !inTown(level, f.crate())) continue;
            if (!board.rounds(f)) continue;
            feedTurret = f.turret();
            return claim(Trip.FEED, f.crate(), List.of(new CoreWork.Want(f.wants(), ItemStack.EMPTY, f.missing())));
        }
        CoreWork.Crate stock = null, wantAt = null;
        CoreWork.Want refill = null;
        List<CoreWork.Want> wants = new ArrayList<>();
        for (CoreWork.Crate c : board.crates(mob.blockPosition(), CRATES)) {
            if (taken(null, c.pos()) || !inTown(level, c.pos())) continue;
            // HaulBoard can outlive the crate's mark or ownership.
            if (!(c.out() ? CoreWork.isOutCrate(level, c.pos()) : CoreWork.isInCrate(level, c.pos()))) continue;
            if (c.out() && c.holds()) return claim(Trip.EMPTY, c.pos(), List.of());
            if (c.out()) continue;
            if (wantAt == null) {   // what the station's next step is short of comes before its lid sample (#2809)
                wants.addAll(board.wants(c.pos()));   // all of them in one trip (#2824)
                if (!wants.isEmpty()) wantAt = c;
            }
            if (stock == null && wantAt == null && !c.sample().isEmpty()) {
                refill = board.refill(c).orElse(null);
                if (refill != null) stock = c;
            }
        }
        if (wantAt != null) {
            CoreWork.showWants(level, wantAt.pos(), mob, wants);   // the whole load's ghosts over the station (#2813, #2827)
            return claim(Trip.STOCK, wantAt.pos(), wants);
        }
        if (stock == null) return false;
        return claim(Trip.STOCK, stock.pos(), List.of(refill));
    }

    private boolean claim(Trip t, BlockPos at, List<CoreWork.Want> what) {
        trip = t;
        crate = at;
        wanted = List.copyOf(what);
        CLAIMED.put(this, true);
        return true;
    }

    /**
     * Takes each want's whole count from the stores, of as many kinds as it takes when one kind runs short (bowls and
     * pots for one kiln, #2824), {@link #CARRY} stacks at most in all. A kind that doesn't stack (a bucket, the ladle)
     * comes one a trip, by design. A one-kind want (a sawmill's carriage, #2827) is topped up with the kind first
     * taken only: the rest of its count waits for the next trip rather than sit in the in crate the station can't use.
     */
    private static List<ItemStack> gather(ServerLevel level, BlockPos drop, List<CoreWork.Want> wants) {
        List<ItemStack> got = new ArrayList<>();
        for (CoreWork.Want w : wants) {
            int left = w.count();
            Predicate<ItemStack> takes = w.takes();
            while (left > 0 && got.size() < CARRY) {
                ItemStack s = CoreStores.take(level, drop, STORES, takes, left);
                if (s.isEmpty()) break;
                got.add(s);
                left -= s.getCount();
                if (s.getMaxStackSize() == 1) break;
                if (w.oneKind() && takes == w.takes()) {
                    ItemStack kind = s.copyWithCount(1);
                    takes = t -> w.takes().test(t) && ItemStack.isSameItemSameComponents(t, kind);
                }
            }
        }
        return got;
    }

    /** How long each kind of a mixed load shows in hand before the next (#2827), in ticks. */
    static final int SHOW_EACH = 30;

    private boolean inTown(ServerLevel level, BlockPos p) {
        if (!ModList.get().isLoaded("exile_commons")) return true;
        Optional<BlockPos> own = CommonsRoles.townCenter(level, mob.blockPosition());
        Optional<BlockPos> there = CommonsRoles.townCenter(level, p);
        return own.isPresent() ? own.equals(there) : there.isPresent();
    }

    @Override
    public boolean tick() {
        return carried.isEmpty() ? fetch() : deliver();
    }

    /** Walks to what this trip picks up and picks it up; false when there is nothing to pick up after all. */
    private boolean fetch() {
        ServerLevel level = (ServerLevel) mob.level();
        switch (trip) {
            case LOOSE -> {
                if (target == null || !target.isAlive() || target.isRemoved()) return false;
                if (!walk(target.blockPosition(), 1.6)) return !lost();
                if (harvest == null && (target.getTarget() != null || target.getPersistentData().hasUUID(WorkLoad.TOWN)))
                    return false;
                if (harvest != null && (!WorkLoad.belongsTo(target, harvest.town())
                        || !fits(level, harvest, target.getItem()))) return false;
                carried.add(target.getItem().copy());
                CLAIMED.remove(this);
                target.discard();
                target = null;
            }
            case EMPTY -> {
                if (crate == null || !level.hasChunkAt(crate)) return false;
                if (!walk(crate, 2.0)) return !lost();
                if (harvest != null && !Harvest.output(level, harvest, crate)) return false;
                ItemStack out = CoreWork.takeOut(level, crate);
                if (!out.isEmpty()) carried.add(out);
            }
            case STOCK -> {
                if (crate == null || !CoreWork.isInCrate(level, crate)) return false;
                BlockPos drop = dropOff();
                if (!walk(drop, 2.5)) return true;
                carried.addAll(gather(level, drop, wanted));
            }
            case FEED -> {
                BlockPos drop = dropOff();
                if (!walk(drop, 2.5)) return true;
                int before = feedTurret == null ? -1 : CoreTurrets.gun(level, feedTurret).rounds();
                CoreWork.Want rounds = wanted.isEmpty() ? new CoreWork.Want(s -> false, ItemStack.EMPTY, 0) : wanted.get(0);
                ItemStack got = CoreStores.take(level, drop, STORES, rounds.takes(), rounds.count());
                int after = feedTurret == null ? -1 : CoreTurrets.gun(level, feedTurret).rounds();
                if (crate != null && !got.isEmpty() && before - after >= got.getCount()) {
                    // Every round came out of the crate it was meant for: put them back and leave that crate a while.
                    ItemStack rest = CoreStores.feed(level, crate, got);
                    if (!rest.isEmpty()) setDown(rest);
                    got = ItemStack.EMPTY;
                    SELF_FED.put(crate, level.getGameTime() + SELF_FED_WAIT);
                }
                if (!got.isEmpty()) carried.add(got);
            }
        }
        HaulBoard.strike(level, dropOff());
        if (carried.isEmpty()) return false;
        hold(carried.get(0).copyWithCount(1));
        receipt(carried, false, harvest == null ? null : harvest.town());
        return true;
    }

    /**
     * Carries what it holds to where this trip ends: the stores, or the in crate it is stocking. A mixed load shows in
     * hand a kind at a time, turning over every {@link #SHOW_EACH} ticks on the way (#2827).
     */
    private boolean deliver() {
        ServerLevel level = (ServerLevel) mob.level();
        // Once a reserved destination closes, finish this trip at home even if the crate reopens en route.
        // Keep the recorded pack until the normal deposit or interruption code accounts for every stack.
        boolean refund = trip == Trip.STOCK && (crate == null || !CoreWork.isInCrate(level, crate));
        if (refund) crate = null;
        int accepted = carried.stream().mapToInt(ItemStack::getCount).sum();
        if (carried.size() > 1 && level.getGameTime() % SHOW_EACH == 0) {
            hold(carried.get((int) (level.getGameTime() / SHOW_EACH % carried.size())).copyWithCount(1));
        }
        if (harvest != null) {
            if (destination == null || !destination.ready(level))
                destination = route(level, harvest, carried.getFirst()).orElse(null);
            if (destination == null) return false;
            if (!walk(destination.at(), destination.reach())) {
                if (lost()) {
                    stores.fail(destination.at(), level.getGameTime());
                    destination = null;
                }
                return true; // Keep the load while trying a second store. No route ends the shift next tick.
            }
            for (var stack : carried) {
                var rest = destination.put(level, stack, false);
                accepted -= rest.getCount();
                if (!rest.isEmpty()) {
                    WorkLoad.putDown(mob, rest, harvest.town());
                    retry = level.getGameTime() + 200;
                }
            }
            CrewSupply.changed(level, harvest.town());
        } else if (trip == Trip.STOCK && crate != null) {
            if (!walk(crate, 2.0)) return true;
            for (ItemStack stack : carried) {
                ItemStack rest = CoreWork.fill(level, crate, stack);
                accepted -= rest.getCount();
                if (!rest.isEmpty()) mob.spawnAtLocation(rest);   // the crate is full or gone: it is hauled home again
            }
        } else if (trip == Trip.FEED && crate != null) {
            if (!walk(crate, 2.0)) return true;
            for (ItemStack stack : carried) {
                ItemStack rest = CoreStores.feed(level, crate, stack);
                if (!rest.isEmpty()) rest = CoreStores.put(level, crate, STORES, rest);
                accepted -= rest.getCount();
                if (!rest.isEmpty()) setDown(rest);
            }
        } else {
            BlockPos home = dropOff();
            Optional<Yards.Yard> yard = Yards.of(level, home);   // a stockpile district takes it first (#2447)
            BlockPos drop = yard.map(Yards.Yard::at).orElse(home);
            if (!walk(drop, 2.5)) return true;
            for (ItemStack stack : carried) {
                ItemStack rest = yard.isPresent() ? Yards.store(level, yard.get(), home, stack) : stack;
                // Fill the stores at the drop-off before more distant ones.
                if (!rest.isEmpty()) rest = CoreStores.put(level, drop, NEAR_STORES, rest);
                if (!rest.isEmpty()) rest = CoreStores.put(level, home, STORES, rest);
                accepted -= rest.getCount();
                if (!rest.isEmpty()) setDown(rest);
            }
        }
        if (!refund) delivered(level, accepted);
        carried.clear();
        HaulBoard.strike(level, dropOff());
        hold(ItemStack.EMPTY);
        receipt(carried, false, null);
        release();
        return false;
    }

    /** Only the real pickup opens a fresh return leg. Failed navigation or changing the destination buys no time. */
    @Override public int finished() { return harvest != null && !carried.isEmpty() ? 1 : 0; }

    /** Ordinary crate service retains its original recovery. Public harvests stay on foot. */
    @Override
    protected boolean hops() {
        return true;
    }

    private BlockPos dropOff() {
        if (ModList.get().isLoaded("exile_commons")) {
            Optional<BlockPos> home = CommonsRoles.home(mob);
            if (home.isPresent()) return home.get();
            Optional<BlockPos> center = CommonsRoles.townCenter((ServerLevel) mob.level(), mob.blockPosition());
            if (center.isPresent()) return center.get();
        }
        return mob.blockPosition();
    }

    /** Sets down what no store would take, marked so no hauler picks it up again. */
    private void setDown(ItemStack stack) {
        ItemEntity e = mob.spawnAtLocation(stack);
        if (e != null) e.getPersistentData().putBoolean(UNSTORED, true);
    }

    private void release() {
        CLAIMED.remove(this);
        target = null;
        crate = null;
        wanted = List.of();
        feedTurret = null;
        harvest = null;
        destination = null;
    }

    @Override public void gaveUp() {
        if (harvest == null) return;
        if (target != null) pickups.fail(target.blockPosition(), mob.level().getGameTime());
        else if (carried.isEmpty() && crate != null) pickups.fail(crate, mob.level().getGameTime());
        else if (destination != null) stores.fail(destination.at(), mob.level().getGameTime());
    }

    @Override
    public void stop() {
        if (lost()) gaveUp();
        super.stop();
        for (var stack : carried) WorkLoad.putDown(mob, stack, harvest == null ? null : harvest.town());
        carried.clear();
        if (harvest != null) retry = Math.max(retry, mob.level().getGameTime() + 40);
        release();
    }

    @Override public boolean onSupplyTrip() { return harvest != null; }

    @Override
    public Task task() {
        return Task.HAULING;
    }
}

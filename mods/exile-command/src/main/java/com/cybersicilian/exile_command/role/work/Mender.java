package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreRepairs;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.DamageLedger;
import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.PlanBook;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.BuilderDispatch;
import com.cybersicilian.exile_command.role.growth.ConstructionSupply;
import com.cybersicilian.exile_command.skill.Commanding;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Puts back what mobs, explosions and fire took out of the town ({@link DamageLedger}), then raises what commanders
 * planned from the post ({@link PlanBook}): walks to the store near the gap that holds the block, takes it there,
 * carries it to the gap in hand and sets it. A plan for air (a town's builder clearing its site, #2519) it walks to and
 * takes down into the stores. A gap someone else has since filled is struck off, and one another crew has taken
 * (MineTorio's robots, #1911) is left to it, while a gap a mender takes holds the other crews off ({@link CoreRepairs}),
 * so a broken block is mended once. Menders share the work the same way: a gap one has taken the rest leave, and a block
 * brought to a gap that was filled meanwhile goes back to the stores. One trip brings an armful of a
 * block when more gaps near it take the same one: it fills them in turn before it walks back. The whole bundle
 * leaves the store at pickup. Each successful placement spends one piece and updates the saved load.
 * Burnt's char left in a gap is cleared and the block
 * set back once the fire is out (#3068). Nothing is set without its block from the stores.
 */
public final class Mender extends Work {
    /** How far a mender looks for gaps... */
    public static final int RANGE = 48;
    /** ...and how far round a gap it looks for the block to fill it (round the gap's cell, as the panel counts). */
    public static final int STORES = DamageLedger.STORES;
    /** The most of one block it carries from the stores at once. */
    private static final int ARMFUL = 16;
    /** How many store searches one look may make: past these only gaps it already knows the stores for are weighed. */
    private static final int SEARCHES = 8;
    /** How near its gap it stands to work, and how far over or under its feet it reaches. */
    private static final double ARM = 3.5;
    private static final int UP = 5, DOWN = 4;
    /** How far over its feet it sets a planned block: as high as a site's scaffold stands (growth/Scaffolds). */
    private static final int SCAFFOLD = 24;

    /** The gaps menders have taken, by place: whose each is. A mender that is gone or dropped the gap holds nothing. */
    private static final java.util.Map<net.minecraft.core.GlobalPos, java.lang.ref.WeakReference<Mender>> TAKEN = new java.util.concurrent.ConcurrentHashMap<>();
    /** This mender as {@link #TAKEN} holds it: weakly, so a world that has closed is not kept in memory by its menders. */
    private final java.lang.ref.WeakReference<Mender> self = new java.lang.ref.WeakReference<>(this);

    /** An item the stores lacked is not asked for again for 10 seconds. */
    private static final int LACK_RETRY = 200;
    private final java.util.Map<net.minecraft.world.item.Item, Long> lackedAt = new java.util.HashMap<>();
    /** A gap it gave up on (out of reach for a minute) is left for 5 minutes, so the next-nearest gets its turn. */
    private static final int GAVE_UP_FOR = 6000;
    private final java.util.Map<Long, Long> gaveUpAt = new java.util.HashMap<>();
    private GapBook.Gap job;
    /** The book {@link #job} came from: repairs or plans. */
    private GapBook book;
    /** The store it is walking to for the block; null once it has the block in hand, or needs none. */
    private BlockPos store;
    private ItemStack carried = ItemStack.EMPTY;
    private boolean construction, fixed;
    private boolean lacking;
    /** The store its armful came from. Unspent pieces return here on interruption. */
    private BlockPos source;
    /** Gaps it has filled or taken down since it was made, so the give-up watch counts from the last one. */
    private int finished, placing;

    private final boolean volunteer, crew;
    private java.util.UUID home;

    public Mender(PathfinderMob mob) { this(mob, false); }

    public Mender(PathfinderMob mob, boolean volunteer) {
        this(mob, volunteer, false);
    }

    Mender(PathfinderMob mob, boolean volunteer, boolean crew) {
        super(mob);
        this.volunteer = volunteer;
        this.crew = crew;
    }

    private boolean onRoster(ServerLevel level, GapBook.Gap gap) {
        return crew ? BuilderDispatch.belongs(level, home, gap) : BuilderDispatch.first(level, home, gap);
    }

    @Override
    public boolean find() {
        ServerLevel level = (ServerLevel) mob.level();
        lacking = false;
        if (volunteer) return find(level, PlanBook.get(level));
        // Under an alert the planned walls go up before repairs (#1922).
        if (duty == Alarm.Duty.PLANS_FIRST) return find(level, PlanBook.get(level)) || find(level, DamageLedger.get(level));
        return find(level, DamageLedger.get(level)) || find(level, PlanBook.get(level));
    }

    /** The nearest gap in {@code book} it can fill now, with the store to fetch its block from. */
    private boolean find(ServerLevel level, GapBook from) {
        int searches = 0;
        var search = BuilderDispatch.seek(level, from, mob, RANGE);
        home = search.home().map(com.cybersicilian.exile_command.compat.CommonsRoles.Home::town).orElse(null);
        if (volunteer && home == null) return false;
        fixed = home != null && com.cybersicilian.exile_command.compat.CommonsBuilding.active(level, home);
        for (GapBook.Gap d : search.gaps()) {
            if (!workable(level, from, d)) continue;
            if (from instanceof PlanBook && ConstructionSupply.available(level, d)) {
                take(level, from, d);
                construction = true;
                return true;
            }
            if (d.cost() != Items.AIR) {
                Long lacked = lackedAt.get(d.cost());
                if (lacked != null && level.getGameTime() - lacked < LACK_RETRY) {
                    lacking = true;
                    continue;
                }
                if (++searches > SEARCHES) continue;
                var at = search.locate(level, d, fixed);
                if (at.isEmpty()) {
                    lackedAt.put(d.cost(), level.getGameTime());
                    lacking = true;
                    continue;
                }
                store = at.get();
            }
            take(level, from, d);
            return true;
        }
        return false;
    }

    private void updateLoad() {
        hold(carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
        receipt(java.util.List.of(carried), false, home);
    }

    /** The nearest gap of the same book that takes another {@code item} of its armful; false when there is none. */
    private boolean next(ServerLevel level, Item item) {
        if (item == Items.AIR || carried.isEmpty()) return false;
        for (GapBook.Gap d : BuilderDispatch.seek(level, book, mob, RANGE).gaps()) {
            if (d.cost() != item || !workable(level, book, d)) continue;
            take(level, book, d);
            return true;
        }
        return false;
    }

    /** How many of {@code cost} one trip brings: one for each gap near it that takes one, up to {@link #ARMFUL}. */
    private int armful(ServerLevel level, Item cost) {
        // Old barrels can contain blocks that the current storage rules will not accept back.
        // Take just the claimed piece there. A yard can lend a bundle, net of other hands already on the road.
        if (CoreStores.bulk(new ItemStack(cost)) && !CoreStores.publicPile(level, store)) return 1;
        int due = 0;
        for (GapBook.Gap d : book.within(job.pos(), RANGE)) {
            if (d.cost() != cost || !level.isLoaded(d.pos())) continue;
            if (book instanceof PlanBook plans && !plans.active(d) || volunteer && !onRoster(level, d)) continue;
            if (takenByAnother(level, d.pos())) due -= Math.max(0, inTransit(level, d) - 1);
            else if (d == job || clearToBuild(level, book, d)) due++;
        }
        return Math.max(1, Math.min(due, Math.min(ARMFUL, cost.getDefaultMaxStackSize())));
    }

    /** Takes {@code d} as its job, and holds the other menders and crews off it. */
    private void take(ServerLevel level, GapBook from, GapBook.Gap d) {
        job = d;
        book = from;
        CoreRepairs.take(level, d.pos()); // and the robots leave it to us
        TAKEN.put(net.minecraft.core.GlobalPos.of(level.dimension(), d.pos()), self);
    }

    /** Whether {@code d} is there to do and free for it now; one already done, or never to be, is struck off. */
    private boolean workable(ServerLevel level, GapBook from, GapBook.Gap d) {
        if (!level.isLoaded(d.pos()) || from instanceof PlanBook plans && !plans.active(d)) return false;
        if (volunteer && !onRoster(level, d)) return false;
        if (takenByAnother(level, d.pos())) return false;
        BlockState now = level.getBlockState(d.pos());
        boolean done = d.state().isAir() ? !PlanBook.clearable(level, d.pos(), now) // a take-down: gone, or not ours to take
                : now.equals(d.state()) || !now.canBeReplaced() && !DamageLedger.burnt(now); // already there, or something else stands there now
        if (done) {
            from.clear(d.pos());
            return false;
        }
        if (upperWaitingOnLower(from, d)) return false;
        if (orphanedUpper(level, from, d)) { // its lower half was struck off: a door's top is never set alone
            from.clear(d.pos());
            return false;
        }
        if (DamageLedger.stillBurning(now)) return false; // Burnt's fire is still at it (#3068)
        if (CoreRepairs.claimed(level, d.pos())) return false; // the robots have it (#1911)
        if (duty == Alarm.Duty.SAFE_GAPS && !hostiles(level, new net.minecraft.world.phys.AABB(d.pos()).inflate(Alarm.GAP_CLEAR)).isEmpty()) {
            return false; // in battle, no gap with a hostile near it
        }
        Long gaveUp = gaveUpAt.get(d.pos().asLong());
        if (gaveUp != null) {
            if (level.getGameTime() - gaveUp < GAVE_UP_FOR) return false;
            gaveUpAt.remove(d.pos().asLong());
        }
        return clearToBuild(level, from, d);
    }

    /** Check both when choosing and on arrival. Include the builder, porters and anyone crossing the lot. */
    private static boolean clearToBuild(ServerLevel level, GapBook from, GapBook.Gap gap) {
        if (gap.state().isAir()) return true;
        BlockState state = gap.mended();
        if (!level.isUnobstructed(state, gap.pos(), CollisionContext.empty())) return false;
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.LOWER) return true;
        return from.at(gap.pos().above()).filter(top -> top.state().is(state.getBlock()))
                .map(top -> level.isUnobstructed(top.state(), top.pos(), CollisionContext.empty())).orElse(true);
    }

    /** Whether another mender is at work on the gap at {@code pos}. */
    private boolean takenByAnother(ServerLevel level, BlockPos pos) {
        net.minecraft.core.GlobalPos at = net.minecraft.core.GlobalPos.of(level.dimension(), pos);
        java.lang.ref.WeakReference<Mender> held = TAKEN.get(at);
        if (held == null || held == self) return false;
        Mender by = held.get();
        if (by != null && by.job != null && by.job.pos().equals(pos) && !by.mob.isRemoved() && by.mob.isAlive() && by.mob.level() == level) return true;
        TAKEN.remove(at, held);
        return false;
    }

    /** The site register counts actual assignments, including the walk to pick up stock. */
    public static boolean assigned(ServerLevel level, GapBook.Gap gap) {
        var held = TAKEN.get(net.minecraft.core.GlobalPos.of(level.dimension(), gap.pos()));
        Mender worker = held == null ? null : held.get();
        return worker != null && worker.job == gap && worker.mob.level() == level && worker.mob.isAlive();
    }

    /** Only the real load of the worker on this exact active gap covers the bill. */
    public static int inTransit(ServerLevel level, GapBook.Gap gap) {
        var held = TAKEN.get(net.minecraft.core.GlobalPos.of(level.dimension(), gap.pos()));
        Mender worker = held == null ? null : held.get();
        if (worker == null || worker.job != gap || worker.mob.level() != level || !worker.mob.isAlive()
                || worker.mob.isRemoved() || !worker.carried.is(gap.cost())) return 0;
        return worker.carried.getCount();
    }

    /** The job is over, done or not: its gap is anybody's again. */
    private void drop() {
        construction = false;
        placing = 0;
        if (job != null) TAKEN.remove(net.minecraft.core.GlobalPos.of(mob.level().dimension(), job.pos()), self);
        job = null;
    }

    /** A mender that is stuck or fell in a pit hops beside its work when nobody is near to see it, as a hired hand does. */
    @Override
    protected boolean hops() {
        return true;
    }

    /**
     * Walks to the gap; true once it is in arm's reach. A planned block over its head is set from beside or under it, as
     * off the site's scaffold: no walk gets nearer to a roof while it is going up.
     */
    private boolean atGap() {
        net.minecraft.world.phys.Vec3 c = net.minecraft.world.phys.Vec3.atBottomCenterOf(job.pos());
        double dx = c.x - mob.getX(), dz = c.z - mob.getZ(), up = c.y - mob.getY();
        boolean beside = dx * dx + dz * dz <= ARM * ARM;
        if (beside && up <= (book instanceof PlanBook ? SCAFFOLD : UP) && up >= -DOWN) {
            mob.getNavigation().stop();
            return true;
        }
        return walk(job.pos(), 3.0);
    }

    private static boolean upperWaitingOnLower(GapBook from, GapBook.Gap d) {
        return !d.state().isAir() && d.cost() == Items.AIR && from.at(d.pos().below()).isPresent();
    }

    /** A two-part block's upper half with neither its lower half planned below it nor standing there. */
    private static boolean orphanedUpper(ServerLevel level, GapBook from, GapBook.Gap d) {
        return d.state().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && d.state().getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                && from.at(d.pos().below()).isEmpty() && !level.getBlockState(d.pos().below()).is(d.state().getBlock());
    }

    @Override
    public boolean tick() {
        if (job == null) return false;
        ServerLevel level = (ServerLevel) mob.level();
        // A hold, replacement, or an unloaded destination sends the carried piece back through stop().
        if (!level.isLoaded(job.pos()) || book instanceof PlanBook plans && !plans.active(job)
                || volunteer && !onRoster(level, job)) return false;
        if (store != null) {
            if (!level.isLoaded(store)) return false;
            if (!walk(store, 2.5)) return !outOfReach();
            Item cost = job.cost();
            int pieces = armful(level, cost);
            ItemStack got = fixed
                    ? CoreStores.takePublic(level, store, 1, s -> s.is(cost) && s.getComponentsPatch().isEmpty(), pieces, false)
                    : CoreStores.take(level, store, 1, s -> s.is(cost), pieces);
            source = store;
            store = null;
            if (got.isEmpty()) { // someone took it first: look again
                CoreRepairs.release(level, job.pos());
                drop();
                book = null;
                return false;
            }
            carried = got;
            updateLoad();
            return true;
        }
        if (!atGap()) return !outOfReach();
        if (job.state().isAir()) {
            takeDown(level, job);
            finished++;
            drop();
            return false;
        }
        if (!clearToBuild(level, book, job)) {
            var cost = job.cost();
            gaveUp(); // leave this gap alone until the path clears
            drop();
            return next(level, cost);
        }
        // Hold the claim through the stroke. Recheck the site, supplies and order before spending.
        if (home != null && resident() && job.cost() != Items.AIR) {
            if (placing == 0) {
                placing = StationPace.strokeTicks(12, CommonsRoles.level(level, mob, "construction"));
                mob.swing(InteractionHand.MAIN_HAND);
            }
            if (--placing > 0) return true;
        }
        boolean set = construction ? ConstructionSupply.build(level, job, () -> place(level, job)) : place(level, job);
        if (!set) {
            // A refused write can leave the same gap open. Yield it before looking for another use of this load.
            if (!construction && book.at(job.pos()).orElse(null) == job) gaveUp();
            else CoreRepairs.release(level, job.pos());
            boolean pooled = construction;
            Item unused = job.cost();
            drop();
            return !pooled && next(level, unused);
        }
        BlockState s = job.state();
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
            book.at(job.pos().above()).filter(o -> o.state().is(s.getBlock()) && o.cost() == Items.AIR)
                    .filter(o -> !(book instanceof PlanBook plans) || plans.active(o)).ifPresent(o -> place(level, o));
        }
        Item item = job.cost();
        if (home != null && item != Items.AIR && resident()) {
            CommonsRoles.train(level, mob, "construction", 2);
        }
        if (!carried.isEmpty()) {
            carried.shrink(1);
            updateLoad();
        }
        finished++;
        CoreRepairs.release(level, job.pos());
        drop();
        return next(level, item);   // a block still in hand, stop() puts back in the stores
    }

    @Override
    public int finished() {
        return finished;
    }

    /** The walk gave up: the gap is left for a while, and the next one gets its turn at once. */
    private boolean outOfReach() {
        if (!lost()) return false;
        gaveUp();
        return true;
    }

    /** Fills the gap and strikes it off; true when the block was set, false when something stands there already. */
    private boolean place(ServerLevel level, GapBook.Gap d) {
        BlockState now = level.getBlockState(d.pos());
        boolean open = now.canBeReplaced() || DamageLedger.burnt(now) && !DamageLedger.stillBurning(now); // char is cleared away (#3068)
        if (open) {
            BlockState set = joined(level, d.pos(), d.mended());
            if (!level.isUnobstructed(set, d.pos(), CollisionContext.empty())
                    || !level.setBlock(d.pos(), set, 3)) return false; // leave the plan on a failed write
            SoundType sound = set.getSoundType(level, d.pos(), mob);
            level.playSound(null, d.pos(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
            mob.swing(InteractionHand.MAIN_HAND);
            if (book instanceof PlanBook plans) plans.drawer(d.pos()).ifPresent(by -> Commanding.planRaised(level, by));
        }
        book.clear(d.pos());
        return open;
    }

    /**
     * {@code s} joined to what stands round {@code pos} (a fence or pane to its neighbours, a stair's corner), as a
     * player's placing would. A two-part block is set as written, half by half, and a state that would not stand there
     * on its own (a bell with no wall yet) is set as written too rather than lost.
     */
    private static BlockState joined(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.BED_PART)) return s;
        BlockState j = net.minecraft.world.level.block.Block.updateFromNeighbourShapes(s, level, pos);
        return j.isAir() ? s : j;
    }

    /**
     * Takes down what a plan for air names (a town's builder clearing its site, #2519): its drops, as mining would give
     * them, go into the stores near it, and what doesn't fit falls there.
     */
    private void takeDown(ServerLevel level, GapBook.Gap d) {
        BlockState now = level.getBlockState(d.pos());
        if (PlanBook.clearable(level, d.pos(), now)) {
            var drops = net.minecraft.world.level.block.Block.getDrops(now, level, d.pos(), null, mob, ItemStack.EMPTY);
            if (!level.destroyBlock(d.pos(), false, mob)) return;
            for (ItemStack drop : drops) {
                if (fixed) {
                    WorkLoad.putDown(mob, drop, home);
                    continue;
                }
                ItemStack rest = CoreStores.put(level, d.pos(), STORES, drop);
                if (!rest.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, d.pos(), rest);
            }
            mob.swing(InteractionHand.MAIN_HAND);
        }
        book.clear(d.pos());
    }

    @Override
    public void gaveUp() {
        if (job == null) return;
        gaveUpAt.put(job.pos().asLong(), mob.level().getGameTime());
        CoreRepairs.release((ServerLevel) mob.level(), job.pos()); // the robots may reach it
    }

    @Override
    public void stop() {
        super.stop();
        if (!carried.isEmpty()) {
            // Back to the store it came from; past that, wherever near has room.
            ItemStack rest = source == null || !mob.level().hasChunkAt(source)
                    ? carried : fixed ? CoreStores.deposit(mob.level(), source, 1, carried, false)
                    : CoreStores.put(mob.level(), source, 0, carried);
            if (!fixed && !rest.isEmpty()) rest = CoreStores.put(mob.level(), mob.blockPosition(), STORES, rest);
            WorkLoad.putDown(mob, rest, home);
        }
        carried = ItemStack.EMPTY;
        source = null;
        store = null;
        if (job != null) CoreRepairs.release((ServerLevel) mob.level(), job.pos());
        drop();
        book = null;
    }

    @Override
    public Task task() {
        if (store != null) return Task.FETCHING;
        return book instanceof PlanBook ? Task.BUILDING : Task.REPAIRING;
    }

    @Override
    public Task idleTask() {
        return lacking ? Task.WAITING_FOR_MATERIALS : Task.IDLE;
    }

    /** The job in hand for a failure message: the gap (absolute), its block, which book, and the store being walked to. */
    @Override
    public String toString() {
        if (job == null) return "no gap in hand" + (lacking ? ", the stores lacked a block" : "") + ", gave up on " + gaveUpAt.size();
        return (book instanceof PlanBook ? "plan " : "repair ") + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(job.state().getBlock())
                + " at " + job.pos().toShortString() + (store != null ? ", fetching from " + store.toShortString()
                : carried.isEmpty() ? ", nothing to fetch" : ", carrying it");
    }
}

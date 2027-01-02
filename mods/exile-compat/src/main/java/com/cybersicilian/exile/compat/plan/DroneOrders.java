package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders.Reply;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders.Request;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders.Status;
import com.cybersicilian.exile_core.multiblock.ConstructionPlans;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FrameDrawings;
import com.cybersicilian.exile_core.multiblock.form.RetrofitPlans;
import com.cybersicilian.exile_core.progress.Acts;
import com.projectreddog.minetorio.blueprint.Blueprint;
import com.projectreddog.minetorio.blueprint.GhostBlock;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Stamp ordinary MineTorio construction ghosts. The roboport owns supplies, dispatch and completion. */
final class DroneOrders {
    static final int FIRST_ACT = 6;
    private static final int PER_TICK = 32;
    private static final Map<ServerPlayer, DroneOrders> ACTIVE = new WeakHashMap<>();

    private final Request order;
    private final ArrayDeque<Blueprint.Entry> pending = new ArrayDeque<>();
    private int jobs, skipped, ticks;
    private long revision;
    private int minimumAct = FIRST_ACT;
    private Design design;
    private FrameGuide projection;
    private Places.Cursor cursor;
    private boolean validating;
    private Status failure;
    private net.minecraft.world.level.block.Rotation rotation;

    DroneOrders(Request order) { this.order = order; }

    static void install(IEventBus bus) {
        ConstructionOrders.install(bus, FIRST_ACT, DroneOrders::submit);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) tick(player);
        });
    }

    static void submit(ServerPlayer player, Request order) {
        if (ACTIVE.containsKey(player)) {
            new Reply(order.ticket(), Status.BUSY, 0, 0).send(player);
            return;
        }
        DroneOrders job = new DroneOrders(order);
        Status result = job.prepare(player, Acts.of(player));
        if (result != Status.QUEUED) new Reply(order.ticket(), result, 0, job.skipped).send(player);
        else ACTIVE.put(player, job);
    }

    private static void tick(ServerPlayer player) {
        PlanNetwork.tick(player);
        DroneOrders job = ACTIVE.get(player);
        if (job == null) return;
        if (!job.step(player)) {
            if (++job.ticks % 80 == 0) new Reply(job.order.ticket(), Status.WORKING, job.jobs, job.skipped).send(player);
            return;
        }
        ACTIVE.remove(player);
        Status result = job.failure != null ? job.failure : job.jobs > 0 ? Status.QUEUED
                : job.skipped > 0 ? Status.BLOCKED : Status.NOTHING;
        new Reply(job.order.ticket(), result, job.jobs, job.skipped).send(player);
    }

    private boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.mayBuild() && p.level().dimension().equals(order.site().dimension());
    }

    static boolean allowed(ServerPlayer p, BlockPos pos) {
        return ConstructionOrders.allowed(p, pos);
    }

    Status prepare(ServerPlayer p, int act) {
        var def = FrameDrawings.resolve(order.frame()).orElse(null);
        if (!eligible(p) || act < FIRST_ACT || def != null && def.act() > act || order.facing().getAxis().isVertical())
            return Status.DENIED;
        BlockPos at = order.site().pos();
        if (!p.canInteractWithBlock(at, 1.0) || !allowed(p, at)) return Status.RANGE;
        if (def == null) {
            if (!Design.personal(order.frame())) return Status.DENIED;
            design = DesignLibrary.of(p).get(order.frame());
            if (design == null) return Status.DENIED;
            projection = design.guide();
            if (order.layout() != ConstructionOrders.layout(projection)) return Status.STALE;
            cursor = new Places.Cursor(design.places());
            rotation = Blueprint.rotation(design.page(), order.facing());
            validating = true;
            return Status.QUEUED;
        }
        revision = MultiblockTable.INSTANCE.revision();
        minimumAct = Math.max(FIRST_ACT,def.act());
        var bag = ConstructionPlans.carried(p);
        var plan = ConstructionPlans.resolve(def, id -> bag.getOrDefault(id, 0));
        var guide = FrameGuide.of(def, plan);
        if (!plan.complete() || order.layout() != ConstructionOrders.layout(guide)) return Status.STALE;
        boolean retrofit = RetrofitPlans.is(order.frame());
        if (retrofit) {
            if (!RetrofitPlans.ready(p, order.frame(), at, order.facing())) return Status.STALE;
            at = at.subtract(RetrofitPlans.offset(guide, order.facing()));
        }
        var tag = PlanBlueprints.blueprint(plan);
        var entries = Blueprint.entries(p.serverLevel(), tag, Blueprint.stampCorner(tag, at, order.facing()),
                Blueprint.rotation(tag, order.facing()));
        if (entries.size() != plan.cells().size()) return Status.STALE;
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            var cell = plan.cells().get(i);
            BlockPos pos = entry.offset();
            if (!guide.position(at, order.facing(), cell.x(), cell.y(), cell.z()).equals(pos)) return Status.STALE;
            if (!allowed(p, pos)) return Status.DENIED;
            if (retrofit && cell.key() == RetrofitPlans.ANCHOR) {
                if (!pos.equals(order.site().pos())) return Status.STALE;
                continue;
            }
            var state = p.level().getBlockState(pos);
            var options = guide.palette().get(cell.key()).options();
            if (BlockMatcher.anyMatches(options,MultiblockService.info(state))
                    && RetrofitPlans.oriented(order.frame(),cell.key(),state,order.facing())) continue;
            var oriented=RetrofitPlans.place(order.frame(),cell.key(),entry.state(),order.facing());
            if (!RetrofitPlans.oriented(order.frame(),cell.key(),oriented,order.facing())) return Status.STALE;
            if (oriented!=entry.state()) entry=new Blueprint.Entry(pos,oriented,entry.settings());
            if (p.level().getBlockEntity(pos) instanceof GhostBlockEntity existing
                    && BlockMatcher.anyMatches(options,MultiblockService.info(existing.target()))
                    && RetrofitPlans.oriented(order.frame(),cell.key(),existing.target(),order.facing())) continue;
            // Never overwrite obstructions or create extra parts outside the validated footprint.
            if (!state.isAir() || !Design.automatic(entry.state()))
                skipped++;
            else pending.add(entry);
        }
        return !pending.isEmpty() ? Status.QUEUED : skipped > 0 ? Status.BLOCKED : Status.NOTHING;
    }

    /** Preflight the entire footprint before the first ghost. Rewind the sparse cursor instead of
     * materialising up to a million entries. Placement rechecks access and obstructions below. */
    private void fill(ServerPlayer player) {
        int w = design.width(), d = design.depth();
        for (int i = 0; i < 4096 && pending.size() < PER_TICK; i++) {
            if (!cursor.more()) {
                if (!validating) return;
                validating = false;
                cursor = new Places.Cursor(design.places());
            }
            cursor.advance(w * d * design.height(), design.states().size());
            int at = cursor.at;
            BlockPos pos = projection.position(order.site().pos(), order.facing(), at % w, at / w / d, at / w % d);
            if (!allowed(player, pos)) {
                if (validating) { failure = Status.DENIED; return; }
                skipped++;
                continue;
            }
            if (validating) continue;
            var state = player.level().getBlockState(pos);
            var target = design.states().get(cursor.key).rotate(rotation);
            if (state.isAir() && !Design.manual(target)) pending.add(new Blueprint.Entry(pos, target, new net.minecraft.nbt.CompoundTag()));
            else if (!Design.geometry(state).equals(target) && !(player.level().getBlockEntity(pos)
                    instanceof GhostBlockEntity ghost && ghost.target().equals(target))) skipped++;
        }
    }

    /** Bound large reactor layouts and recheck each cell just before placing its ghost. */
    boolean step(ServerPlayer p) {
        if (!eligible(p) || Acts.of(p) < minimumAct) { failure = Status.DENIED; return true; }
        if (design == null && revision != MultiblockTable.INSTANCE.revision()) {
            failure = Status.STALE;
            return true;
        }
        if (RetrofitPlans.is(order.frame()) && (!allowed(p, order.site().pos())
                || !RetrofitPlans.ready(p, order.frame(), order.site().pos(), order.facing()))) {
            failure = Status.STALE;
            return true;
        }
        if (design != null) {
            fill(p);
            if (failure != null) return true;
        }
        var level = p.serverLevel();
        for (int i = 0; i < PER_TICK && !pending.isEmpty(); i++) {
            var entry = pending.remove();
            BlockPos pos = entry.offset();
            if (!allowed(p, pos) || !level.getBlockState(pos).isAir()) { skipped++; continue; }
            BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
            GhostBlock.place(level, pos, entry.state(), entry.settings());
            if (EventHooks.onBlockPlace(p, before, Direction.UP)) {
                before.restore(before.getFlags() | 2);
                skipped++;
            } else if (level.getBlockEntity(pos) instanceof GhostBlockEntity ghost && !ghost.target().isAir()) jobs++;
            else skipped++;
        }
        return pending.isEmpty() && (cursor == null || !validating && !cursor.more());
    }
}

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
import com.cybersicilian.exile_core.progress.Acts;
import com.projectreddog.minetorio.belt.SplitterBlock;
import com.projectreddog.minetorio.blueprint.Blueprint;
import com.projectreddog.minetorio.blueprint.GhostBlock;
import com.projectreddog.minetorio.blueprint.GhostBlockEntity;
import com.projectreddog.minetorio.machine.MultiCell;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    private int jobs, skipped;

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
        DroneOrders job = ACTIVE.get(player);
        if (job == null || !job.step(player)) return;
        ACTIVE.remove(player);
        new Reply(job.order.ticket(), job.jobs > 0 ? Status.QUEUED : Status.BLOCKED, job.jobs, job.skipped).send(player);
    }

    private boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.mayBuild() && p.level().dimension().equals(order.site().dimension());
    }

    static boolean allowed(ServerPlayer p, BlockPos pos) {
        var level = p.serverLevel();
        return level.isInWorldBounds(pos) && level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(p, pos) && p.mayUseItemAt(pos, Direction.UP, ItemStack.EMPTY);
    }

    Status prepare(ServerPlayer p, int act) {
        var def = MultiblockTable.INSTANCE.get(order.frame()).orElse(null);
        if (!eligible(p) || act < FIRST_ACT || def != null && def.act() > act || order.facing().getAxis().isVertical())
            return Status.DENIED;
        BlockPos at = order.site().pos();
        if (!p.canInteractWithBlock(at, 1.0) || !allowed(p, at)) return Status.RANGE;
        Design design = def == null ? PlanNetwork.get(p, order.frame()) : null;
        if (def == null && design == null) return Status.DENIED;
        var bag = ConstructionPlans.carried(p);
        var plan = design == null ? ConstructionPlans.resolve(def, id -> bag.getOrDefault(id, 0)) : PlanBlueprints.layout(design.guide());
        var guide = design == null ? FrameGuide.of(def, plan) : design.guide();
        if (!plan.complete() || order.layout() != ConstructionOrders.layout(guide)) return Status.STALE;
        var tag = PlanBlueprints.blueprint(plan, design);
        var entries = Blueprint.entries(p.serverLevel(), tag, Blueprint.stampCorner(tag, at, order.facing()),
                Blueprint.rotation(tag, order.facing()));
        if (entries.size() != plan.cells().size()) return Status.STALE;
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            var cell = plan.cells().get(i);
            BlockPos pos = entry.offset();
            if (!guide.position(at, order.facing(), cell.x(), cell.y(), cell.z()).equals(pos)) return Status.STALE;
            if (!allowed(p, pos)) return Status.DENIED;
            var state = p.level().getBlockState(pos);
            var options = guide.palette().get(cell.key()).options();
            if (design != null ? Design.geometry(state).equals(entry.state())
                    : BlockMatcher.anyMatches(options, MultiblockService.info(state))) continue;
            if (p.level().getBlockEntity(pos) instanceof GhostBlockEntity existing
                    && (design != null ? existing.target().equals(entry.state())
                    : BlockMatcher.anyMatches(options, MultiblockService.info(existing.target())))) continue;
            // Never overwrite obstructions or create extra parts outside the validated footprint.
            var block = entry.state().getBlock();
            if (!state.isAir() || block.asItem() == Items.AIR || block instanceof MultiCell || block instanceof SplitterBlock)
                skipped++;
            else pending.add(entry);
        }
        return !pending.isEmpty() ? Status.QUEUED : skipped > 0 ? Status.BLOCKED : Status.NOTHING;
    }

    /** Bound large reactor layouts and recheck each cell just before placing its ghost. */
    boolean step(ServerPlayer p) {
        if (!eligible(p)) { skipped += pending.size(); return true; }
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
        return pending.isEmpty();
    }
}

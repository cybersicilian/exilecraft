package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * A district hand (docs/plans/districts.md § 5): in the work phase a townsperson whose trade has a district in town
 * works the nearest one with work. So far the woodlot (D2, #2444): a woodcutter takes an axe from a container standing
 * in the woodlot, fells the next grown tree {@link Felling} finds log by log from the top (the axe wearing as a
 * player's would), and plants a sapling of its species on the stump. The logs fall loose and haulers carry them to
 * the stockpile (D5). An axe that breaks sends them back for the next; with none they wait.
 */
public final class DistrictHand extends Work {
    /** Which district each trade works. */
    static final Map<String, DistrictKind> TRADES = Map.of("woodcutter", DistrictKind.WOODLOT);
    /** Ticks between logs at trade level 1; each level takes one off, down to {@link #FASTEST}. */
    static final int CHOP = 14, FASTEST = 4;
    /** A woodlot with nothing to fell is looked at again after this many ticks, not every second. */
    static final int RESCAN = 100;
    /** Stumps waiting for a sapling, at most this many. */
    static final int PENDING = 16;
    static final Predicate<ItemStack> AXE = s -> s.is(ItemTags.AXES);

    private Task task = Task.WORKING, idle = Task.IDLE;
    @Nullable private Felling.Job job;
    @Nullable private BlockPos toolbox;
    private final ArrayDeque<Felling.Job> unplanted = new ArrayDeque<>();
    private long quietUntil;
    private int wait;

    public DistrictHand(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        if (!ModList.get().isLoaded("exile_commons")) return false;
        ServerLevel level = (ServerLevel) mob.level();
        if (!CommonsRoles.workPhase(level, mob)) return false;
        Optional<DistrictKind> kind = CommonsRoles.profession(mob).map(TRADES::get);
        if (kind.orElse(null) != DistrictKind.WOODLOT) return false;
        replantWaiting(level);
        if (level.getGameTime() < quietUntil) return false;
        int tradeLevel = CommonsRoles.tradeSkill(mob).map(s -> CommonsRoles.level(level, mob, s)).orElse(1);
        List<Districts.District> lots = CommonsDistricts.all(level, mob.blockPosition(), DistrictKind.WOODLOT).stream()
                .sorted(Comparator.comparingDouble(d -> distance(d))).toList();
        idle = Task.IDLE;
        for (Districts.District lot : lots) {
            Optional<Felling.Job> next = Felling.next(level, lot, tradeLevel, mob.blockPosition());
            if (next.isEmpty()) continue;
            Optional<BlockPos> box = AXE.test(mob.getMainHandItem()) ? Optional.empty() : Felling.toolbox(level, lot, AXE);
            if (!AXE.test(mob.getMainHandItem()) && box.isEmpty()) {
                idle = Task.WAITING_FOR_MATERIALS;   // the table's "no axe"
                continue;
            }
            job = next.get();
            toolbox = box.orElse(toolbox);
            return true;
        }
        quietUntil = level.getGameTime() + RESCAN;
        return false;
    }

    private double distance(Districts.District d) {
        int[] m = d.cells.middle();
        return mob.distanceToSqr(m[0] + 0.5, mob.getY(), m[1] + 0.5);
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        if (job == null || !CommonsRoles.workPhase(level, mob)) return false;
        if (!AXE.test(mob.getMainHandItem())) {
            if (toolbox == null) return false;
            task = Task.FETCHING;
            if (!walk(toolbox, 2.5)) return true;
            ItemStack axe = Felling.take(level, toolbox, AXE);
            if (axe.isEmpty()) return false;
            hold(axe);
        }
        task = Task.WORKING;
        if (!walk(job.stump(), 3.0)) return true;
        Vec3 c = Vec3.atCenterOf(job.stump());
        mob.getLookControl().setLookAt(c.x, c.y + 1, c.z);
        if (--wait > 0) return true;
        BlockPos log = job.logs().stream().filter(p -> level.getBlockState(p).is(BlockTags.LOGS)).findFirst().orElse(null);
        if (log == null) {
            if (!Felling.replant(level, job.stump(), job.species(), stores(level)) && unplanted.size() < PENDING) unplanted.add(job);
            job = null;
            return false;
        }
        level.destroyBlock(log, true, mob);
        mob.swing(InteractionHand.MAIN_HAND);
        mob.getMainHandItem().hurtAndBreak(1, mob, EquipmentSlot.MAINHAND);
        int tradeLevel = CommonsRoles.tradeSkill(mob).map(s -> CommonsRoles.level(level, mob, s)).orElse(1);
        CommonsRoles.tradeSkill(mob).ifPresent(s -> CommonsRoles.train(level, mob, s, StationHand.XP_PER_STROKE));
        wait = Math.max(FASTEST, CHOP - tradeLevel + 1);
        return true;
    }

    /** Stumps left bare for want of a sapling get one once the leaves have dropped some or the yard holds one. */
    private void replantWaiting(ServerLevel level) {
        for (int n = unplanted.size(); n > 0; n--) {
            Felling.Job j = unplanted.poll();
            if (!level.getBlockState(j.stump()).isAir()) continue;       // something else stands there now
            if (!Felling.replant(level, j.stump(), j.species(), stores(level))) unplanted.add(j);
        }
    }

    private BlockPos stores(ServerLevel level) {
        return CommonsRoles.home(mob).or(() -> CommonsRoles.townCenter(level, mob.blockPosition())).orElse(mob.blockPosition());
    }

    @Override
    public void stop() {
        ItemStack held = mob.getMainHandItem();
        if (AXE.test(held) && toolbox != null) {     // the axe goes back where it was kept
            ItemStack rest = CoreStores.feed(mob.level(), toolbox, held.copy());
            if (!rest.isEmpty()) mob.spawnAtLocation(rest);
            mob.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        super.stop();
        task = Task.WORKING;
        wait = 0;
    }

    @Override
    public Task task() {
        return task;
    }

    @Override
    public Task idleTask() {
        return idle;
    }
}

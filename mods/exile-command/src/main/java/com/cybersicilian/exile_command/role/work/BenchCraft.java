package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.BuildCrafts;
import com.cybersicilian.exile_command.role.growth.Stamps;
import com.cybersicilian.exile_command.role.growth.TownGrowth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * A craftsperson making goods for the town's builders (docs/commissions.md § Craftsfolk, #3621), acted out: they take
 * a batch's stock from the stores, carry it to the station of their own trade (the stores themselves when the town has
 * none free, at half the pace), work it there stroke by stroke, and carry the goods back to the stores, where the
 * builders and the bill find them. What to make is {@link BuildCrafts#claim}; nothing changes in the stores but what
 * they take and bring.
 */
public final class BenchCraft extends Work {
    /** Ticks between strokes at the bench, and strokes a batch takes beyond the first {@link #BASE}. */
    static final int BEAT = 12, BASE = 4, PER_BATCH = 2;
    static final double REACH = 2.5;

    private enum Step { FETCH, BENCH, STORE }

    @Nullable private WorkGoal goal;
    @Nullable private BuildCrafts.Batch batch;
    @Nullable private BlockPos hall, bench;
    private Step step = Step.FETCH;
    private final List<ItemStack> carried = new ArrayList<>();
    private int strokes, beat, finished;
    private boolean atBench;

    BenchCraft(PathfinderMob mob) {
        super(mob);
    }

    void use(WorkGoal goal) {
        this.goal = goal;
    }

    @Override
    protected boolean hops() {
        return true;
    }

    @Override
    public boolean find() {
        if (goal == null || !ModList.get().isLoaded("exile_commons")) return false;
        ServerLevel level = (ServerLevel) mob.level();
        if (!CommonsRoles.workPhase(level, mob)) return false;
        BlockPos home = CommonsRoles.home(mob).orElse(mob.blockPosition());
        Optional<CommonsTowns.View> town = Stamps.townAt(level, home);
        if (town.isEmpty()) return false;
        Optional<BuildCrafts.Batch> next = BuildCrafts.claim(level, town.get(), mob.getUUID());
        if (next.isEmpty()) return false;
        batch = next.get();
        hall = town.get().hall();
        bench = CommonsRoles.tradeSkill(mob).flatMap(skill -> TradeStations.claim(level, mob, skill, hall)).orElse(null);
        atBench = bench != null;
        step = Step.FETCH;
        strokes = (BASE + PER_BATCH * batch.batches()) * (atBench ? 1 : 2);
        beat = 0;
        stuckAfter(goal.stuckTicks());
        return true;
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        if (batch == null || hall == null) return false;
        switch (step) {
            case FETCH -> {
                Item first = batch.took().keySet().iterator().next();
                BlockPos at = CoreStores.locate(level, hall, TownGrowth.STORES, s -> s.is(first)).orElse(hall);
                if (!walk(at, REACH)) return !lost();
                for (Map.Entry<Item, Integer> in : batch.took().entrySet()) {
                    for (int left = in.getValue(); left > 0;) {
                        ItemStack got = CoreStores.take(level, hall, TownGrowth.STORES, s -> s.is(in.getKey()), left);
                        if (got.isEmpty()) return end(level);  // the stores changed: what was taken goes back
                        carried.add(got);
                        left -= got.getCount();
                    }
                }
                hold(carried.get(0).copyWithCount(1));
                step = Step.BENCH;
            }
            case BENCH -> {
                BlockPos at = bench != null ? bench : hall;
                if (!walk(at, REACH)) {
                    if (!lost()) return true;
                    if (bench == null) return end(level);
                    TradeStations.release(bench, mob);         // can't reach the bench: work by the stores instead
                    bench = null;
                    strokes *= 2;
                    return true;
                }
                mob.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
                if (++beat < BEAT) return true;
                beat = 0;
                mob.swing(InteractionHand.MAIN_HAND);
                ItemStack shown = carried.get(0);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, shown), at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5,
                        4, 0.15, 0.05, 0.15, 0.04);
                level.playSound(null, at, shown.getItem() instanceof net.minecraft.world.item.BlockItem b
                        ? b.getBlock().defaultBlockState().getSoundType().getHitSound() : SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.6f, 1.0f);
                CommonsRoles.tradeSkill(mob).ifPresent(skill -> CommonsRoles.train(level, mob, skill, StationHand.XP_PER_STROKE));
                if (--strokes > 0) return true;
                carried.clear();                               // the stock is worked up: the goods are in hand now
                for (int left = batch.gave(); left > 0;) {
                    int n = Math.min(left, batch.item().getDefaultMaxStackSize());
                    carried.add(new ItemStack(batch.item(), n));
                    left -= n;
                }
                hold(carried.get(0).copyWithCount(1));
                level.playSound(null, at, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.NEUTRAL, 0.6f, 1.0f);
                step = Step.STORE;
            }
            case STORE -> {
                if (!walk(hall, REACH + 1) && !lost()) return true;
                finished++;
                return end(level);
            }
        }
        return true;
    }

    /** What is carried goes into the stores; what doesn't fit is set down where they stand, for the haulers. */
    private void unload(ServerLevel level) {
        for (ItemStack s : carried) {
            ItemStack rest = hall == null ? s : CoreStores.put(level, hall, TownGrowth.STORES, s);
            if (!rest.isEmpty()) mob.spawnAtLocation(rest);
        }
        carried.clear();
    }

    /** Ends the batch: what is carried goes to the stores and the claim is let go. Always false, for {@link #tick}. */
    private boolean end(ServerLevel level) {
        unload(level);
        if (bench != null) TradeStations.release(bench, mob);
        BuildCrafts.release(mob.getUUID());
        batch = null;
        bench = null;
        return false;
    }

    @Override
    public int finished() {
        return finished;
    }

    @Override
    public void stop() {
        super.stop();
        if (!carried.isEmpty()) unload((ServerLevel) mob.level());   // stock or goods, whichever it was: nothing is lost
        if (bench != null) TradeStations.release(bench, mob);
        BuildCrafts.release(mob.getUUID());
        batch = null;
        bench = null;
        beat = 0;
    }

    @Override
    public Task task() {
        return step == Step.BENCH ? Task.WORKING : Task.FETCHING;
    }
}

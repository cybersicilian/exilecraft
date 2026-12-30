package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.BuildCrafts;
import com.cybersicilian.exile_command.role.growth.ConstructionSupply;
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
    @Nullable private java.util.UUID townId;
    @Nullable private BuildCrafts.Batch batch;
    @Nullable private BlockPos hall, bench;
    private Step step = Step.FETCH;
    private final List<ItemStack> carried = new ArrayList<>();
    private final Map<Item, Integer> shopping = new java.util.LinkedHashMap<>();
    @Nullable private BlockPos pickup;
    private int strokes, beat, progress, beatTicks, approach;
    private boolean atBench, fixed, submitted;
    @Nullable private CrewDepot.Stop destination;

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
        shopping.clear();
        shopping.putAll(batch.took());
        pickup = null;
        hall = town.get().hall();
        townId = town.get().id();
        fixed = com.cybersicilian.exile_command.compat.CommonsBuilding.active(level, townId);
        submitted = false;
        destination = null;
        bench = TradeStations.claim(level, mob, "construction", hall).orElse(null);
        beatTicks = StationPace.strokeTicks(BEAT, CommonsRoles.level(level, mob, batch.skill()));
        approach = 0;
        atBench = bench != null;
        step = Step.FETCH;
        strokes = (BASE + PER_BATCH * batch.batches()) * (atBench ? 1 : 2);
        beatTicks = Math.max(beatTicks, Math.ceilDiv(batch.duration(), strokes));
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
                if (shopping.isEmpty()) return end(level);
                Item first = shopping.keySet().iterator().next();
                if (pickup == null) pickup = (fixed
                        ? CoreStores.source(level, hall, TownGrowth.STORES, s -> plain(s, first))
                        : CoreStores.locate(level, hall, TownGrowth.STORES, s -> plain(s, first))).orElse(null);
                if (pickup == null || !level.isLoaded(pickup)) return end(level);
                if (!walk(pickup, REACH)) return !lost();
                // Fetch every ingredient at its own store. Partial batches remain real cargo on the next walk.
                ItemStack got = fixed ? CoreStores.takePublic(level, pickup, 1, s -> plain(s, first), shopping.get(first), false)
                        : CoreStores.take(level, pickup, 1, s -> plain(s, first), shopping.get(first));
                if (got.isEmpty()) return end(level);
                pickup = null;
                shopping.computeIfPresent(first, (item, n) -> n <= got.getCount() ? null : n - got.getCount());
                carried.add(got);
                advanced(level);
                hold(got.copyWithCount(1));
                receipt(carried, false, townId);
                if (shopping.isEmpty()) step = Step.BENCH;
            }
            case BENCH -> {
                if (bench != null && approach == 0 && beat == 0 && !TradeStations.renew(level, bench, mob, "construction"))
                    fallback();
                BlockPos at = bench != null ? bench : hall;
                if (!walk(at, REACH)) {
                    if (bench == null) return !lost();
                    if (!lost() && ++approach < TradeStations.HOLD) return true;
                    if (TradeStations.holder(level, bench).filter(mob.getUUID()::equals).isPresent())
                        TradeStations.refuse(level, bench, mob);
                    fallback();
                    return true;
                }
                if (bench != null && approach > 0 && !TradeStations.renew(level, bench, mob, "construction")) {
                    fallback();
                    return true;
                }
                approach = 0;
                mob.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
                if (++beat < beatTicks) return true;
                beat = 0;
                mob.swing(InteractionHand.MAIN_HAND);
                ItemStack shown = carried.get(0);
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, shown), at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5,
                        4, 0.15, 0.05, 0.15, 0.04);
                level.playSound(null, at, shown.getItem() instanceof net.minecraft.world.item.BlockItem b
                        ? b.getBlock().defaultBlockState().getSoundType().getHitSound() : SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.6f, 1.0f);
                advanced(level);
                if (--strokes > 0) return true;
                // Credit a finished batch once. A missing bench or a cancelled attempt earns no extra XP.
                CommonsRoles.train(level, mob, batch.skill(), BASE + PER_BATCH * batch.batches());
                var knife = batch.whittle() ? carried.stream().filter(CampNeeds::blade).findFirst()
                        .map(s -> CampNeeds.used(s, batch.batches())).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
                carried.clear();
                if (!batch.product().isEmpty()) carried.add(batch.product().copy());
                else for (int left = batch.gave(); left > 0;) {
                    int n = Math.min(left, batch.item().getDefaultMaxStackSize());
                    carried.add(new ItemStack(batch.item(), n));
                    left -= n;
                }
                if (!batch.remainder().isEmpty()) carried.add(batch.remainder().copy());
                if (!knife.isEmpty()) carried.add(knife);
                hold(carried.get(0).copyWithCount(1));
                receipt(carried, false, townId);
                level.playSound(null, at, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.NEUTRAL, 0.6f, 1.0f);
                step = Step.STORE;
            }
            case STORE -> {
                if (!submitted) {
                    if (!level.isLoaded(hall) || !walk(hall, REACH + 1)) return !lost() && level.isLoaded(hall);
                    if (fixed) {
                        // Only a completed batch that made it home can stock the building ledger.
                        if (ConstructionSupply.finish(level, townId, hall, batch)) {
                            delivered(level, batch.gave());
                            carried.clear();
                        }
                        hold(carried.isEmpty() ? ItemStack.EMPTY : carried.getFirst().copyWithCount(1));
                        receipt(carried, false, townId);
                        if (!carried.isEmpty()) destination = CrewDepot.route(level, new CommonsRoles.Home(townId, hall),
                                carried.getFirst()).orElse(null);
                    }
                    submitted = true;
                    advanced(level);
                }
                if (destination != null && destination.ready(level) && !walk(destination.at(), destination.reach())) return !lost();
                progress++;
                return end(level);
            }
        }
        return true;
    }

    /** A batch cannot account for player customizations or a returned container. */
    private boolean plain(ItemStack stack, Item item) {
        if (batch != null && batch.whittle() && item == CampNeeds.item(CampNeeds.BLADE)) return CampNeeds.blade(stack);
        return stack.is(item) && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem();
    }

    /** What is carried goes into the stores; what doesn't fit is set down where they stand, for the haulers. */
    private void unload(ServerLevel level) {
        int accepted = 0;
        for (ItemStack s : carried) {
            int before = s.getCount();
            ItemStack rest = fixed ? destination != null && submitted && mob.distanceToSqr(destination.at().getCenter()) < 25
                    ? destination.put(level, s, false) : s
                    : hall == null ? s : CoreStores.put(level, hall, TownGrowth.STORES, s);
            accepted += before - rest.getCount();
            WorkLoad.putDown(mob, rest, townId);
        }
        if (submitted) delivered(level, accepted);
        carried.clear();
        if (fixed && townId != null) CrewSupply.changed(level, townId);
        if (batch != null) {
            hold(ItemStack.EMPTY);
            receipt(carried, false, townId);
        }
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

    private void fallback() {
        if (bench != null) TradeStations.release(bench, mob);
        bench = null;
        strokes *= 2; // only the remaining work is slower at the hall
        beat = 0;
    }

    private void advanced(ServerLevel level) {
        // RoleGoal's watchdog measures inactivity. Training and output are still paid once per completed batch.
        progress++;
        BuildCrafts.progress(level, mob.getUUID());
    }

    @Override
    public int finished() {
        return progress;
    }

    @Override
    public void stop() {
        if (!carried.isEmpty()) unload((ServerLevel) mob.level());   // stock or goods, whichever it was: nothing is lost
        if (bench != null) TradeStations.release(bench, mob);
        BuildCrafts.release(mob.getUUID());
        batch = null;
        bench = null;
        beat = 0;
        super.stop();
    }

    @Override
    public Task task() {
        return switch (step) {
            case BENCH -> Task.WORKING;
            case FETCH -> Task.FETCHING;
            case STORE -> Task.HAULING;
        };
    }
}

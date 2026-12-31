package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.StationPace;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Workables;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.Worker;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;

/**
 * Station work's one way into Exile Core (docs/station-work.md, #689): whether a block is a station, and one step of
 * a worker's job there through {@link StationWork#step}, from the station's in crates into its out crates; and the
 * crates a hauler empties and stocks. Called
 * only once {@link #loaded} says Core is there; nothing here leaks Core's types to the caller.
 */
public final class CoreWork {
    /** Ticks between steps that only move things (loading, taking out). */
    public static final int HANDLING = 10;
    /** Ticks a worker waits before looking again when it can't go on (short, full, blocked, the kiln burning). */
    public static final int RECHECK = 40;

    private CoreWork() {
    }

    /** Discard no gear. A broken head remains available for repair, never for another shift. */
    public static boolean broken(ItemStack tool) {
        return loaded() && com.cybersicilian.exile_core.gear.BrokenGear.isBroken(tool);
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("exile_core");
    }

    /** Who hires: the player's awake character (docs/characters.md), so a hand's employer is per character. */
    public static java.util.UUID employer(net.minecraft.world.entity.player.Player player) {
        return com.cybersicilian.exile_core.character.Characters.id(player);
    }

    public static boolean isStation(BlockGetter level, BlockPos pos) {
        return Workables.is(level, pos);
    }

    /** Every station within {@code radius} across and {@code height} up or down of {@code center}, in loaded chunks. */
    public static List<BlockPos> stations(ServerLevel level, BlockPos center, int radius, int height) {
        return loaded() ? Workables.near(level, center, radius, height) : List.of();
    }

    /** The skill the station at {@code pos} trains ("smithing" at a forge), when a station stands there and trains one. */
    public static Optional<String> stationSkill(ServerLevel level, BlockPos pos) {
        return Workables.at(level, pos).flatMap(Workable::skill).map(Skill::id);
    }

    /**
     * What one step came to: what the roster shows, the ticks until the next step ({@code pause}), whether the worker swung at it,
     * the skill its stroke trained, and what the station was short of (for the cue over the in crate).
     */
    public record Turn(Task task, int pause, boolean swing, Optional<String> trained, List<ItemStack> wanted) {
        static Turn of(Task task, int wait) {
            return new Turn(task, wait, false, Optional.empty(), List.of());
        }
    }

    /** The station's skill determines both what the hand learns and how fast they work. */
    public static Optional<Turn> step(ServerLevel level, BlockPos station, PathfinderMob mob, ToIntFunction<String> levelIn) {
        Optional<Workable> found = Workables.at(level, station);
        if (found.isEmpty()) return Optional.empty();
        Worker who = worker(level, station, mob, levelIn);
        StationWork.Result r = StationWork.step(level, station, who, WorkCrates.supply(level, station), WorkCrates.output(level, station));
        Workable w = found.get();
        return Optional.of(switch (r.outcome()) {
            case LOADED, TOOK -> new Turn(Task.WORKING, HANDLING, true, Optional.empty(), List.of());
            case STRUCK -> new Turn(Task.WORKING, StationPace.strokeTicks(w.strokeTicks(),
                    w.skill().map(skill -> levelIn.applyAsInt(skill.id())).orElse(1)), true, w.skill().map(Skill::id), List.of());
            case WAITING -> Turn.of(Task.WORKING, RECHECK);
            case SHORT -> new Turn(Task.WAITING_FOR_MATERIALS, RECHECK, false, Optional.empty(), wanted(r));
            case FULL -> Turn.of(Task.OUTPUT_FULL, RECHECK);
            case BLOCKED, NOT_A_STATION -> Turn.of(Task.IDLE, RECHECK);
        });
    }

    /**
     * Shows what a turn means to players nearby, once when the worker's task changes: a ghost of what the station is
     * short of over its in crate, a knock on a full out crate.
     */
    public static void cue(ServerLevel level, BlockPos station, PathfinderMob mob, Turn turn) {
        Worker who = worker(level, station, mob, skill -> 1);
        if (turn.task() == Task.WAITING_FOR_MATERIALS && !turn.wanted().isEmpty()) {
            BlockPos at = crate(level, station, WorkMark.IN).orElse(station.above());
            who.cue(p -> Cue.want(p, turn.wanted(), at));
        } else if (turn.task() == Task.OUTPUT_FULL) {
            BlockPos at = crate(level, station, WorkMark.OUT).orElse(station);
            who.cue(p -> Cue.no(p, at, Why.FULL));
        }
    }

    /**
     * A Work Crate as a hauler sees it (#691): an out crate holding something to carry to the stores, or an in crate
     * with a lid sample and how many of it it holds (a hauler keeps one stack of the sample in it).
     */
    public record Crate(BlockPos pos, boolean out, boolean holds, ItemStack sample, int sampleHeld) {
        /** How many of its sample an in crate is short of a stack; 0 for an out crate or one with no sample. */
        public int missing() {
            return out || sample.isEmpty() ? 0 : Math.max(0, sample.getMaxStackSize() - sampleHeld);
        }
    }

    /**
     * One thing a station is short of for its next step (#2809): what takes it, a ghost of it ({@link #showWants}), and
     * how many of it to bring in one trip (the rest of one batch, a keg's whole pour, a kiln's free places, #2813).
     * {@code oneKind} when the station runs the batch one kind at a time (a sawmill's carriage, #2827): the hauler
     * tops it up with the kind it first took, never another.
     */
    public record Want(Predicate<ItemStack> takes, ItemStack ghost, int count, boolean oneKind) {
        /** A want any mix of kinds fills. */
        public Want(Predicate<ItemStack> takes, ItemStack ghost, int count) {
            this(takes, ghost, count, false);
        }
    }

    /**
     * What the station an in crate stands against is short of for its next step, the inputs its batch still needs
     * less what its in crates hold ({@link StationWork#shortOf}). Asked only of the station's first in crate, so two
     * haulers never stock two crates of one station with the same thing; empty for any other crate.
     */
    public static List<Want> wants(ServerLevel level, BlockPos inCrate) {
        Optional<BlockPos> station = WorkCrates.station(level, inCrate);
        if (station.isEmpty() || !crate(level, station.get(), WorkMark.IN).filter(inCrate::equals).isPresent()) return List.of();
        var selector = WorkCrates.selector(level, inCrate);
        return StationWork.shortOf(level, station.get()).stream().map(n -> new Want(
                selector.map(rule -> rule.and(n.takes())).orElse(n.takes()), n.ghost(), n.count(), n.oneKind())).toList();
    }

    /**
     * Shows the players near {@code hauler} what it is going to the stores for (#2813): a ghost of each of
     * {@code wants} over the station whose in crate {@code inCrate} is, the moment it sets off, the whole load in
     * turn (#2827), each with how many it brings, a stack at most (#2818). Nothing when no station stands by the crate.
     */
    public static void showWants(ServerLevel level, BlockPos inCrate, PathfinderMob hauler, List<Want> wants) {
        List<ItemStack> load = wants.stream().filter(w -> !w.ghost().isEmpty())
                .map(w -> w.ghost().copyWithCount(Math.max(1, Math.min(w.count(), w.ghost().getMaxStackSize())))).toList();
        if (load.isEmpty()) return;
        WorkCrates.station(level, inCrate).ifPresent(station ->
                worker(level, station, hauler, skill -> 1).cue(p -> Cue.showLoad(p, station, load)));
    }

    /** The Work Crates within {@code range} of {@code center}, nearest first. */
    public static List<Crate> crates(ServerLevel level, BlockPos center, int range) {
        List<Crate> out = new java.util.ArrayList<>();
        for (WorkCrateBlockEntity c : WorkCrates.near(level, center, range)) {
            ItemStack sample = WorkCrates.sample(level, c.getBlockPos());
            int held = 0;
            for (int i = 0; i < c.getContainerSize(); i++) if (!sample.isEmpty() && c.getItem(i).is(sample.getItem())) held += c.getItem(i).getCount();
            boolean output = c.mark() == WorkMark.OUT;
            boolean available = !c.isEmpty();
            if (output && available) {
                var selector = ExileServices.itemSelectors().compile(level, sample);
                if (selector.isPresent()) available = c.hasAnyMatching(selector.get());
            }
            out.add(new Crate(c.getBlockPos(), output, available, sample, held));
        }
        return out;
    }

    /** A filtered refill sticks to the first matching variant already there, or previews one without withdrawing it. */
    public static Optional<Want> refill(ServerLevel level, BlockPos stores, int radius, Crate crate,
                                        Predicate<ItemStack> stocked) {
        ItemStack sample = crate.sample();
        if (crate.out() || sample.isEmpty() || !isInCrate(level, crate.pos())) return Optional.empty();
        var selector = ExileServices.itemSelectors().compile(level, sample);
        if (selector.isEmpty()) {
            if (crate.missing() <= 0 || !stocked.test(sample)) return Optional.empty();
            ItemStack literal = sample.copy();
            return Optional.of(new Want(s -> ItemStack.isSameItem(s, literal), literal, crate.missing()));
        }
        if (!(level.getBlockEntity(crate.pos()) instanceof WorkCrateBlockEntity box)) return Optional.empty();
        var match = selector.get();
        ItemStack first = ItemStack.EMPTY;
        int held = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack here = box.getItem(i);
            if (first.isEmpty() && !here.isEmpty() && match.test(here)) first = here.copyWithCount(1);
            if (!first.isEmpty() && ItemStack.isSameItemSameComponents(first, here)) held += here.getCount();
        }
        if (!first.isEmpty() && held >= first.getMaxStackSize()) return Optional.empty();
        ItemStack chosen = first;
        Predicate<ItemStack> accepts = chosen.isEmpty() ? match : s -> ItemStack.isSameItemSameComponents(chosen, s);
        ItemStack preview = ExileServices.stockpiles().takeNear(level, stores, radius, accepts, 1, true);
        if (preview.isEmpty()) return Optional.empty();
        return Optional.of(new Want(s -> ItemStack.isSameItemSameComponents(preview, s), preview,
                preview.getMaxStackSize() - held, true));
    }

    /** Whether the animal ate today (Core's husbandry gate); true without Core, where nothing is gated. */
    public static boolean fed(net.minecraft.world.entity.animal.Animal animal) {
        return !loaded() || com.cybersicilian.exile_core.food.husbandry.Livestock.fed(animal);
    }

    /** Records that the animal ate today, as a trough or a hand feeding it does (a pasture's herder, #2449). */
    public static void ate(net.minecraft.world.entity.animal.Animal animal) {
        if (loaded()) com.cybersicilian.exile_core.food.husbandry.Livestock.ate(animal);
    }

    /** Whether a pail milks this animal: Core's {@code exile_core:milked_when_fed}, else vanilla's cows. */
    public static boolean milked(net.minecraft.world.entity.animal.Animal animal) {
        return loaded() ? animal.getType().is(com.cybersicilian.exile_core.food.husbandry.Livestock.MILKED)
                : animal instanceof net.minecraft.world.entity.animal.Cow;
    }

    private static boolean available(BlockGetter level, BlockPos pos) {
        return !(level instanceof ServerLevel server) || server.isLoaded(pos) && !KeptStores.claimed(server, pos);
    }

    /** Whether the block is a Work Crate chalked "out" (a district's output, #2445). */
    public static boolean isOutCrate(BlockGetter level, BlockPos pos) {
        if (!available(level, pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(WorkRegistry.WORK_CRATE.get()) && state.getValue(WorkCrateBlock.MARK) == WorkMark.OUT;
    }

    /** Whether a crop may be sown at {@code pos} now (Core's season read; true without Core or Serene Seasons). */
    public static boolean inSeason(net.minecraft.world.level.Level level, BlockPos pos, BlockState crop) {
        return !loaded() || com.cybersicilian.exile_core.food.WildHarvest.inSeason(level, pos, crop);
    }

    /**
     * One seed of the line a seed packet pinned near {@code pos} keeps, for a crop of {@code seed}'s kind, the packet
     * paying it (#2713); empty without Core, without Genomics or with no pin in reach.
     */
    public static ItemStack pinnedSeed(ServerLevel level, BlockPos pos, net.minecraft.world.item.Item seed) {
        return loaded() ? com.cybersicilian.exile_core.api.ExileServices.cropTraits().pinnedSeed(level, pos, seed) : ItemStack.EMPTY;
    }

    /** The pin pays only when the plot takes its crop. */
    public static boolean plantPinned(ServerLevel level, BlockPos pos, BlockState young, net.minecraft.world.item.Item seed) {
        return loaded() && com.cybersicilian.exile_core.api.ExileServices.cropTraits().plantPinned(level, pos, young, seed);
    }

    /** Records a crop a hand just planted from {@code seed}, so it grows on the seed's genes (#2713); nothing without Core. */
    public static void planted(ServerLevel level, BlockPos pos, BlockState crop, ItemStack seed) {
        if (loaded()) com.cybersicilian.exile_core.api.ExileServices.cropTraits().planted(level, pos, crop, seed);
    }

    /** A Work Crate chalked "in" or "out", as builders raise one against a workshop's station (#2451); empty without Core. */
    public static Optional<BlockState> crate(boolean in) {
        if (!loaded()) return Optional.empty();
        return Optional.of(WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, in ? WorkMark.IN : WorkMark.OUT));
    }

    /** Chalks {@code sample} on the lid of the Work Crate at {@code pos} when it has none (#2451); false when no crate stands there. */
    public static boolean chalk(ServerLevel level, BlockPos pos, ItemStack sample) {
        if (!loaded() || !available(level, pos) || !(level.getBlockEntity(pos) instanceof WorkCrateBlockEntity)) return false;
        if (WorkCrates.sample(level, pos).isEmpty()) WorkCrateBlock.setSample(level, pos, sample);
        return true;
    }

    /**
     * Readies the station at {@code pos} for the order chalked on its out crate (#2800): a grid station (a stump, the
     * prep table) inlays the cells the order's recipe needs, preferring one made from the in crate's {@code sample}
     * alone. False when nothing changed (no grid there, it already fits, or the recipe is past its cap).
     */
    public static boolean readyFor(ServerLevel level, BlockPos pos, ItemStack order, ItemStack sample) {
        return loaded() && level.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity grid
                && grid.inlayFor(order, sample);
    }

    /** Whether the station at {@code pos} would work toward its order: any next step but a refusal. */
    public static boolean takesOrder(ServerLevel level, BlockPos pos) {
        return loaded() && Workables.at(level, pos).map(w -> !(w.next(level, pos) instanceof Step.Blocked)).orElse(false);
    }

    /** Whether the block is a Work Crate chalked "in" (a squad's supply crate, #1049); the client asks it too. */
    public static boolean isInCrate(BlockGetter level, BlockPos pos) {
        if (!available(level, pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(WorkRegistry.WORK_CRATE.get()) && state.getValue(WorkCrateBlock.MARK) == WorkMark.IN;
    }

    /** A fitted assignment is present but closed. Absence would authorize fallback to the home stores. */
    public static Optional<IItemHandler> purse(ServerLevel level, BlockPos crate) {
        if (KeptStores.claimed(level, crate)) return Optional.of(EmptyItemHandler.INSTANCE);
        if (!level.isLoaded(crate) || !(level.getBlockEntity(crate) instanceof WorkCrateBlockEntity c) || c.mark() != WorkMark.IN) {
            return Optional.empty();
        }
        return Optional.of(WorkCrates.worker(c));
    }

    /** Takes up to {@code amount} matching items out of a crate's slots; empty if none. */
    public static ItemStack take(IItemHandler crate, Predicate<ItemStack> what, int amount) {
        for (int i = 0; i < crate.getSlots(); i++) {
            if (!crate.getStackInSlot(i).isEmpty() && what.test(crate.getStackInSlot(i))) return crate.extractItem(i, amount, false);
        }
        return ItemStack.EMPTY;
    }

    /** Takes the first stack out of a crate (a hauler's armful), past the lid's rules as a worker would. */
    public static ItemStack takeOut(ServerLevel level, BlockPos crate) {
        if (!isOutCrate(level, crate) || !(level.getBlockEntity(crate) instanceof WorkCrateBlockEntity c))
            return ItemStack.EMPTY;
        var selector = WorkCrates.selector(level, crate);
        IItemHandler out = WorkCrates.worker(c);
        for (int i = 0; i < out.getSlots(); i++) {
            ItemStack here = out.getStackInSlot(i);
            if (!here.isEmpty() && (selector.isEmpty() || selector.get().test(here)))
                return out.extractItem(i, here.getCount(), false);
        }
        return ItemStack.EMPTY;
    }

    /** Puts a stack into a crate; returns what didn't fit (all of it when the crate is gone). */
    public static ItemStack fill(ServerLevel level, BlockPos crate, ItemStack stack) {
        if (!available(level, crate) || !(level.getBlockEntity(crate) instanceof WorkCrateBlockEntity c)) return stack;
        if (c.mark() == WorkMark.IN && WorkCrates.selector(level, crate).filter(rule -> !rule.test(stack)).isPresent())
            return stack;
        return ItemHandlerHelper.insertItem(WorkCrates.worker(c), stack, false);
    }

    private static Worker worker(ServerLevel level, BlockPos station, PathfinderMob mob, ToIntFunction<String> levelIn) {
        return Worker.mob(mob, skill -> levelIn.applyAsInt(skill.id()),
                stack -> ItemHandlerHelper.insertItem(WorkCrates.output(level, station), stack, false));
    }

    private static List<ItemStack> wanted(StationWork.Result r) {
        return switch (r.step().orElse(null)) {
            case Step.Load load -> load.ghosts();
            case Step.Stroke stroke -> stroke.ghosts();
            case null, default -> List.of();
        };
    }

    private static Optional<BlockPos> crate(ServerLevel level, BlockPos station, WorkMark mark) {
        for (WorkCrateBlockEntity crate : WorkCrates.around(level, station)) {
            if (crate.mark() == mark) return Optional.of(crate.getBlockPos());
        }
        return Optional.empty();
    }
}

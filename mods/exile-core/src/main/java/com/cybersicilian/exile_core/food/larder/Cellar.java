package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.Pickling;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.pickle.PickleRegistry;
import com.cybersicilian.exile_core.food.pickle.PicklingCrockBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.process.hub.HubStores;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The cellar (#2672, docs/process-command-centers.md): the larder as the hub of the vessels around it. Its courier
 * ({@link Carry}) hangs salted cuts from the cupboards (any container within {@link #RADIUS}) on free hooks, keeps each
 * pickling crock going with the produce it last held (vinegar first, then the produce, the lid when no more comes), and
 * carries cured cuts and finished pickles to the cupboards. It works through the vessels' own calls, so a cure and a
 * pickle take their full days ({@link Curing#CURE_DAYS}, {@link Pickling#DAYS}) and the cool-room rule is unchanged.
 * A crock's kind is picked by putting its first produce in by hand; the courier never starts a crock on its own, so the
 * produce in the cupboards is not pickled unasked. Cheese wheels age by hand. Other mods' kegs and barrels
 * ({@link Ferment}, #2731) are vessels too, in every mode but by hand: their ferments are started by hand and take
 * their own time, and the courier carries what they have finished to the cupboards. A keg that has fermented once is
 * kept going like a crock (#2739, Ian 2026-12-11): once it stands idle the courier lays its last batch's inputs back in
 * and fills its base by bucket from the cupboards ({@link Ferment#refill}), but only when the cupboards hold the whole
 * batch, so no keg is left half laid.
 *
 * <p>Every vessel at work is a row on the Jobs band: filled, curing or pickling with days left, ready (lit); carries are
 * rows of their own. State lives in the larder's panel data under {@link #TAG}; server side.
 */
final class Cellar {
    /** Cure and pickle (default), cure only, pickle only, or by hand. */
    enum Mode {
        BOTH, CURE, PICKLE, HAND;

        boolean cures() { return this == BOTH || this == CURE; }

        boolean pickles() { return this == BOTH || this == PICKLE; }
    }

    static final MachineSettings.Def SETTING = new MachineSettings.Def("cellar", Items.BARREL, CellarPanel.KEY + "setting.cellar", 4);
    static final String TAG = "cellar";
    /** How far from the larder the cellar reaches, across and down/up. */
    static final int RADIUS = 6, BELOW = 2, ABOVE = 3;
    /** How often an idle courier looks for its next carry. */
    static final int DECIDE_EVERY = 20;
    /** Why a vessel waits (keys under {@code exile_core.hub.why.}). */
    static final String VINEGAR = "vinegar", CHESTS_FULL = "chests_full", WARM = "warm", BY_HAND = "by_hand";
    private static final String CARRY = "carry", WHY = "why", IDLE = "idle", KINDS = "kinds",
            OUT = "out", HANG = "hang", POUR = "pour", PRODUCE = "produce", REFILL = "refill";

    private Cellar() {}

    /** A vessel's row on the board: what is in it, what comes out, and where it is. */
    record Vessel(ItemStack shown, ItemStack product, BlockPos at) {}

    /** The vessels in reach: crocks, larders (the hub's own among them) and other mods' ferments. */
    record Vessels(List<PicklingCrockBlockEntity> crocks, List<LarderBlockEntity> larders, List<BlockEntity> ferments) {}

    static Mode mode(int option) { return Mode.values()[Math.floorMod(option, Mode.values().length)]; }

    static Vessels vessels(ServerLevel level, BlockPos centre) {
        return scan(level, centre, null);
    }

    /** A courier needs both groups. A display needs only vessels and skips capability lookups. */
    private static Vessels scan(ServerLevel level, BlockPos centre, List<HubStores.Bin> bins) {
        List<PicklingCrockBlockEntity> crocks = new ArrayList<>();
        List<LarderBlockEntity> larders = new ArrayList<>();
        List<BlockEntity> ferments = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-RADIUS, -BELOW, -RADIUS), centre.offset(RADIUS, ABOVE, RADIUS))) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof PicklingCrockBlockEntity c) crocks.add(c);
            else if (be instanceof LarderBlockEntity l) larders.add(l);
            else if (be != null && Ferment.any(be)) ferments.add(be);
            else if (bins != null && be != null) HubStores.collect(level, p, be, bins);
        }
        return new Vessels(crocks, larders, ferments);
    }

    static List<HubStores.Bin> cupboards(ServerLevel level, BlockPos centre) {
        return HubStores.around(level, centre, RADIUS, BELOW, ABOVE,
                be -> be instanceof PicklingCrockBlockEntity || be instanceof LarderBlockEntity || Ferment.any(be));
    }

    // --- the courier --------------------------------------------------------------------------------------------

    /** One tick of the cellar. True when its state changed (save the larder). */
    static boolean tick(ServerLevel level, LarderBlockEntity hub, CompoundTag data, Mode mode) {
        CompoundTag cellar = data.getCompound(TAG);
        boolean changed = false;
        Optional<Carry> carry = Carry.read(cellar, CARRY, level.registryAccess());
        if (carry.isPresent()) {
            Optional<Carry> on = carry.get().step(level);
            if (on.isPresent()) on.get().write(cellar, CARRY, level.registryAccess());
            else {
                cellar.remove(CARRY);
                arrive(level, hub.getBlockPos(), carry.get());
                cellar.putInt(IDLE, 0);
                changed = true;
            }
        } else if (mode != Mode.HAND) {
            int idle = cellar.getInt(IDLE);   // its own clock, so a GameTest can tick it in a loop
            if (idle > 0) cellar.putInt(IDLE, idle - 1);
            else {
                String why = plan(level, hub.getBlockPos(), cellar, mode);
                changed |= cellar.contains(CARRY) || !why.equals(cellar.getString(WHY));
                cellar.putString(WHY, why);
                cellar.putInt(IDLE, DECIDE_EVERY);
            }
        }
        data.put(TAG, cellar);
        return changed;
    }

    /**
     * Starts the next carry: finished goods out first, then cuts to hooks, then crocks kept going, then started kegs
     * kept going. Else why it waits.
     */
    private static String plan(ServerLevel level, BlockPos hub, CompoundTag cellar, Mode mode) {
        List<HubStores.Bin> bins = new ArrayList<>();
        Vessels v = scan(level, hub, bins);
        CompoundTag kinds = cellar.getCompound(KINDS);
        for (PicklingCrockBlockEntity c : v.crocks()) {
            if (!c.food().isEmpty()) kinds.putString(key(c), BuiltInRegistries.ITEM.getKey(c.food().getItem()).toString());
        }
        cellar.put(KINDS, kinds);
        String why = "";
        for (BlockEntity be : v.ferments()) {   // a finished ferment out, in the mod's own time
            Optional<Ferment> f = Ferment.of(be);
            ItemStack done = f.isPresent() ? f.get().ready(level, be.getBlockPos()) : ItemStack.EMPTY;
            if (done.isEmpty()) continue;
            Optional<HubStores.Bin> to = HubStores.roomFor(bins, done);
            if (to.isEmpty()) return CHESTS_FULL;
            return go(level, cellar, OUT, f.get().takeReady(level, be.getBlockPos()), be.getBlockPos(), to.get().at());
        }
        for (PicklingCrockBlockEntity c : mode.pickles() ? v.crocks() : List.<PicklingCrockBlockEntity>of()) {
            if (c.food().isEmpty() || !c.ready()) continue;
            Optional<HubStores.Bin> to = HubStores.roomFor(bins, c.food());
            if (to.isEmpty()) return CHESTS_FULL;
            return go(level, cellar, OUT, c.release(), c.getBlockPos(), to.get().at());
        }
        for (LarderBlockEntity l : mode.cures() ? v.larders() : List.<LarderBlockEntity>of()) {
            Optional<CuringRack.Mark> cured = l.rack().marks(false).stream().filter(CuringRack.Mark::cured).findFirst();
            if (cured.isEmpty()) continue;
            Optional<HubStores.Bin> to = HubStores.roomFor(bins, cured.get().item());
            if (to.isEmpty()) return CHESTS_FULL;
            return go(level, cellar, OUT, l.takeCured(), l.getBlockPos(), to.get().at());
        }
        for (LarderBlockEntity l : mode.cures() ? v.larders() : List.<LarderBlockEntity>of()) {
            int free = l.rack().size() - l.rack().marks(false).size();
            if (free <= 0) continue;
            Optional<HubStores.Taken> cut = HubStores.take(bins, s -> CuringRack.hangable(s) && !CuringRack.cheese(s), free);
            if (cut.isPresent()) return go(level, cellar, HANG, cut.get().stack(), cut.get().from().at(), l.getBlockPos());
        }
        for (PicklingCrockBlockEntity c : mode.pickles() ? v.crocks() : List.<PicklingCrockBlockEntity>of()) {
            Pickling.Crock crock = c.crock();
            Item kind = kind(c, kinds);
            if (crock.sealed() || kind == null) continue;
            Predicate<ItemStack> produce = s -> s.is(kind) && PicklingCrockBlockEntity.picklable(s);
            int avail = HubStores.count(bins, produce);
            if (avail > crock.brine() && crock.takesVinegar()) {
                Optional<HubStores.Taken> vinegar = HubStores.take(bins, s -> s.is(PickleRegistry.VINEGAR), 1);
                if (vinegar.isPresent()) return go(level, cellar, POUR, vinegar.get().stack(), vinegar.get().from().at(), c.getBlockPos());
                if (crock.brine() <= 0) why = VINEGAR;
            }
            if (avail > 0 && crock.brine() > 0) {
                Optional<HubStores.Taken> got = HubStores.take(bins, produce, crock.brine());
                if (got.isPresent()) return go(level, cellar, PRODUCE, got.get().stack(), got.get().from().at(), c.getBlockPos());
            }
            if (avail <= 0 && crock.pieces() > 0 && c.seal()) return "";   // no more coming: the lid goes on, as by hand
        }
        for (BlockEntity be : v.ferments()) {   // a started ferment kept going: its last batch laid in again (#2739)
            Optional<Ferment> f = Ferment.of(be);
            List<Predicate<ItemStack>> needs = f.isPresent() ? f.get().refill(level, be) : List.<Predicate<ItemStack>>of();
            if (needs.isEmpty() || !holdsAll(bins, needs)) continue;
            Optional<HubStores.Taken> load = HubStores.take(bins, needs.get(0), 1);
            if (load.isPresent()) return go(level, cellar, REFILL, load.get().stack(), load.get().from().at(), be.getBlockPos());
        }
        return why;
    }

    /** Whether the cupboards hold something for every one of {@code needs} at once, no item counted twice. */
    private static boolean holdsAll(List<HubStores.Bin> bins, List<Predicate<ItemStack>> needs) {
        List<ItemStack> have = new ArrayList<>();
        for (HubStores.Bin b : bins) {
            for (int i = 0; i < b.items().getSlots(); i++) {
                ItemStack s = b.items().getStackInSlot(i);
                if (!s.isEmpty()) have.add(s.copy());
            }
        }
        for (Predicate<ItemStack> need : needs) {
            Optional<ItemStack> hit = have.stream().filter(s -> !s.isEmpty() && need.test(s)).findFirst();
            if (hit.isEmpty()) return false;
            hit.get().shrink(1);
        }
        return true;
    }

    private static String go(ServerLevel level, CompoundTag cellar, String kind, ItemStack item, BlockPos from, BlockPos to) {
        Carry.start(kind, item, from, to).write(cellar, CARRY, level.registryAccess());
        return "";
    }

    /**
     * The carry is set down: goods into a cupboard, cuts on hooks, vinegar and produce into the crock, a refill into
     * its keg; the rest goes back.
     */
    private static void arrive(ServerLevel level, BlockPos hub, Carry c) {
        List<HubStores.Bin> bins = cupboards(level, hub);
        ItemStack item = c.item();
        BlockEntity at = level.getBlockEntity(c.to());
        switch (c.kind()) {
            case OUT -> HubStores.store(level, bins, c.to(), item);
            case HANG -> {
                if (at instanceof LarderBlockEntity l) while (!item.isEmpty() && l.hang(item)) { /* one cut a hook */ }
                HubStores.store(level, bins, c.from(), item);
            }
            case REFILL -> {
                ItemStack back = at == null ? ItemStack.EMPTY
                        : Ferment.of(at).map(f -> f.load(level, c.to(), item)).orElse(ItemStack.EMPTY);
                HubStores.store(level, bins, c.from(), back);   // the emptied bucket
                HubStores.store(level, bins, c.from(), item);   // what the vessel would not take
            }
            case POUR -> {
                if (at instanceof PicklingCrockBlockEntity crock && crock.pour()) {
                    item.shrink(1);
                    HubStores.store(level, bins, c.from(), new ItemStack(Items.GLASS_BOTTLE));
                }
                HubStores.store(level, bins, c.from(), item);
            }
            default -> {
                if (at instanceof PicklingCrockBlockEntity crock) crock.add(item);
                HubStores.store(level, bins, c.from(), item);
            }
        }
    }

    private static String key(BlockEntity be) { return Long.toString(be.getBlockPos().asLong()); }

    /** What a crock pickles: what is in it, else what it last held; null when it has never been started. */
    private static Item kind(PicklingCrockBlockEntity c, CompoundTag kinds) {
        if (!c.food().isEmpty()) return c.food().getItem();
        ResourceLocation id = ResourceLocation.tryParse(kinds.getString(key(c)));
        return id == null || !kinds.contains(key(c)) ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
    }

    // --- the board ----------------------------------------------------------------------------------------------

    /** Every vessel at work and every carry, as jobs: filled, curing or pickling, ready. */
    static List<StageBoard.Entry<Vessel>> entries(ServerLevel level, LarderBlockEntity hub, CompoundTag data, Mode mode) {
        CompoundTag cellar = data.getCompound(TAG);
        String why = cellar.getString(WHY);
        long today = FoodStacks.today(level);
        Vessels v = vessels(level, hub.getBlockPos());
        List<StageBoard.Entry<Vessel>> out = new ArrayList<>();
        for (PicklingCrockBlockEntity c : v.crocks()) {
            if (c.food().isEmpty()) continue;
            Pickling.Crock crock = c.crock();
            Vessel key = new Vessel(c.food().copy(), c.food().copy(), c.getBlockPos());
            int whole = (int) Pickling.DAYS * HubBoard.DAY_TICKS;
            if (c.ready()) out.add(job(key, "pickle", whole, 2, 0, CHESTS_FULL.equals(why) && mode.pickles() ? why : null));
            else if (crock.sealed()) out.add(job(key, "pickle", whole, 1, days(crock.sealedDay() + Pickling.DAYS - today), null));
            else out.add(job(key, "pickle", whole, 0, ProcessJob.MIN_CARRY_TICKS,
                    !mode.pickles() ? BY_HAND : VINEGAR.equals(why) ? why : null));
        }
        for (LarderBlockEntity l : v.larders()) {
            boolean cool = Curing.cool(RoomClimates.at(level, l.getBlockPos(), RoomClimate.AVERAGE_SUN).storage());
            for (CuringRack.Mark m : l.rack().marks(false)) {
                if (CuringRack.cheese(m.item())) continue;   // a wheel ages by hand
                Vessel key = new Vessel(m.item(), m.item(), l.getBlockPos());
                int whole = (int) Curing.CURE_DAYS * HubBoard.DAY_TICKS;
                if (m.cured()) out.add(job(key, "cure", whole, 2, 0, CHESTS_FULL.equals(why) && mode.cures() ? why : null));
                else out.add(job(key, "cure", whole, 1, days((long) Math.ceil(Curing.CURE_DAYS - m.days())), cool ? null : WARM));
            }
        }
        for (BlockEntity be : v.ferments()) ferment(level, be, mode, why).ifPresent(out::add);
        Carry.read(cellar, CARRY, level.registryAccess()).ifPresent(c -> {
            Vessel key = new Vessel(c.item(), c.item(), c.to());
            List<ProcessJob.Stage> stages = List.of(new ProcessJob.Stage(ProcessJob.Kind.CARRY, c.kind(), c.total()), ProcessJob.Stage.collect());
            if (!POUR.equals(c.kind())) out.add(new StageBoard.Entry<>(key, ProcessJob.restore(stages, 0, c.left(), null)));
        });
        return out;
    }

    /** A keg's or barrel's row: fermenting with its time left, or ready (lit); none while it is idle or unread. */
    private static Optional<StageBoard.Entry<Vessel>> ferment(ServerLevel level, BlockEntity be, Mode mode, String why) {
        Optional<Ferment> f = Ferment.of(be);
        if (f.isEmpty()) return Optional.empty();
        ItemStack done = f.get().ready(level, be.getBlockPos());
        Ferment.Clock clock = f.get().clock(be);
        if (done.isEmpty() && clock == null) return Optional.empty();
        ItemStack brewing = done.isEmpty() ? f.get().brewing(level, be) : done.copy();
        if (brewing.isEmpty()) brewing = new ItemStack(be.getBlockState().getBlock().asItem());
        Vessel key = new Vessel(brewing, brewing, be.getBlockPos());
        int whole = clock != null ? clock.whole() : ProcessJob.MIN_CARRY_TICKS;
        return Optional.of(done.isEmpty() ? job(key, "ferment", whole, 1, clock.left(), null)
                : job(key, "ferment", whole, 2, 0, CHESTS_FULL.equals(why) && mode != Mode.HAND ? why : null));
    }

    private static int days(long days) { return (int) Math.max(1, days) * HubBoard.DAY_TICKS; }

    /** A vessel's job: filled ({@code index} 0), curing or pickling for {@code whole} ticks (1), ready (2). */
    private static StageBoard.Entry<Vessel> job(Vessel key, String what, int whole, int index, int left, String why) {
        List<ProcessJob.Stage> stages = List.of(ProcessJob.Stage.carry(ProcessJob.MIN_CARRY_TICKS), ProcessJob.Stage.work(what, whole),
                ProcessJob.Stage.collect());
        return new StageBoard.Entry<>(key, ProcessJob.restore(stages, index, left, why));
    }

    /** A carry shows what is carried, the work the vessel doing it, ready the goods. */
    private static ItemStack icon(ServerLevel level, Vessel v, StageBoard.Chip chip) {
        return switch (chip.kind()) {
            case CARRY, COLLECT -> v.product();
            case WORK -> new ItemStack(level.getBlockState(v.at()).getBlock().asItem());
        };
    }

    static HubBoard.Lookups<Vessel> lookups(ServerLevel level) {
        return new HubBoard.Lookups<>(Vessel::product, Vessel::at, (v, chip) -> icon(level, v, chip));
    }
}

package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.DryingRackTakes;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The textile room as a process hub (#2676, docs/process-command-centers.md): the loom table picks, a courier carries.
 * A pick is one hide's worth of a rack product in {@code #exile_core:textile/rack_goods} (leather, rawhide strips, a
 * rug), made from the room's shelves. The courier ({@link Courier}) takes the hide off a shelf and hangs it on a free
 * drying rack within {@link #RADIUS} of the loom, through the rack's own item handler (one item, as a hand hangs it), so
 * the rack dries it on its own clock at its own rate ({@link DryingRacks}); nothing here adds or takes a tick. A raw hide
 * for leather is barked first, at the loom, by the hand's own crafting recipe ({@link #BARKING}: a hide and two bark
 * strips, made at once as a grid makes it). When the rack has dried it the courier takes it down and sets it on the
 * shelf nearest the loom; leather pays the picker Tailoring as a hand's take does ({@link DryingRackTakes#tanned}).
 * A dyed pick goes by a dye vat of the room before the shelf ({@link TextileDye}, #2740). One courier, one carry at a time.
 *
 * <p>Every job is a row on the Jobs band (barked, hung, drying with time left and rate, carried to the loom, done), and
 * every hide hung by hand on a rack in reach is a row too (drying, ready to take). Racks still work by hand: the courier
 * never takes a hide it did not hang. State lives in the loom's panel data under {@link #TAG}; server side.
 */
final class TextileHub {
    static final String TAG = "textile";
    /** How far from the loom the racks it serves stand, across and down/up: the drying yard outside the room. */
    static final int RADIUS = 6, BELOW = 3, ABOVE = 2;
    /** How often an idle courier looks for its next carry. */
    static final int DECIDE_EVERY = 20;
    /** Why a job waits (keys under {@code exile_core.hub.why.}). */
    static final String MISSING = "missing", NO_RACK = "no_rack";
    /** Stage names, the chips' {@code what}. */
    static final String BARK = "bark", HANG = "hang", DRY = "dry", OUT = "out";
    /** The hand's barking recipe: a raw hide and bark strips make a barked hide, which dries to leather. */
    static final ResourceLocation BARKING = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "barked_hide");
    /** What the loom picks: rack products that are the room's work. */
    static final TagKey<Item> GOODS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textile/rack_goods"));
    private static final ResourceLocation BARK_STRIP = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "bark_strip");
    static final String QUEUED = "queued";
    static final String DONE = "done";
    private static final String BARKED = "barked", DRYING = "drying", TAKEN = "collect";
    private static final String JOBS = "jobs", CARRY = "carry", IDLE = "idle", NEXT = "next";

    private TextileHub() {}

    /** A shelf of the room. */
    record Store(BlockPos at, IItemHandler items) {}

    /**
     * What the loom offers: a product, its drying recipe, and how many the shelves can start now; a dyed card also its
     * dye (a colour's name, else "") and, for a good dyed off the shelf ({@link TextileDye#SHELF}), that good.
     */
    record Pick(ItemStack product, ResourceLocation recipe, int can, String dye, ItemStack from) {}

    /** A row on the board: what it makes, what hangs, where it is now, and its dye ("" for none). */
    record Hide(ItemStack product, ItemStack input, BlockPos at, String dye) {}

    /** A picked job, as saved. {@code input} is what is carried or hangs; {@code at} where it is now; {@code dye} its colour or "". */
    record Job(int id, ResourceLocation recipe, ItemStack product, ItemStack input, String stage, boolean barks, BlockPos at,
               @Nullable UUID picker, String why, String dye) {
        Job moved(String stage, ItemStack input, BlockPos at) { return new Job(id, recipe, product, input, stage, barks, at, picker, "", dye); }

        Job waiting(String why) { return new Job(id, recipe, product, input, stage, barks, at, picker, why, dye); }

        Job barked() { return new Job(id, recipe, product, input, stage, true, at, picker, why, dye); }

        /** Whether the job ends at a dye vat (#2740). */
        boolean dyes() { return !dye.isEmpty(); }

        /** Whether it is a good dyed off the shelf, with no rack in its road. */
        boolean shelf() { return recipe.equals(TextileDye.SHELF); }

        CompoundTag save(HolderLookup.Provider reg) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", id);
            c.putString("recipe", recipe.toString());
            c.put("product", product.saveOptional(reg));
            c.put("input", input.saveOptional(reg));
            c.putString("stage", stage);
            c.putBoolean("barks", barks);
            c.putLong("at", at.asLong());
            if (picker != null) c.putUUID("picker", picker);
            c.putString("why", why);
            c.putString("dye", dye);
            return c;
        }

        static Job load(CompoundTag c, HolderLookup.Provider reg) {
            return new Job(c.getInt("id"), ResourceLocation.parse(c.getString("recipe")), ItemStack.parseOptional(reg, c.getCompound("product")),
                    ItemStack.parseOptional(reg, c.getCompound("input")), c.getString("stage"), c.getBoolean("barks"), BlockPos.of(c.getLong("at")),
                    c.hasUUID("picker") ? c.getUUID("picker") : null, c.getString("why"), c.getString("dye"));
        }
    }

    /** The one carry under way: whose job, which stage, the item, from and to, and its ticks. */
    record Carry(int job, String kind, ItemStack item, BlockPos from, BlockPos to, int total, int left) {
        static Carry start(int job, String kind, ItemStack item, BlockPos from, BlockPos to) {
            int t = Courier.ticks(from, to);
            return new Carry(job, kind, item, from, to, t, t);
        }

        void write(CompoundTag hub, HolderLookup.Provider reg) {
            CompoundTag c = new CompoundTag();
            c.putInt("job", job);
            c.putString("kind", kind);
            c.put("item", item.saveOptional(reg));
            c.putLong("from", from.asLong());
            c.putLong("to", to.asLong());
            c.putInt("total", total);
            c.putInt("left", left);
            hub.put(CARRY, c);
        }

        static Optional<Carry> read(CompoundTag hub, HolderLookup.Provider reg) {
            if (!hub.contains(CARRY, Tag.TAG_COMPOUND)) return Optional.empty();
            CompoundTag c = hub.getCompound(CARRY);
            return Optional.of(new Carry(c.getInt("job"), c.getString("kind"), ItemStack.parseOptional(reg, c.getCompound("item")),
                    BlockPos.of(c.getLong("from")), BlockPos.of(c.getLong("to")), Math.max(1, c.getInt("total")), c.getInt("left")));
        }
    }

    // --- the room ------------------------------------------------------------------------------------------------

    /** The room's shelves (its storage), in the scan's order. */
    static List<Store> stores(ServerLevel level, BlockPos loom) {
        List<Store> out = new ArrayList<>();
        for (Map.Entry<Pos, Set<String>> e : TextileRoom.room(level, loom).blocks().entrySet()) {
            if (!e.getValue().contains(WorkshopScanner.STORAGE)) continue;
            BlockPos p = new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z());
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (h != null) out.add(new Store(p, h));
        }
        return out;
    }

    /** The drying racks in reach of the loom, nearest rows first. */
    static List<DryingRacks.Rack> racks(ServerLevel level, BlockPos loom) {
        List<DryingRacks.Rack> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(loom.offset(-RADIUS, -BELOW, -RADIUS), loom.offset(RADIUS, ABOVE, RADIUS))) {
            if (!level.getBlockState(p).is(DryingRacks.RACKS)) continue;
            DryingRacks.Rack r = DryingRacks.read(level, p);
            if (r != null) out.add(r);
        }
        return out;
    }

    /** Every product the loom can start now, one card each, its count how many the shelves hold makings for. */
    static List<Pick> picks(ServerLevel level, BlockPos loom) {
        List<Store> stores = stores(level, loom);
        Optional<RecipeHolder<?>> bark = level.getRecipeManager().byKey(BARKING);
        Map<Item, Pick> out = new LinkedHashMap<>();
        for (RecipeHolder<?> r : DryingRacks.recipes(level)) {
            ItemStack result = r.value().getResultItem(level.registryAccess());
            if (!result.is(GOODS) || out.containsKey(result.getItem()) || r.value().getIngredients().isEmpty()) continue;
            Ingredient in = r.value().getIngredients().get(0);
            int can = count(stores, List.of(in)) + (barks(level, bark, in) ? count(stores, bark.get().value().getIngredients()) : 0);
            if (can > 0) out.put(result.getItem(), new Pick(result.copyWithCount(Math.min(64, can)), r.id(), can, "", ItemStack.EMPTY));
        }
        return TextileDye.picks(level, loom, List.copyOf(out.values()), stores);
    }

    /** Queues the {@code index}th of {@link #picks} for {@code picker}; false when it is gone or the queue is full. */
    static boolean pick(ServerLevel level, BlockPos loom, CompoundTag hub, int index, @Nullable UUID picker) {
        List<Pick> picks = picks(level, loom);
        if (index < 0 || index >= picks.size()) return false;
        HolderLookup.Provider reg = level.registryAccess();
        List<Job> jobs = new ArrayList<>(jobs(hub, reg).stream().filter(j -> !DONE.equals(j.stage())).toList());   // the last picks' done rows go
        if (jobs.size() >= StageBoard.MAX_ROWS) return false;
        Pick p = picks.get(index);
        ItemStack input = !p.from().isEmpty() ? p.from().copyWithCount(1)
                : level.getRecipeManager().byKey(p.recipe()).map(h -> first(h.value().getIngredients().get(0))).orElse(ItemStack.EMPTY);
        int id = hub.getInt(NEXT) + 1;
        hub.putInt(NEXT, id);
        jobs.add(new Job(id, p.recipe(), p.product().copyWithCount(1), input, QUEUED, false, loom.immutable(), picker, "", p.dye()));
        put(hub, jobs, reg);
        hub.putInt(IDLE, 0);
        return true;
    }

    /** Whether the hub has work under way (a carry, or a job not done): only then does it need ticking. */
    static boolean busy(CompoundTag hub) {
        if (hub.contains(CARRY)) return true;
        for (Tag t : hub.getList(JOBS, Tag.TAG_COMPOUND)) if (!DONE.equals(((CompoundTag) t).getString("stage"))) return true;
        return false;
    }

    // --- the courier ---------------------------------------------------------------------------------------------

    /** One tick of the hub. True when its state changed (save and sync it). */
    static boolean tick(ServerLevel level, BlockPos loom, CompoundTag hub) {
        HolderLookup.Provider reg = level.registryAccess();
        Optional<Carry> carry = Carry.read(hub, reg);
        if (carry.isPresent()) {
            Carry c = carry.get();
            if (c.left() > 1) {
                new Carry(c.job(), c.kind(), c.item(), c.from(), c.to(), c.total(), c.left() - 1).write(hub, reg);
                Courier.step(level, c.from(), c.to(), c.item(), 1 - (c.left() - 1) / (double) c.total(), level.getGameTime());
                return false;
            }
            hub.remove(CARRY);
            Courier.arrive(level, c.to());
            arrive(level, loom, hub, c);
            hub.putInt(IDLE, 0);   // set down: the next carry is planned at once
            return true;
        }
        int idle = hub.getInt(IDLE);   // counted here, not from the game time, so a GameTest can tick it in a loop
        if (idle > 0) {
            hub.putInt(IDLE, idle - 1);
            return false;
        }
        hub.putInt(IDLE, DECIDE_EVERY);
        Tag before = hub.getList(JOBS, Tag.TAG_COMPOUND).copy();
        plan(level, loom, hub);
        return hub.contains(CARRY) || !before.equals(hub.getList(JOBS, Tag.TAG_COMPOUND));
    }

    /** Starts the next carry: a dry hide down first, then a barked hide up, then the first queued pick. */
    private static void plan(ServerLevel level, BlockPos loom, CompoundTag hub) {
        HolderLookup.Provider reg = level.registryAccess();
        List<Job> jobs = new ArrayList<>(jobs(hub, reg));
        if (jobs.isEmpty()) return;
        List<Store> stores = stores(level, loom);
        List<DryingRacks.Rack> racks = racks(level, loom);
        jobs.removeIf(j -> DRYING.equals(j.stage()) && rackAt(racks, j.at()).map(DryingRacks.Rack::empty).orElse(true));   // taken by hand
        try {
            for (int i = 0; i < jobs.size(); i++) {
                Job j = jobs.get(i);
                Optional<DryingRacks.Rack> r = DRYING.equals(j.stage()) ? rackAt(racks, j.at()) : Optional.empty();
                if (r.isEmpty() || !DryingRacks.done(level, r.get())) continue;
                Optional<BlockPos> to = j.dyes() ? TextileDye.vat(level, loom, j.dye()).map(TextileDye.Vat::at) : Optional.of(shelf(stores, loom));
                if (to.isEmpty()) {   // dry, and no vat holds its dye: it stays on the rack
                    jobs.set(i, j.waiting(TextileDye.NO_VAT));
                    continue;
                }
                ItemStack got = r.get().slot().extractItem(0, 1, false);
                if (got.isEmpty()) continue;
                credit(level, j, got);
                jobs.set(i, j.moved(OUT, got, to.get()));
                Carry.start(j.id(), j.dyes() ? TextileDye.DYE : OUT, got, r.get().at(), to.get()).write(hub, reg);
                return;
            }
            if (TextileDye.plan(level, loom, hub, jobs, stores)) return;
            Optional<DryingRacks.Rack> free = racks.stream().filter(r -> r.empty() && !r.wet()).findFirst();
            for (int i = 0; i < jobs.size(); i++) {
                Job j = jobs.get(i);
                if (!BARKED.equals(j.stage())) continue;
                if (free.isEmpty()) {
                    jobs.set(i, j.waiting(NO_RACK));
                    continue;
                }
                jobs.set(i, j.moved(BARKED, j.input(), free.get().at()));
                Carry.start(j.id(), HANG, j.input(), loom, free.get().at()).write(hub, reg);
                return;
            }
            Optional<RecipeHolder<?>> bark = level.getRecipeManager().byKey(BARKING);
            for (int i = 0; i < jobs.size(); i++) {
                Job j = jobs.get(i);
                if (!QUEUED.equals(j.stage()) || j.shelf()) continue;
                if (free.isEmpty()) {
                    jobs.set(i, j.waiting(NO_RACK));
                    continue;
                }
                Optional<RecipeHolder<?>> recipe = level.getRecipeManager().byKey(j.recipe());
                if (recipe.isEmpty() || recipe.get().value().getIngredients().isEmpty()) {
                    jobs.set(i, j.waiting(MISSING));
                    continue;
                }
                Ingredient in = recipe.get().value().getIngredients().get(0);
                Optional<Got> direct = Optional.ofNullable(find(stores, List.of(in), new HashMap<>())).map(l -> l.get(0));
                if (direct.isPresent()) {
                    // Use the dry part of a mixed yard first. Leave the leather on the shelf if none is dry.
                    DryingRacks.Rack target = free.get();
                    if (j.input().is(Items.LEATHER)) {
                        target = racks.stream().filter(r -> r.empty() && !r.wet()
                                && com.cybersicilian.exile.rules.CampRules.dryingRate(r.weather(), true) > 0)
                                .findFirst().orElse(null);
                        if (target == null) {
                            jobs.set(i, j.waiting("dry_air"));
                            continue;
                        }
                    }
                    ItemStack hide = direct.get().from().items().extractItem(direct.get().slot(), 1, false);
                    if (hide.isEmpty()) continue;
                    jobs.set(i, j.moved(QUEUED, hide, target.at()));
                    Carry.start(j.id(), HANG, hide, direct.get().from().at(), target.at()).write(hub, reg);
                    return;
                }
                List<Got> makings = barks(level, bark, in) ? find(stores, bark.get().value().getIngredients(), new HashMap<>()) : null;
                if (makings == null) {
                    jobs.set(i, j.waiting(MISSING));
                    continue;
                }
                ItemStack shown = ItemStack.EMPTY;
                for (Got g : makings) {
                    ItemStack one = g.from().items().extractItem(g.slot(), 1, false);
                    if (shown.isEmpty()) shown = one;
                }
                jobs.set(i, j.barked().moved(QUEUED, shown, loom));
                Carry.start(j.id(), BARK, shown, makings.get(0).from().at(), loom).write(hub, reg);
                return;
            }
        } finally {
            put(hub, jobs, reg);
        }
    }

    /** The carry is set down: makings are barked at the loom, a hide hangs, a dry one goes on the shelf. */
    private static void arrive(ServerLevel level, BlockPos loom, CompoundTag hub, Carry c) {
        HolderLookup.Provider reg = level.registryAccess();
        List<Job> jobs = new ArrayList<>(jobs(hub, reg));
        List<Store> stores = stores(level, loom);
        int i = 0;
        while (i < jobs.size() && jobs.get(i).id() != c.job()) i++;
        if (i == jobs.size()) {   // its job went (the loom was cleared): what it carried goes on a shelf
            store(level, stores, loom, c.item());
            return;
        }
        Job j = jobs.get(i);
        switch (c.kind()) {
            case BARK -> {
                ItemStack barked = level.getRecipeManager().byKey(BARKING)
                        .map(h -> h.value().getResultItem(reg).copyWithCount(1)).orElse(c.item());
                jobs.set(i, j.moved(BARKED, barked, loom));
            }
            case TextileDye.DYE -> jobs.set(i, TextileDye.arrive(level, loom, stores, j, c));
            case HANG -> {
                DryingRacks.Rack r = DryingRacks.read(level, c.to());
                ItemStack rest = r != null && r.empty() && !r.wet() ? r.slot().insertItem(0, c.item().copy(), false) : c.item();
                if (rest.isEmpty()) jobs.set(i, j.moved(DRYING, c.item(), c.to()));
                else {   // the rack was taken meanwhile: the hide goes back on a shelf and the job starts again
                    store(level, stores, loom, rest);
                    jobs.set(i, j.moved(QUEUED, j.input(), loom));
                }
            }
            default -> {
                store(level, stores, c.to(), c.item().copy());
                ItemStack spare = TextileRoom.spare(level, loom, j.picker(), c.item());   // the room's tier (#2135)
                if (!spare.isEmpty()) store(level, stores, c.to(), spare);
                jobs.set(i, j.moved(DONE, c.item(), c.to()));
            }
        }
        put(hub, jobs, reg);
    }

    /** Leather off the rack pays the picker Tailoring, as a hand's take pays the taker (the stack is the rack's own). */
    private static void credit(ServerLevel level, Job j, ItemStack got) {
        ServerPlayer p = j.picker() == null ? null : level.getServer().getPlayerList().getPlayer(j.picker());
        if (p != null) DryingRackTakes.tanned(p, got);
    }

    // --- the board -----------------------------------------------------------------------------------------------

    /** Every job, and every hide hung by hand on a rack in reach, as a row of stages. */
    static List<StageBoard.Entry<Hide>> entries(ServerLevel level, BlockPos loom, CompoundTag hub) {
        HolderLookup.Provider reg = level.registryAccess();
        Optional<Carry> carry = Carry.read(hub, reg);
        List<DryingRacks.Rack> racks = racks(level, loom);
        List<StageBoard.Entry<Hide>> out = new ArrayList<>();
        List<BlockPos> claimed = new ArrayList<>();
        for (Job j : jobs(hub, reg)) {
            int dry = level.getRecipeManager().byKey(j.recipe()).map(h -> DryingRacks.ticks(level, h.value())).orElse(DryingRacks.DEFAULT_TICKS);
            List<String> names = names(j);
            int index, left;
            String why = j.why().isEmpty() ? null : j.why();
            int carryTicks = ProcessJob.MIN_CARRY_TICKS;
            Optional<Carry> mine = carry.filter(c -> c.job() == j.id());
            if (mine.isPresent()) {
                index = Math.max(0, names.indexOf(mine.get().kind()));
                left = mine.get().left();
                carryTicks = mine.get().total();
                why = null;
            } else if (DRYING.equals(j.stage())) {
                Optional<DryingRacks.Rack> r = rackAt(racks, j.at());
                claimed.add(j.at());
                boolean done = r.isPresent() && DryingRacks.done(level, r.get());
                index = names.indexOf(DRY) + (done ? 1 : 0);
                left = done ? ProcessJob.MIN_CARRY_TICKS : r.map(DryingRacks.Rack::ticksLeft).orElse(dry);
                if (r.isPresent() && r.get().total() > 0) dry = (int) Math.ceil(r.get().total() / Math.max(0.1, r.get().rate()));
                why = done ? why : r.map(DryingRacks.Rack::pause).orElse(null);
            } else if (DONE.equals(j.stage())) {
                index = names.size() - 1;
                left = 0;
            } else {
                index = TextileDye.DYED.equals(j.stage()) ? names.indexOf(OUT) : BARKED.equals(j.stage()) ? names.indexOf(HANG) : 0;
                left = ProcessJob.MIN_CARRY_TICKS;
            }
            List<ProcessJob.Stage> stages = stages(names, index, carryTicks, dry);
            out.add(new StageBoard.Entry<>(new Hide(j.product(), j.input(), j.at(), j.dye()),
                    ProcessJob.restore(stages, index, Math.min(left, stages.get(index).ticks()), why)));
        }
        for (DryingRacks.Rack r : racks) {   // hides hung by hand: drying, then ready to take
            if (r.empty() || claimed.contains(r.at()) || carry.map(c -> c.to().equals(r.at())).orElse(false)) continue;
            boolean done = DryingRacks.done(level, r);
            ItemStack product = done ? r.hung().copy() : DryingRacks.recipeFor(level, r.hung())
                    .map(h -> h.value().getResultItem(reg).copy()).orElse(r.hung().copy());
            int dry = Math.max(1, (int) Math.ceil(Math.max(1, r.total()) / Math.max(0.1, r.rate())));
            List<ProcessJob.Stage> stages = List.of(ProcessJob.Stage.work(DRY, dry), ProcessJob.Stage.collect());
            out.add(new StageBoard.Entry<>(new Hide(product, r.hung().copy(), r.at(), ""),
                    ProcessJob.restore(stages, done ? 1 : 0, done ? 0 : Math.min(dry, r.ticksLeft()), done ? null : r.pause())));
        }
        return out;
    }

    /** A job's stage names: (bark,) hang, dry, (dye,) out, collect; a good dyed off the shelf only dye, out, collect. */
    private static List<String> names(Job j) {
        List<String> n = new ArrayList<>(6);
        if (!j.shelf()) {
            if (j.barks()) n.add(BARK);
            n.add(HANG);
            n.add(DRY);
        }
        if (j.dyes()) n.add(TextileDye.DYE);
        n.add(OUT);
        n.add(TAKEN);
        return n;
    }

    /** A job's stages by {@link #names}; the carry at {@code index} (if one) as long as its walk. */
    private static List<ProcessJob.Stage> stages(List<String> names, int index, int carryTicks, int dry) {
        List<ProcessJob.Stage> s = new ArrayList<>(names.size());
        for (String n : names)
            s.add(DRY.equals(n) ? ProcessJob.Stage.work(DRY, dry) : TAKEN.equals(n) ? ProcessJob.Stage.collect()
                    : new ProcessJob.Stage(ProcessJob.Kind.CARRY, n, ProcessJob.MIN_CARRY_TICKS));
        if (index < s.size() && s.get(index).kind() == ProcessJob.Kind.CARRY)
            s.set(index, new ProcessJob.Stage(ProcessJob.Kind.CARRY, s.get(index).what(), Math.max(ProcessJob.MIN_CARRY_TICKS, carryTicks)));
        return s;
    }

    /** A carry shows what it carries, the bark the strips, the dye its dye, drying the rack, the carry out the product, done a chest. */
    private static final HubBoard.Lookups<Hide> LOOKUPS = new HubBoard.Lookups<>(Hide::product, Hide::at, (h, chip) ->
            switch (chip.kind()) {
                case CARRY -> BARK.equals(chip.what()) ? barkStrip(h) : HANG.equals(chip.what()) ? h.input()
                        : TextileDye.DYE.equals(chip.what()) ? TextileDye.icon(h.dye()) : h.product();
                case WORK -> DryingRacks.icon();
                case COLLECT -> new ItemStack(Items.CHEST);
            });

    /**
     * The Jobs band: a row per hide, stopped first; a drying chip writes its time left and the rack's rate ("1:40
     * ×1.5"), from the same rule the rack dries by.
     */
    static List<MachinePanel.Job> jobs(ServerLevel level, BlockPos loom, CompoundTag hub) {
        Map<BlockPos, Double> rates = new HashMap<>();
        for (DryingRacks.Rack r : racks(level, loom)) rates.put(r.at(), r.wet() ? 0 : r.rate());
        List<MachinePanel.Job> out = new ArrayList<>();
        for (MachinePanel.Job job : HubBoard.jobs(entries(level, loom, hub), LOOKUPS)) {
            Double rate = job.at() == null ? null : rates.get(job.at());
            if (rate == null) {
                out.add(job);
                continue;
            }
            List<MachinePanel.Chip> chips = job.chips().stream().map(c -> c.kind() == ProcessJob.Kind.WORK
                    && (c.status() == ProcessJob.Status.RUNNING || c.status() == ProcessJob.Status.STOPPED)
                    ? new MachinePanel.Chip(c.icon(), c.kind(), c.status(), rate == 0 ? "×0" : (c.figure() + " " + DryingRacks.rateFigure(rate)).trim(), c.why()) : c).toList();
            out.add(new MachinePanel.Job(job.product(), chips, job.at()));
        }
        return List.copyOf(out);
    }

    // --- helpers -------------------------------------------------------------------------------------------------

    static List<Job> jobs(CompoundTag hub, HolderLookup.Provider reg) {
        List<Job> out = new ArrayList<>();
        for (Tag t : hub.getList(JOBS, Tag.TAG_COMPOUND)) out.add(Job.load((CompoundTag) t, reg));
        return out;
    }

    private static void put(CompoundTag hub, List<Job> jobs, HolderLookup.Provider reg) {
        ListTag list = new ListTag();
        for (Job j : jobs) list.add(j.save(reg));
        hub.put(JOBS, list);
    }

    private static Optional<DryingRacks.Rack> rackAt(List<DryingRacks.Rack> racks, BlockPos at) {
        return racks.stream().filter(r -> r.at().equals(at)).findFirst();
    }

    /** Whether the barking recipe makes what {@code in} takes (leather's barked hide). */
    private static boolean barks(ServerLevel level, Optional<RecipeHolder<?>> bark, Ingredient in) {
        return bark.isPresent() && in.test(bark.get().value().getResultItem(level.registryAccess()));
    }

    /** The shelf nearest the loom; the loom itself (set down there) when the room has none. */
    static BlockPos shelf(List<Store> stores, BlockPos loom) {
        BlockPos best = loom;
        double d = Double.MAX_VALUE;
        for (Store s : stores) {
            if (s.at().distSqr(loom) < d) {
                d = s.at().distSqr(loom);
                best = s.at();
            }
        }
        return best;
    }

    /** Puts {@code stack} in the shelf at {@code first}, else any shelf, else sets it down there. */
    static void store(ServerLevel level, List<Store> stores, BlockPos first, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rest = stack.copy();
        for (Store s : stores) if (s.at().equals(first)) rest = ItemHandlerHelper.insertItem(s.items(), rest, false);
        for (Store s : stores) if (!rest.isEmpty()) rest = ItemHandlerHelper.insertItem(s.items(), rest, false);
        if (!rest.isEmpty()) Block.popResource(level, first, rest);
    }

    private record Got(Store from, int slot) {}

    /** One of each of {@code needs} on the shelves, past what {@code used} holds already (and noted there); null when one is missing. */
    @Nullable
    private static List<Got> find(List<Store> stores, List<Ingredient> needs, Map<Got, Integer> used) {
        List<Got> out = new ArrayList<>();
        for (Ingredient need : needs) {
            if (need.isEmpty()) continue;
            Got found = null;
            search:
            for (Store s : stores) {
                for (int i = 0; i < s.items().getSlots(); i++) {
                    ItemStack st = s.items().getStackInSlot(i);
                    Got g = new Got(s, i);
                    if (!st.isEmpty() && need.test(st) && st.getCount() > used.getOrDefault(g, 0)) {
                        found = g;
                        break search;
                    }
                }
            }
            if (found == null) return null;
            used.merge(found, 1, Integer::sum);
            out.add(found);
        }
        return out.isEmpty() ? null : out;
    }

    /** How many times over the shelves hold {@code needs}, up to a stack. */
    private static int count(List<Store> stores, List<Ingredient> needs) {
        Map<Got, Integer> used = new HashMap<>();
        int n = 0;
        while (n < 64 && find(stores, needs, used) != null) n++;
        return n;
    }

    private static ItemStack first(Ingredient in) {
        ItemStack[] items = in.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0].copyWithCount(1);
    }

    private static ItemStack barkStrip(Hide h) {
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(BARK_STRIP));
        return s.isEmpty() ? h.input() : s;
    }
}

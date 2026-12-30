package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile_core.storage.TableShelf;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Handed;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Kitchen;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.workshop.WorkshopCraft;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.skills.SkillPassives;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import com.cybersicilian.exile_core.compat.fd.FarmersPot;
import com.cybersicilian.exile_core.crafting.RackHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.workshop.WorkshopRack;

/**
 * The Cook's Table's state: the dish shown, and the dish cooking (food tab: What a complex dish asks of the kitchen).
 * A dish needs its appliance kinds in the kitchen and a grid ring the cook's base Cooking level reaches; missing
 * pieces mean fewer dishes, and fewer kinds mean slower cooking. Cooking takes the ingredients from the cook's
 * inventory, the <i>in</i> crates touching the table and the kitchen's cupboards, spends calories, and when done pops
 * the dish out on top, stamped with the cook's grade, and trains Cooking. A townsperson works it as a station (#1233),
 * like a workshop table: the lid sample of an <i>out</i> crate touching it names the dish, a stroke starts it, and the
 * dish waits on the table, stamped with the grade of the worker's Cooking level, until the worker takes it. The table
 * is the kitchen hub (#2671): each dish cooks at a free appliance of a kind it needs, its courier carrying it out and
 * back ({@link Dish}), so the kitchen runs a dish per free appliance at once, each in its whole time. Farmer's
 * Delight cooking-pot recipes run here too (#3132), carried into a heated pot and cooked on FD's own clock. Under the
 * top it keeps a {@link Shelf} (#1863), drawn where its things stand and lent to the room as any container.
 */
public final class CooksTableBlockEntity extends BlockEntity implements KeepsState, RackHost, Workable.Station, Moves, Shows,
        MachineHost.Hosted, Tell, TableShelf.Host {
    public static final int KNIFE = 0;
    @Nullable private ResourceLocation shown;
    /** The dishes under way, each at its own appliance (the kitchen hub, #2671), oldest first. */
    private final List<Dish> dishes = new ArrayList<>();
    /** A townsperson's finished dish, stamped, until it is taken. */
    private ItemStack ready = ItemStack.EMPTY;

    private final PartState parts = new PartState(1);
    /** What lies on the board, as clients know it: the dish cooking or waiting. */
    private ItemStack onBoard = ItemStack.EMPTY;
    /** The shelf under the top (#1863): saved, sent to clients and spilled when the table is broken. */
    private final Shelf shelf = new Shelf(TableShelf.FRONT, this::shelfChanged);

    public CooksTableBlockEntity(BlockPos pos, BlockState state) { super(ExileFood.COOKS_TABLE_BE.get(), pos, state); }

    // ---- What it looks like -----------------------------------------------------------------------------------

    @Override
    public PartState parts() { return parts; }

    /** The knife works while a dish cooks. */
    @Override
    public float want(int part) { return onBoard.isEmpty() || !ready.isEmpty() ? 0 : 1; }

    @Override
    public List<Shown> shown() {
        List<Shown> out = new ArrayList<>(shelf.shown());
        out.add(laid(onBoard));
        return out;
    }

    /** A dish as it lies on the board. */
    private static Shown laid(ItemStack dish) { return new Shown(dish, 9.5f, 15.3f, 7.5f, 90, 0, 0, 0.45f); }

    @Override
    public Shelf shelf() { return shelf; }

    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of(Shelf.KEY); }

    /** Saved and sent: clients draw what stands on the shelf. */
    private void shelfChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The dish on the board now: a waiting one, or the one cooking. */
    private ItemStack board() {
        if (!ready.isEmpty()) return ready;
        WorkshopRecipes.Recipe r = recipe(cooking());
        return r == null ? ItemStack.EMPTY : r.result();
    }

    @Nullable WorkshopRecipes.Recipe recipe(@Nullable ResourceLocation id) {
        if (id == null) return null;
        WorkshopRecipes.Recipe kitchen = KitchenRecipes.INSTANCE.get(id);
        if (kitchen != null) return kitchen;
        return FarmersPot.lookup(level, id).map(FarmersPot.PotRecipe::recipe).orElse(null);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) {
            ItemStack now = board();
            if (!ItemStack.isSameItemSameComponents(now, onBoard)) {
                onBoard = now.copy();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
                new KitchenPanel(this).refreshPlate();   // a dish went on or off: the plate read whole (#2589)
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ItemStack dish = board();
        if (!dish.isEmpty()) tag.put("board", dish.save(registries));
        if (!ready.isEmpty()) tag.putBoolean("waiting", true);
        shelf.save(tag, registries);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) { readBoard(tag, registries); }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt,
                             HolderLookup.Provider registries) {
        readBoard(pkt.getTag(), registries);
    }

    private void readBoard(CompoundTag tag, HolderLookup.Provider registries) {
        onBoard = tag.contains("board") ? ItemStack.parseOptional(registries, tag.getCompound("board")) : ItemStack.EMPTY;
        ready = tag.getBoolean("waiting") ? onBoard : ItemStack.EMPTY;
        shelf.load(tag, registries);
    }

    // ---- The kitchen's panel (#2556) ------------------------------------------------------------------------

    @Override
    public Optional<MachineHost> machineHost() { return Optional.of(new KitchenPanel(this)); }

    /** The dish on the board: the one a use on the board cooks. */
    @Nullable ResourceLocation boardDish() { return shown; }

    /** The oldest dish under way, or null. */
    @Nullable ResourceLocation cooking() { return dishes.isEmpty() ? null : dishes.get(0).recipe; }

    /** The oldest dish's cooking ticks left. */
    int ticksLeft() { return dishes.isEmpty() ? 0 : dishes.get(0).cookLeft(); }

    int ticksTotal() { return dishes.isEmpty() ? 1 : dishes.get(0).cookTotal(); }

    /** Every dish under way, oldest first: the kitchen hub's jobs (#2671). */
    List<Dish> dishes() { return List.copyOf(dishes); }

    /** A townsperson's finished dish waiting on the table, or empty. */
    ItemStack ready() { return ready; }

    public boolean hasMeal() { return !ready.isEmpty() && FoodStacks.food(ready)!=null; }

    /** Puts {@code recipe} on the board: the dish a use on the board cooks next. */
    void show(ResourceLocation recipe) {
        if (recipe(recipe) == null) return;
        shown = recipe;
        setChanged();
    }

    // ---- Interaction ---------------------------------------------------------------------------------------

    /**
     * Opens the recipe rack (docs/workshops-in-the-world.md, #1157): the dishes this kitchen can make for this cook,
     * lit when everything is in reach, dimmed when one ingredient is short. A pick cooks it ({@link #pickCard}).
     */
    void openRack(ServerPlayer player) {
        if (busy(player)) return;
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        WorkshopRack.open(player, worldPosition, makeable(level, kitchen, Cooking.baseLevel(player), Characters.id(player)),
                KitchenScanner.sources(level, kitchen, player, worldPosition));
    }

    @Override
    public void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max) {
        WorkshopRecipes.Recipe r = recipe(recipe);
        if (r == null) return;
        if (!knows(Worker.of(player), r)) {
            Cue.no(player, worldPosition, Why.UNSKILLED);
            return;
        }
        shown = recipe;
        setChanged();
        cook(player);
    }

    /** Cooks the dish shown. */
    void cook(ServerPlayer player) {
        if (busy(player)) return;
        WorkshopRecipes.Recipe r = shown == null ? null : recipe(shown);
        if (r == null) openRack(player);
        else start(Worker.of(player), r);
    }

    /** Read at rest while a player looks (cue/Tell, #2541): the cooking dial with the dish in its face. */
    @Override
    public @Nullable Tell.Dial dial() {
        WorkshopRecipes.Recipe r = recipe(cooking());
        return r == null ? null : Tell.Dial.of(Cue.Gauge.PROGRESS, 1.0 - ticksLeft() / (double) Math.max(1, ticksTotal()),
                r.result());
    }

    @Override
    public List<Tell.Figure> figures() {
        return dishes.isEmpty() ? List.of()
                : List.of(Tell.Figure.of(Tell.Figure.TIME, net.minecraft.world.item.Items.CLOCK, Tell.Figure.time(ticksLeft())));
    }

    /**
     * A townsperson's dish is waiting (the player takes it). Dishes under way don't make the table busy: another dish
     * starts at any free appliance (#2671); {@link #start} shows the oldest dish's dial when none is free.
     */
    private boolean busy(ServerPlayer player) {
        if (ready.isEmpty()) return false;
        ItemStack dish = take(Worker.of(player));
        Handed.fly(player, worldPosition, getBlockState(), List.of(laid(dish)));
        Worker.of(player).receive(dish);
        return true;
    }

    // ---- Starting a dish: the one path for a player and a townsperson --------------------------------------

    /** The worker's Cooking level: a player's base level, a townsperson's trade level. */
    private static int cookingLevel(Worker who) {
        return who.asPlayer().map(Cooking::baseLevel).orElseGet(() -> who.level(Skill.COOKING));
    }

    /** Starts {@code r}; true when it started. A player spends calories and rolls their grade; a townsperson neither. */
    boolean start(Worker who, WorkshopRecipes.Recipe r) {
        if (!ready.isEmpty()) return false;
        if (!knows(who, r)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.UNSKILLED));
            return false;
        }
        int cookingLevel = cookingLevel(who);
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        Optional<FarmersPot.PotRecipe> fd = KitchenRecipes.INSTANCE.get(r.id()) == null
                ? FarmersPot.lookup(level, r.id()) : Optional.empty();
        if (fd.isPresent()) return startFdPot(who, fd.get(), kitchen, cookingLevel);
        if (Kitchen.check(kitchen, r.needs(), r.ring(), cookingLevel) != Workshop.Verdict.OK) {
            who.cue(p -> Cue.no(p, worldPosition, Why.MISSING));   // a station the dish needs is missing, or the grid is too big
            return false;
        }
        List<Dish.Station> route = Dish.pick(r, kitchen, worldPosition, dishes);
        if (route == null) {   // every appliance it could use is busy: the oldest dish's dial, as before
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, 1.0 - ticksLeft() / (double) Math.max(1, ticksTotal()),
                    board()));
            return false;
        }
        Optional<ServerPlayer> player = who.asPlayer();
        List<IItemHandler> sources = KitchenScanner.sources(level, kitchen, player.orElse(null), worldPosition);
        if (!take(r, sources, true, rem -> {})) {
            who.cue(p -> Cue.want(p, worldPosition, icons(r).toArray(ItemStack[]::new)));
            return false;
        }
        if (player.isPresent() && !ExileXp.of(player.get()).calories().trySpend(r.calories())) {
            Cue.spent(player.get());
            return false;
        }
        List<ItemStack> used = new ArrayList<>();
        take(r, sources, false, who::receive, used::add);
        player.ifPresent(p -> SkillPassives.spareOne(p, used, "cooking.waste"));   // Cooking: less waste
        // the whole cooking time, as the table kept it alone: the hub adds the courier's walk and takes nothing off
        int cookTicks = (int) Math.ceil(Kitchen.cookSeconds(r.seconds(), kitchen, ExileFood.CFG) * 20);
        dishes.add(new Dish(r.id(), route, Dish.job(worldPosition, route, cookTicks),   // prep, then the pot (#2856)
                Cooking.withFlavor(player.map(Cooking::rollGrade).orElseGet(() -> Cooking.gradeAt(cookingLevel, level.getRandom())), used),   // savoury crops (#1014)
                cookingLevel,
                com.cybersicilian.exile_core.food.GrownWhere.total(used),
                com.cybersicilian.exile_core.contamination.LandContamination.total(used),
                Characters.idOf(who.body()), player.isEmpty()).withIngredients(com.cybersicilian.exile_core.food.DishIngredients.collect(used)));
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.0f);
        return true;
    }

    /** Starts a real Farmer's Delight cooking-pot job (#3132): carries ingredients and container to a free heated pot. */
    private boolean startFdPot(Worker who, FarmersPot.PotRecipe fd, Workshop.Layout kitchen, int cookingLevel) {
        if (!FarmersPot.hasPot(level, kitchen)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.MISSING));
            return false;
        }
        BlockPos pot = Dish.pickFdPot(level, kitchen, dishes);
        if (pot == null) {
            if (!Dish.anyHeatedFdPot(level, kitchen)) {
                who.cue(p -> Cue.no(p, worldPosition, Why.HEAT));
            } else {
                who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS,
                        1.0 - ticksLeft() / (double) Math.max(1, ticksTotal()), board()));
            }
            return false;
        }
        WorkshopRecipes.Recipe r = fd.recipe();
        Optional<ServerPlayer> player = who.asPlayer();
        List<IItemHandler> sources = KitchenScanner.sources(level, kitchen, player.orElse(null), worldPosition);
        if (!take(r, sources, true, rem -> {})) {
            who.cue(p -> Cue.want(p, worldPosition, icons(r).toArray(ItemStack[]::new)));
            return false;
        }
        if (player.isPresent() && !ExileXp.of(player.get()).calories().trySpend(r.calories())) {
            Cue.spent(player.get());
            return false;
        }
        List<ItemStack> used = new ArrayList<>();
        // Remainders (e.g. empty buckets) stay in the real pot and are drained back after FD finishes cooking.
        take(r, sources, false, rem -> {}, used::add);
        int ingCount = Math.min(fd.ingredientCount(), used.size());
        List<ItemStack> ingredients = new ArrayList<>(used.subList(0, ingCount));
        ItemStack container = fd.hasContainer() && used.size() > ingCount ? used.get(ingCount) : ItemStack.EMPTY;
        player.ifPresent(p -> SkillPassives.spareOne(p, ingredients, "cooking.waste"));
        List<Dish.Station> route = List.of(new Dish.Station(pot, "pot"));
        dishes.add(new Dish(r.id(), route, Dish.job(worldPosition, route, fd.cookTicks()),
                Cooking.withFlavor(player.map(Cooking::rollGrade).orElseGet(() -> Cooking.gradeAt(cookingLevel, level.getRandom())), ingredients),
                cookingLevel,
                com.cybersicilian.exile_core.food.GrownWhere.total(ingredients),
                com.cybersicilian.exile_core.contamination.LandContamination.total(ingredients),
                Characters.idOf(who.body()), player.isEmpty(), true, ingredients, container, ItemStack.EMPTY, false).withIngredients(com.cybersicilian.exile_core.food.DishIngredients.collect(ingredients)));
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.0f);
        return true;
    }

    // ---- Ticking -------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, CooksTableBlockEntity be) {
        if (be.dishes.isEmpty() || !(level instanceof ServerLevel sl)) return;
        if (level.getGameTime() % 20 == 0) KitchenPanel.tickPlate(be);   // the plate's clock (#2589)
        boolean changed = false;
        for (java.util.Iterator<Dish> it = be.dishes.iterator(); it.hasNext(); ) {
            Dish d = it.next();
            WorkshopRecipes.Recipe r = be.recipe(d.recipe);
            if (r == null) {   // a dish whose recipe is gone: dropped
                it.remove();
                changed = true;
                continue;
            }
            if (!d.tick(sl, pos, icons(r).stream().findFirst().orElse(ItemStack.EMPTY), r.result())) continue;
            if (d.forTake && !be.ready.isEmpty()) continue;   // a townsperson's dish waits its turn for the board
            ItemStack out = d.fdPot && !d.potOut.isEmpty() ? d.potOut.copy() : r.result();
            be.serve(level, pos, out, r, d);
            it.remove();
            changed = true;
        }
        if (changed) be.setChanged();
    }

    /** A finished dish: a townsperson's waits on the table, stamped; a player's pops out and trains Cooking. */
    private void serve(Level level, BlockPos pos, ItemStack dish, WorkshopRecipes.Recipe r, Dish d) {
        com.cybersicilian.exile_core.food.DishIngredients.record(dish,d.ingredients);
        if (!d.fdPot) {   // FD's CookingPotMealMixin already carried taint & contamination onto the real pot's meal
            com.cybersicilian.exile_core.food.GrownWhere.carry(dish, d.taint);   // tainted ingredients taint it (#2456)
            com.cybersicilian.exile_core.contamination.LandContamination.carryBatch(dish, d.hot, dish.getCount());   // hot ones load it (#2797)
        }
        MachineRecord.add(BlockEntityHost.store(this), 1);   // the panel's Record band (#2556)
        if (level instanceof ServerLevel sl) Cue.made(sl, pos, List.of(dish));   // the dish pops up over the table
        if (d.fdPot && !d.carried.isEmpty()) {   // return drained crafting remainders (e.g. empty buckets) from the pot
            for (ItemStack rem : d.carried) {
                if (!rem.isEmpty()) Block.popResourceFromFace(level, pos, Direction.UP, rem.copy());
            }
            d.carried.clear();
        }
        if (d.forTake) {
            ready = FoodStacks.stampCooked(dish, level, d.grade, d.cookLevel);
            if (level instanceof ServerLevel sl) Cue.done(sl, pos);
            return;
        }
        ServerPlayer player = d.cook == null || level.getServer() == null ? null : Characters.awake(level.getServer(), d.cook);
        if (player != null) {
            Cooking.dishCooked(player, dish, level, r.xp(), d.grade, d.cookLevel);
            Signature.sign(player, this, r.id(), dish);   // Signature Dish, Master Chef (#1822)
            if (level instanceof ServerLevel sl) Cue.done(sl, pos);
        } else {
            Cooking.dishCooked(null, dish, level, null);   // the cook left or sleeps: the dish still comes out, no XP
        }
        Block.popResourceFromFace(level, pos, Direction.UP, dish);
        level.playSound(null, pos, SoundEvents.PLAYER_BURP, SoundSource.BLOCKS, 0.5f, 1.2f);
    }

    // ---- A townsperson at the table (#1233), as at a workshop table (#1160) ---------------------------------

    /** The dish an <i>out</i> crate touching the table orders, among those this kitchen makes for any cook. */
    private Optional<WorkshopRecipes.Recipe> order(Workshop.Layout kitchen) {
        if (!(level instanceof ServerLevel sl)) return Optional.empty();
        return WorkshopCraft.ordered(sl, worldPosition, makeable(level, kitchen, XpCurve.MAX_LEVEL));
    }

    private boolean hasStationFor(WorkshopRecipes.Recipe r, Workshop.Layout kitchen) {
        if (KitchenRecipes.INSTANCE.get(r.id()) == null && FarmersPot.lookup(level, r.id()).isPresent()) {
            return Dish.pickFdPot(level, kitchen, dishes) != null;
        }
        return Dish.pick(r, kitchen, worldPosition, dishes) != null;
    }

    private boolean startable(WorkshopRecipes.Recipe r, Workshop.Layout kitchen) {
        return ready.isEmpty() && knows(null, r) && hasStationFor(r, kitchen)
                && WorkshopCraft.has(r, KitchenScanner.sources(level, kitchen, null, worldPosition));
    }

    boolean knows(@Nullable Worker who, WorkshopRecipes.Recipe r) {
        return KitchenRecipes.knows(level, who == null ? null : Characters.idOf(who.body()), r);
    }

    boolean locked(@Nullable WorkshopRecipes.Recipe r) {
        return r != null && !KitchenRecipes.knows(level, null, r);
    }

    @Override
    public Step next() {
        if (!ready.isEmpty()) return new Step.Take(ready.copy());
        if (!MachineSettings.running(BlockEntityHost.store(this))) return new Step.Blocked(List.of(worldPosition));   // held from the panel
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        Optional<WorkshopRecipes.Recipe> order = order(kitchen);
        if (order.isEmpty()) return dishes.isEmpty() ? new Step.Blocked(List.of(worldPosition)) : waitForDish();
        if (startable(order.get(), kitchen)) return Step.Stroke.bareHanded();   // the stroke starts it, at a free appliance
        if (!dishes.isEmpty() && !hasStationFor(order.get(), kitchen)) return waitForDish();   // every appliance busy
        return WorkshopCraft.fetch(order.get());
    }

    /** Waits for the dish nearest done. */
    private Step waitForDish() {
        return new Step.Wait(Math.max(1, dishes.stream().mapToInt(d -> d.job.ticksToGo()).min().orElse(1)));
    }

    /** Ingredients come from the <i>in</i> crates touching the table, not from the worker's hands. */
    @Override
    public boolean offer(Worker who, ItemStack held) { return false; }

    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        Optional<WorkshopRecipes.Recipe> order = order(kitchen);
        return Beats.on(order.isPresent() && startable(order.get(), kitchen) && start(who, order.get()),
                who, WorkBeat.STIR, "kitchen");   // the body's beat (#2884)
    }

    @Override
    public ItemStack take(Worker who) {
        ItemStack out = ready;
        ready = ItemStack.EMPTY;
        if (!out.isEmpty()) setChanged();
        return out;
    }

    @Override
    public Optional<Skill> skill() { return Optional.of(Skill.COOKING); }

    // ---- Recipes and ingredients ---------------------------------------------------------------------------

    static List<WorkshopRecipes.Recipe> makeable(Workshop.Layout kitchen, int baseCookingLevel) {
        return makeable(null, kitchen, baseCookingLevel, null);
    }

    static List<WorkshopRecipes.Recipe> makeable(@Nullable Level level, Workshop.Layout kitchen, int baseCookingLevel) {
        return makeable(level, kitchen, baseCookingLevel, null);
    }

    static List<WorkshopRecipes.Recipe> makeable(@Nullable Level level, Workshop.Layout kitchen, int baseCookingLevel,
                                                 @Nullable UUID cook) {
        List<WorkshopRecipes.Recipe> out = new ArrayList<>();
        for (WorkshopRecipes.Recipe r : KitchenRecipes.INSTANCE.all()) {
            if (KitchenRecipes.knows(level, cook, r)
                    && Kitchen.check(kitchen, r.needs(), r.ring(), baseCookingLevel) == Workshop.Verdict.OK) out.add(r);
        }
        if (FarmersPot.hasPot(level, kitchen)) out.addAll(FarmersPot.recipes(level));
        return out;
    }

    static boolean take(WorkshopRecipes.Recipe r, List<IItemHandler> sources, boolean simulate, Consumer<ItemStack> remainders) {
        return WorkshopCraft.take(r, sources, simulate, remainders, got -> {});
    }

    static boolean take(WorkshopRecipes.Recipe r, List<IItemHandler> sources, boolean simulate, Consumer<ItemStack> remainders,
                        Consumer<ItemStack> taken) {
        return WorkshopCraft.take(r, sources, simulate, remainders, taken);
    }

    static List<ItemStack> icons(WorkshopRecipes.Recipe r) { return WorkshopCraft.icons(r); }

    static Component ingredients(WorkshopRecipes.Recipe r) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < r.ingredients().size(); i++) {
            WorkshopRecipes.Ingredient ing = r.ingredients().get(i);
            if (i > 0) c.append(", ");
            c.append(ing.count() + "x ");
            c.append(ing.label().startsWith("#") ? Component.literal(ing.label()) : Component.translatable(ing.label()));
        }
        return c;
    }

    static Component kinds(Workshop.Layout kitchen) {
        if (kitchen.kinds().isEmpty()) return Component.translatable("exile_core.food.kitchen.bare").withStyle(ChatFormatting.GRAY);
        return Component.literal(String.join(", ", new java.util.TreeSet<>(kitchen.kinds())));
    }

    /** A dish saved before the kitchen hub (#2671): cooking on the table, with its ticks left. */
    private Dish oldDish(CompoundTag tag) {
        int total = Math.max(1, Math.max(tag.getInt("ticks"), tag.getInt("total")));
        com.cybersicilian.exile.rules.ProcessJob job = com.cybersicilian.exile.rules.ProcessJob.restore(
                Dish.job(worldPosition, worldPosition, Dish.TABLE, total).stages(), 1, tag.getInt("ticks"), null);
        return new Dish(ResourceLocation.parse(tag.getString("cooking")), List.of(new Dish.Station(worldPosition, Dish.TABLE)), job, tag.getInt("grade"),
                tag.getInt("cookLevel"), new com.cybersicilian.exile.rules.Toxins.Load(tag.getInt("hg"), tag.getInt("as")),
                tag.getDouble("load"), tag.hasUUID("cook") ? tag.getUUID("cook") : null, tag.getBoolean("forTake"));
    }

    // ---- Saving --------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (shown != null) tag.putString("shown", shown.toString());
        if (!dishes.isEmpty()) {
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            for (Dish d : dishes) list.add(d.save(provider));
            tag.put("dishes", list);
        }
        if (!ready.isEmpty()) tag.put("ready", ready.save(provider));
        shelf.save(tag, provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        shown = tag.contains("shown") ? ResourceLocation.tryParse(tag.getString("shown")) : null;
        dishes.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("dishes", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            Dish d = Dish.load((CompoundTag) t, worldPosition, provider);
            if (d != null) dishes.add(d);
        }
        if (tag.contains("cooking")) dishes.add(oldDish(tag));   // a save from before the hub: the dish on the table itself
        ready = tag.contains("ready") ? ItemStack.parseOptional(provider, tag.getCompound("ready")) : ItemStack.EMPTY;
        shelf.load(tag, provider);
    }
}

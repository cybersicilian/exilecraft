package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile_core.storage.TableShelf;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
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
 * dish waits on the table, stamped with the grade of the worker's Cooking level, until the worker takes it. Under the
 * top it keeps a {@link Shelf} (#1863), drawn where its things stand and lent to the room as any container.
 */
public final class CooksTableBlockEntity extends BlockEntity implements KeepsState, RackHost, Workable.Station, Moves, Shows,
        MachineHost.Hosted, Tell, TableShelf.Host {
    public static final int KNIFE = 0;
    @Nullable private ResourceLocation shown;
    @Nullable private ResourceLocation cooking;
    private int ticksLeft, ticksTotal;
    private int grade;
    private int cookLevel;
    /** The toxin load of what the dish on the fire was made from (#2456), for the dish when it is served. */
    private com.cybersicilian.exile.rules.Toxins.Load taint = com.cybersicilian.exile.rules.Toxins.Load.NONE;
    /** The contamination load the dish's ingredients carried, put on it when it is served (#2797). */
    private double hot;
    /** The character cooking ({@link Characters#id}): only that character, awake, is paid for the dish. */
    @Nullable private UUID cook;
    /** The dish being cooked is a townsperson's: it waits on the table for {@link #take} instead of popping out. */
    private boolean forTake;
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
        out.add(new Shown(onBoard, 9.5f, 15.3f, 7.5f, 90, 0, 0, 0.45f));
        return out;
    }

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
        WorkshopRecipes.Recipe r = cooking == null ? null : KitchenRecipes.INSTANCE.get(cooking);
        return r == null ? ItemStack.EMPTY : r.result();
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

    @Nullable ResourceLocation cooking() { return cooking; }

    int ticksLeft() { return ticksLeft; }

    int ticksTotal() { return ticksTotal; }

    /** A townsperson's finished dish waiting on the table, or empty. */
    ItemStack ready() { return ready; }

    /** Puts {@code recipe} on the board: the dish a use on the board cooks next. */
    void show(ResourceLocation recipe) {
        if (KitchenRecipes.INSTANCE.get(recipe) == null) return;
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
        WorkshopRack.open(player, worldPosition, makeable(kitchen, Cooking.baseLevel(player)),
                KitchenScanner.sources(level, kitchen, player, worldPosition));
    }

    @Override
    public void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max) {
        if (KitchenRecipes.INSTANCE.get(recipe) == null) return;
        shown = recipe;
        setChanged();
        cook(player);
    }

    /** Cooks the dish shown. */
    void cook(ServerPlayer player) {
        if (busy(player)) return;
        WorkshopRecipes.Recipe r = shown == null ? null : KitchenRecipes.INSTANCE.get(shown);
        if (r == null) openRack(player);
        else start(Worker.of(player), r);
    }

    /** Read at rest while a player looks (cue/Tell, #2541): the cooking dial with the dish in its face. */
    @Override
    public @Nullable Tell.Dial dial() {
        WorkshopRecipes.Recipe r = cooking == null ? null : KitchenRecipes.INSTANCE.get(cooking);
        return r == null ? null : Tell.Dial.of(Cue.Gauge.PROGRESS, 1.0 - ticksLeft / (double) Math.max(1, ticksTotal),
                r.result());
    }

    @Override
    public List<Tell.Figure> figures() {
        return cooking == null ? List.of()
                : List.of(Tell.Figure.of(Tell.Figure.TIME, net.minecraft.world.item.Items.CLOCK, Tell.Figure.time(ticksLeft)));
    }

    /** Busy cooking (the dial shows), or a townsperson's dish is waiting (the player takes it). */
    private boolean busy(ServerPlayer player) {
        if (!ready.isEmpty()) {
            Worker.of(player).receive(take(Worker.of(player)));
            return true;
        }
        if (cooking == null) return false;
        // already cooking: the dial runs with the dish in its face
        WorkshopRecipes.Recipe r = KitchenRecipes.INSTANCE.get(cooking);
        Cue.glance(player, worldPosition, Cue.Gauge.PROGRESS, 1.0 - ticksLeft / (double) Math.max(1, ticksTotal),
                r == null ? ItemStack.EMPTY : r.result());
        return true;
    }

    // ---- Starting a dish: the one path for a player and a townsperson --------------------------------------

    /** The worker's Cooking level: a player's base level, a townsperson's trade level. */
    private static int cookingLevel(Worker who) {
        return who.asPlayer().map(Cooking::baseLevel).orElseGet(() -> who.level(Skill.COOKING));
    }

    /** Starts {@code r}; true when it started. A player spends calories and rolls their grade; a townsperson neither. */
    boolean start(Worker who, WorkshopRecipes.Recipe r) {
        if (cooking != null || !ready.isEmpty()) return false;
        int cookingLevel = cookingLevel(who);
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        if (Kitchen.check(kitchen, r.needs(), r.ring(), cookingLevel) != Workshop.Verdict.OK) {
            who.cue(p -> Cue.no(p, worldPosition, Why.MISSING));   // a station the dish needs is missing, or the grid is too big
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
        taint = com.cybersicilian.exile_core.food.GrownWhere.total(used);
        hot = com.cybersicilian.exile_core.contamination.LandContamination.total(used);
        cooking = r.id();
        ticksLeft = (int) Math.ceil(Kitchen.cookSeconds(r.seconds(), kitchen, ExileFood.CFG) * 20);
        ticksTotal = Math.max(1, ticksLeft);
        grade = player.map(Cooking::rollGrade).orElseGet(() -> Cooking.gradeAt(cookingLevel, level.getRandom()));
        cookLevel = cookingLevel;
        cook = Characters.idOf(who.body());
        forTake = player.isEmpty();
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.0f);
        return true;
    }

    // ---- Ticking -------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, CooksTableBlockEntity be) {
        if (be.cooking == null) return;
        if (be.ticksLeft % 20 == 0 && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
            KitchenPanel.tickPlate(be);   // the plate's clock (#2589)
        }
        if (--be.ticksLeft > 0) return;
        WorkshopRecipes.Recipe r = KitchenRecipes.INSTANCE.get(be.cooking);
        if (r != null) be.serve(level, pos, r.result(), r);
        be.cooking = null;
        be.cook = null;
        be.forTake = false;
        be.ticksLeft = 0;
        be.setChanged();
    }

    /** A finished dish: a townsperson's waits on the table, stamped; a player's pops out and trains Cooking. */
    private void serve(Level level, BlockPos pos, ItemStack dish, WorkshopRecipes.Recipe r) {
        com.cybersicilian.exile_core.food.GrownWhere.carry(dish, taint);   // tainted ingredients taint it (#2456)
        taint = com.cybersicilian.exile.rules.Toxins.Load.NONE;
        com.cybersicilian.exile_core.contamination.LandContamination.carryBatch(dish, hot, dish.getCount());   // hot ones load it (#2797)
        hot = 0;
        MachineRecord.add(BlockEntityHost.store(this), 1);   // the panel's Record band (#2556)
        if (level instanceof ServerLevel sl) Cue.made(sl, pos, List.of(dish));   // the dish pops up over the table
        if (forTake) {
            ready = FoodStacks.stampCooked(dish, level, grade, cookLevel);
            if (level instanceof ServerLevel sl) Cue.done(sl, pos);
            return;
        }
        ServerPlayer player = cook == null || level.getServer() == null ? null : Characters.awake(level.getServer(), cook);
        if (player != null) {
            Cooking.dishCooked(player, dish, level, r.xp(), grade, cookLevel);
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
        return WorkshopCraft.ordered(sl, worldPosition, makeable(kitchen, XpCurve.MAX_LEVEL));
    }

    private boolean startable(WorkshopRecipes.Recipe r, Workshop.Layout kitchen) {
        return cooking == null && ready.isEmpty() && WorkshopCraft.has(r, KitchenScanner.sources(level, kitchen, null, worldPosition));
    }

    @Override
    public Step next() {
        if (!ready.isEmpty()) return new Step.Take(ready.copy());
        if (cooking != null) return new Step.Wait(ticksLeft);
        if (!MachineSettings.running(BlockEntityHost.store(this))) return new Step.Blocked(List.of(worldPosition));   // held from the panel
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        Optional<WorkshopRecipes.Recipe> order = order(kitchen);
        if (order.isEmpty()) return new Step.Blocked(List.of(worldPosition));
        if (startable(order.get(), kitchen)) return Step.Stroke.bareHanded();   // the stroke starts it
        return WorkshopCraft.fetch(order.get());
    }

    /** Ingredients come from the <i>in</i> crates touching the table, not from the worker's hands. */
    @Override
    public boolean offer(Worker who, ItemStack held) { return false; }

    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        Workshop.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        Optional<WorkshopRecipes.Recipe> order = order(kitchen);
        return order.isPresent() && startable(order.get(), kitchen) && start(who, order.get());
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
        List<WorkshopRecipes.Recipe> out = new ArrayList<>();
        for (WorkshopRecipes.Recipe r : KitchenRecipes.INSTANCE.all()) {
            if (Kitchen.check(kitchen, r.needs(), r.ring(), baseCookingLevel) == Workshop.Verdict.OK) out.add(r);
        }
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

    // ---- Saving --------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (shown != null) tag.putString("shown", shown.toString());
        if (cooking != null) {
            tag.putString("cooking", cooking.toString());
            tag.putInt("ticks", ticksLeft);
            tag.putInt("total", ticksTotal);
            tag.putInt("grade", grade);
            tag.putInt("cookLevel", cookLevel);
            if (cook != null) tag.putUUID("cook", cook);
            if (forTake) tag.putBoolean("forTake", true);
            if (!taint.clean()) {
                tag.putInt("hg", taint.mercury());
                tag.putInt("as", taint.arsenic());
            }
            if (hot > 0) tag.putDouble("load", hot);
        }
        if (!ready.isEmpty()) tag.put("ready", ready.save(provider));
        shelf.save(tag, provider);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        shown = tag.contains("shown") ? ResourceLocation.tryParse(tag.getString("shown")) : null;
        cooking = tag.contains("cooking") ? ResourceLocation.tryParse(tag.getString("cooking")) : null;
        ticksLeft = tag.getInt("ticks");
        ticksTotal = Math.max(ticksLeft, tag.getInt("total"));
        grade = tag.getInt("grade");
        cookLevel = tag.getInt("cookLevel");
        cook = tag.hasUUID("cook") ? tag.getUUID("cook") : null;
        forTake = tag.getBoolean("forTake");
        taint = new com.cybersicilian.exile.rules.Toxins.Load(tag.getInt("hg"), tag.getInt("as"));
        hot = tag.getDouble("load");
        ready = tag.contains("ready") ? ItemStack.parseOptional(provider, tag.getCompound("ready")) : ItemStack.EMPTY;
        shelf.load(tag, provider);
    }
}

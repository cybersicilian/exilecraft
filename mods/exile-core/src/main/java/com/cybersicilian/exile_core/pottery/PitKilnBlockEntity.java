package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_core.cue.Cue;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import static com.cybersicilian.exile_core.pottery.PitKilnBlock.BURNING;
import static com.cybersicilian.exile_core.pottery.PitKilnBlock.FIRED;
import static com.cybersicilian.exile_core.pottery.PitKilnBlock.FUELLED;
import static com.cybersicilian.exile_core.pottery.PitKilnBlock.LIT;
import static com.cybersicilian.exile_core.pottery.PitKilnBlock.PIECES;
import static com.cybersicilian.exile_core.pottery.PitKilnBlock.STAGE;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A pit kiln's contents: up to four pieces, the fuel, the kindling count, the items put in (kept so breaking an unlit
 * kiln hands them back), and the burn, which only counts down while loaded. Firing trains nothing (By hand tab).
 *
 * <p>Fuel is energy, not recipes ({@link FireRules}, {@link FuelTable}): anything that burns adds its burn value, up
 * to what the firing needs (the hungriest piece's {@code energy} in {@code exile/kiln_firing}, or the fuel table's
 * default), and at least one piece of kindling ({@code #exile_core:pottery/kiln_kindling}) must be in for it to catch.
 *
 * <p>The block's {@code stage} 0 to 3 is the fill level: 0 nothing in, 1 under half of the need, 2 half or more (or
 * full with nothing to catch), 3 ready to light. The models are the grass, sticks and fuelled layers, so a fuller pit
 * looks fuller. A kiln saved by the old fixed recipe (a ten-slot {@code fill} list and no {@code energy}) converts on
 * load: each item's energy is summed and the stage is re-read the next time a player touches it.
 */
@KeepsState.Exempt("A worksite built in place from fuel and pieces; breaking it returns them, there is no kiln item.")
public class PitKilnBlockEntity extends BlockEntity implements Workable.Station, Tell {
    public static final int SLOTS = 4;
    /** Most of a day, when the pieces don't say. */
    public static final int DEFAULT_TICKS = 16000;
    private static final ResourceLocation ASH = ResourceLocation.fromNamespaceAndPath("supplementaries", "ash");

    private final NonNullList<ItemStack> pieces = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    /** What went in, merged by item (each entry at most a full stack), returned if the kiln is broken unlit. */
    private final List<ItemStack> fuel = new ArrayList<>();
    private int energy;
    private int kindling;
    private int burnLeft;
    private int burnTotal;

    public PitKilnBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.PIT_KILN_BE.get(), pos, state);
    }

    public NonNullList<ItemStack> pieces() { return pieces; }

    /** True once any fuel or kindling is in (pieces can no longer be set or taken back). */
    public boolean filled() { return energy > 0 || kindling > 0 || !fuel.isEmpty(); }

    public int energy() { return energy; }

    /** Kindling pieces packed in (synced, so the client can see each item go in). */
    public int kindling() { return kindling; }

    /** What this firing needs: the hungriest piece's energy, or the fuel table's default. */
    public int need() {
        int need = 0;
        for (ItemStack s : pieces) {
            PotteryTables.Firing f = KilnRecipes.firing(level, s, false);
            if (f != null) need = Math.max(need, f.energy() > 0 ? f.energy() : FuelTable.kilnDefaultEnergy());
        }
        return need > 0 ? need : FuelTable.kilnDefaultEnergy();
    }

    /** Ticks of the burn left. */
    public int burnLeft() { return burnLeft; }

    /** Share of the burn done, 0 to 1 (for the status line). */
    public float progress() { return burnTotal <= 0 ? 0f : 1f - (float) burnLeft / burnTotal; }

    private int stage() { return getBlockState().getValue(STAGE); }

    private void setStage(int stage, boolean lit) {
        if (level == null) return;
        level.setBlock(worldPosition, getBlockState().setValue(STAGE, stage).setValue(LIT, lit), Block.UPDATE_ALL);
        changed();
    }

    /** Sets the fill stage from the energy fraction (only while unlit and unfired). */
    private void restage() {
        if (stage() >= BURNING) return;
        int want = FireRules.kilnStage(energy, need(), kindling, FuelTable.kilnMinKindling());
        if (want != stage()) setStage(want, false);
    }

    public boolean addPiece(ServerPlayer player, ItemStack stack) { return addPiece(Worker.of(player), stack); }

    /** Sets one piece in (the server checks the firing table; the item tag is only the client's hint). */
    public boolean addPiece(Worker who, ItemStack stack) {
        if (stage() != PIECES || filled()) return false;
        if (KilnRecipes.firing(level, stack, false) == null) {
            who.cue(p -> Cue.no(p, worldPosition, Why.WRONG_TOOL));
            return false;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (pieces.get(i).isEmpty()) {
                pieces.set(i, stack.copyWithCount(1));
                if (who.spends()) stack.shrink(1);
                changed();
                markGaps(who);
                return true;
            }
        }
        who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
        return false;
    }

    public boolean addFuel(ServerPlayer player, ItemStack stack) { return addFuel(Worker.of(player), stack); }

    /**
     * Packs one burnable item in: its energy is added up to what the firing needs (the last piece may overshoot and
     * the excess is lost), and kindling counts toward the catch. A ready kiln takes nothing more. True if it went in.
     */
    public boolean addFuel(Worker who, ItemStack stack) {
        if (stage() >= BURNING) return false;
        if (isEmpty()) {
            who.cue(p -> Cue.want(p, worldPosition, Cue.of(PotteryRegistry.FIRABLE)));   // pieces go in first
            return false;
        }
        int need = need(), min = FuelTable.kilnMinKindling();
        boolean isKindling = FuelTable.kindling(stack);
        int e = FuelTable.energy(stack);
        if (!takesFuel(stack, need, min)) {
            if (e <= 0 && !isKindling) who.cue(p -> Cue.no(p, worldPosition, Why.WRONG_TOOL));
            else if (FireRules.kilnReady(energy, need, kindling, min)) glance(who);   // packed: the dial reads full
            else who.cue(p -> Cue.want(p, worldPosition, Cue.of(PotteryRegistry.KINDLING)));
            return false;
        }
        energy = FireRules.add(energy, e, need);
        if (isKindling) kindling++;
        if (!stack.hasCraftingRemainingItem()) remember(stack.copyWithCount(1)); // a lava bucket isn't handed back
        FuelTable.consume(who, stack);
        if (level != null) {
            level.playSound(null, worldPosition, isKindling ? SoundEvents.GRASS_PLACE : SoundEvents.WOOD_PLACE,
                    SoundSource.BLOCKS, 0.7f, 1f);
        }
        restage();
        changed();
        glance(who);
        markGaps(who);
        return true;
    }

    /**
     * While the pit is loaded but its lining has gaps, each piece and fuel put in puffs dust at the open sides (#2677),
     * so the lining is mended before the light, not found wanting at it.
     */
    private void markGaps(Worker who) {
        if (level == null || PitKilnBlock.lined(level, worldPosition)) return;
        List<BlockPos> gaps = PitKilnBlock.gaps(level, worldPosition);
        who.cue(p -> { for (BlockPos gap : gaps) Cue.mark(p, gap); });
    }

    private boolean takesFuel(ItemStack stack, int need, int min) {
        return FuelTable.burnable(stack)
                && (FireRules.accepts(energy, FuelTable.energy(stack), need) || FuelTable.kindling(stack) && kindling < min);
    }

    private void remember(ItemStack one) {
        for (ItemStack s : fuel) {
            if (s.getCount() < s.getMaxStackSize() && ItemStack.isSameItemSameComponents(s, one)) {
                s.grow(1);
                return;
            }
        }
        fuel.add(one);
    }

    /**
     * How the packing is going, shown on the kiln (no text): the fuel dial fills to the share of the firing's need,
     * and once the fuel is in but it still won't catch, a ghost of kindling asks for it. The stage model already
     * shows the pile growing.
     */
    /** The sneak-look slip (docs/diegetic-tells.md, layer 4): pieces in the pit, then fuel against need or time left once lit. */
    @Override
    public java.util.List<Tell.Figure> figures() {
        java.util.List<Tell.Figure> out = new java.util.ArrayList<>();
        int n = 0;
        ItemStack first = ItemStack.EMPTY;
        for (ItemStack p : pieces) if (!p.isEmpty()) { n++; if (first.isEmpty()) first = p; }
        out.add(new Tell.Figure(Tell.Figure.COUNT, first.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.CLAY_BALL) : first.copyWithCount(1),
                net.minecraft.network.chat.Component.literal(n + "/" + SLOTS)));
        if (stage() >= BURNING) out.add(Tell.Figure.of(Tell.Figure.TIME, net.minecraft.world.item.Items.CLOCK, Tell.Figure.time(burnLeft)));
        else out.add(Tell.Figure.of(Tell.Figure.FUEL, net.minecraft.world.item.Items.CHARCOAL, energy + "/" + need()));
        return out;
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        if (stage() >= BURNING) return Tell.Dial.of(Cue.Gauge.HEAT, progress());
        int need = need();
        return energy <= 0 ? null : Tell.Dial.of(Cue.Gauge.FUEL, need <= 0 ? 1 : energy / (double) need);
    }

    private void glance(Worker who) {
        int need = need(), min = FuelTable.kilnMinKindling();
        if (energy >= need && kindling < min) {
            who.cue(p -> Cue.want(p, worldPosition, Cue.of(PotteryRegistry.KINDLING)));
            return;
        }
        double share = need <= 0 ? 1 : energy / (double) need;
        who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.FUEL, share));
    }

    public boolean light(ServerPlayer player) { return light(Worker.of(player)); }

    public boolean light(Worker who) {
        restage();
        if (level == null || stage() != FUELLED) return false;
        if (!PitKilnBlock.lined(level, worldPosition)) {
            // the open sides puff dust, so you can see where the lining is missing
            List<BlockPos> gaps = PitKilnBlock.gaps(level, worldPosition);
            who.cue(p -> {
                for (BlockPos gap : gaps) Cue.mark(p, gap);
                Cue.no(p, worldPosition, Why.MISSING);
            });
            return false;
        }
        if (Sky.wetFromSky(level, worldPosition)) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 1.6f);
            who.cue(p -> Cue.no(p, worldPosition, Why.WET));   // the spark hisses out in the rain
            return false;
        }
        int ticks = 0;
        for (ItemStack s : pieces) {
            PotteryTables.Firing f = KilnRecipes.firing(level, s, false);
            if (f != null) ticks = Math.max(ticks, f.ticks());
        }
        burnTotal = SkillGains.faster(ticks > 0 ? ticks : DEFAULT_TICKS,
                ExileSkills.bonus(who.asPlayer().orElse(null), "pottery.kiln_speed"));
        if (!ClaySeams.light(level, worldPosition, pieces, who)) return false;
        burnLeft = burnTotal;
        com.cybersicilian.exile_core.food.campfire.Flues.firing(level, worldPosition, who.asPlayer().orElse(null));
        level.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
        setStage(BURNING, true);
        return true;
    }

    /** Lights it with {@code igniter}, which is worn or spent if it caught (a torch is neither). */
    public boolean ignite(Worker who, ItemStack igniter) {
        if (!light(who)) return false;
        Beats.beat(who, WorkBeat.LIGHT, "kiln");   // the body's beat (#2884)
        if (!igniter.is(net.minecraft.world.item.Items.TORCH)) who.use(igniter);
        return true;
    }

    private boolean isEmpty() {
        for (ItemStack s : pieces) if (!s.isEmpty()) return false;
        return true;
    }

    /**
     * The last piece out, while pieces can still be taken back (before any fuel) or once fired; empty otherwise.
     * Taking the last one leaves the pit bare (ash, after a firing).
     */
    public ItemStack takePiece() {
        restage();
        int stage = stage();
        if (!((stage == PIECES && !filled()) || stage == FIRED)) return ItemStack.EMPTY;
        for (int i = SLOTS - 1; i >= 0; i--) {
            ItemStack s = pieces.get(i);
            if (s.isEmpty()) continue;
            pieces.set(i, ItemStack.EMPTY);
            if (isEmpty() && level != null) {
                BlockState after = Blocks.AIR.defaultBlockState();
                if (stage == FIRED && BuiltInRegistries.BLOCK.containsKey(ASH)) after = BuiltInRegistries.BLOCK.get(ASH).defaultBlockState();
                level.setBlock(worldPosition, after, Block.UPDATE_ALL);
            } else {
                changed();
            }
            return s;
        }
        return ItemStack.EMPTY;
    }

    public void handUse(ServerPlayer player) { handUse(Worker.of(player)); }

    /** An empty hand: take a piece back (before any fuel goes in) or a fired piece out; otherwise the status. */
    public void handUse(Worker who) {
        restage();
        boolean fired = stage() == FIRED;
        ItemStack s = takePiece();
        if (!s.isEmpty()) {
            who.receive(s);
            if (fired) who.asPlayer().ifPresent(p -> com.cybersicilian.exile_core.event.NicheActs.credit(p,
                    com.cybersicilian.exile_core.event.NicheActs.FIRE_CLAY, null, 1));
            return;
        }
        if (stage() >= BURNING) {
            float done = progress();
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.HEAT, done));
        } else {
            glance(who);
        }
    }

    // --- the station's verbs for workers (Workable.Station) ----------------------------------------------------

    @Override
    public Step next() {
        int stage = stage();
        if (stage == FIRED) {
            for (int i = SLOTS - 1; i >= 0; i--) if (!pieces.get(i).isEmpty()) return new Step.Take(pieces.get(i).copy());
        }
        if (stage >= BURNING) return new Step.Wait(burnLeft);
        restage();
        int need = need(), min = FuelTable.kilnMinKindling();
        int free = 0;
        for (ItemStack s : pieces) if (s.isEmpty()) free++;
        Step.Load piece = Step.Load.batchOf("piece",   // every free place in one haul (#2813)
                st -> !FuelTable.burnable(st) && KilnRecipes.firing(level, st, false) != null, free, Cue.of(PotteryRegistry.FIRABLE));
        if (isEmpty()) return piece;
        boolean room = free > 0;
        ItemStack[] fuels = energy >= need ? Cue.of(PotteryRegistry.KINDLING) : new ItemStack[] {new ItemStack(net.minecraft.world.item.Items.STICK)};
        Step fuelOrLight = FireRules.kilnReady(energy, need, kindling, min) ? lightStep()
                : Step.Load.batchOf("fuel", st -> takesFuel(st, need, min),   // the whole fuel load a haul (#2818)
                        FireRules.kilnLoad(energy, need, kindling, min, FuelTable.energyOfFirst(fuels)), fuels);
        return stage() == PIECES && !filled() && room ? piece.orElse(fuelOrLight) : fuelOrLight;
    }

    private Step lightStep() {
        if (level == null) return new Step.Blocked(List.of());
        if (!PitKilnBlock.lined(level, worldPosition)) return new Step.Blocked(PitKilnBlock.gaps(level, worldPosition));
        if (Sky.wetFromSky(level, worldPosition)) return new Step.Blocked(List.of(worldPosition));
        return new Step.Stroke(st -> st.is(PotteryRegistry.IGNITERS), List.of(Cue.of(PotteryRegistry.IGNITERS)));
    }

    /** A piece while the pit takes pieces, else fuel: the same choice the pit makes for a held item. */
    @Override
    public boolean offer(Worker who, ItemStack held) {
        boolean piece = stage() == PIECES && !filled() && KilnRecipes.firing(level, held, false) != null
                && !FuelTable.burnable(held);
        if (piece) return addPiece(who, held);
        return stage() <= FUELLED && FuelTable.burnable(held) && addFuel(who, held);
    }

    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        return tool.is(PotteryRegistry.IGNITERS) && stage() == FUELLED && ignite(who, tool);
    }

    /** Only fired pieces: a worker never takes back what it set in. */
    @Override
    public ItemStack take(Worker who) {
        return stage() == FIRED ? takePiece() : ItemStack.EMPTY;
    }

    /** Breaking the kiln: the pieces always come back (unfired if it was still burning); the fuel only unlit. */
    void dropAll(boolean withFuel) {
        if (level == null) return;
        for (ItemStack s : pieces) if (!s.isEmpty()) Block.popResource(level, worldPosition, s.copy());
        if (withFuel) for (ItemStack s : fuel) if (!s.isEmpty()) Block.popResource(level, worldPosition, s.copy());
        pieces.clear();
        clearFuel();
    }

    private void clearFuel() {
        fuel.clear();
        energy = 0;
        kindling = 0;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PitKilnBlockEntity kiln) {
        if (state.getValue(STAGE) != BURNING) return;
        long t = level.getGameTime();
        if (t % 20 == 0 && Sky.wetFromSky(level, pos)) {
            kiln.douse();
            return;
        }
        if (t % 100 == 0) kiln.embers();
        if (--kiln.burnLeft <= 0) kiln.fire();
        else if (t % 200 == 0) kiln.setChanged();
    }

    /** Rain puts it out: the fuel is spent and the pieces stay as they were. */
    private void douse() {
        clearFuel();
        burnLeft = 0;
        if (level != null) level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 1f);
        setStage(PIECES, false);
    }

    /** Embers can catch nearby wood: now and then a spark lands on an open spot next to something that burns. */
    private void embers() {
        if (level == null || !level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        if (level.random.nextInt(4) != 0) return;
        BlockPos p = worldPosition.offset(level.random.nextInt(5) - 2, level.random.nextInt(3), level.random.nextInt(5) - 2);
        if (p.equals(worldPosition) || !level.isEmptyBlock(p)) return;
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (level.getBlockState(n).isFlammable(level, n, d.getOpposite())) {
                level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
                return;
            }
        }
    }

    /** Ends the firing now (the tick does it when the burn runs out; package-private for the GameTest). */
    void fire() {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = pieces.get(i);
            PotteryTables.Firing f = KilnRecipes.firing(level, s, false);
            if (f != null) pieces.set(i, new ItemStack(BuiltInRegistries.ITEM.get(f.result()), f.count() * s.getCount()));
        }
        clearFuel();
        burnLeft = 0;
        if (level != null) level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.8f);
        setStage(FIRED, false);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // --- saving ----------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("pieces", ContainerHelper.saveAllItems(new CompoundTag(), pieces, registries));
        ListTag list = new ListTag();
        for (ItemStack s : fuel) if (!s.isEmpty()) list.add(s.save(registries));
        tag.put("fuel", list);
        tag.putInt("energy", energy);
        tag.putInt("kindling", kindling);
        tag.putInt("burn_left", burnLeft);
        tag.putInt("burn_total", burnTotal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pieces.clear();
        fuel.clear();
        ContainerHelper.loadAllItems(tag.getCompound("pieces"), pieces, registries);
        burnLeft = tag.getInt("burn_left");
        burnTotal = tag.getInt("burn_total");
        Waits.heard(this);
        energy = tag.getInt("energy");
        kindling = tag.getInt("kindling");
        ListTag list = tag.getList("fuel", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) ItemStack.parse(registries, list.getCompound(i)).ifPresent(fuel::add);
        if (!tag.contains("energy") && tag.contains("fill")) {
            // The old fixed recipe (2 kindling, 4 sticks, 4 fuel in a ten-slot list): sum what went in.
            NonNullList<ItemStack> old = NonNullList.withSize(10, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound("fill"), old, registries);
            for (ItemStack s : old) {
                if (s.isEmpty()) continue;
                energy += FuelTable.energy(s) * s.getCount();
                if (FuelTable.kindling(s)) kindling += s.getCount();
                fuel.add(s.copy());
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}

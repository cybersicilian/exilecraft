package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.keep.KeepsState;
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
public class PitKilnBlockEntity extends BlockEntity {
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
            PotteryTables.Firing f = PotteryTables.firing(s);
            if (f != null) need = Math.max(need, f.energy() > 0 ? f.energy() : FuelTable.kilnDefaultEnergy());
        }
        return need > 0 ? need : FuelTable.kilnDefaultEnergy();
    }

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

    /** Sets one piece in (the server checks the firing table; the item tag is only the client's hint). */
    public boolean addPiece(ServerPlayer player, ItemStack stack) {
        if (stage() != PIECES || filled()) return false;
        if (PotteryTables.firing(stack) == null) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.kiln.wont_fire"), true);
            return false;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (pieces.get(i).isEmpty()) {
                pieces.set(i, stack.copyWithCount(1));
                if (!player.getAbilities().instabuild) stack.shrink(1);
                changed();
                return true;
            }
        }
        player.displayClientMessage(Component.translatable("exile_core.pottery.kiln.full"), true);
        return false;
    }

    /**
     * Packs one burnable item in: its energy is added up to what the firing needs (the last piece may overshoot and
     * the excess is lost), and kindling counts toward the catch. A ready kiln takes nothing more.
     */
    public void addFuel(ServerPlayer player, ItemStack stack) {
        if (stage() >= BURNING) return;
        if (isEmpty()) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.kiln.no_pieces"), true);
            return;
        }
        int need = need(), min = FuelTable.kilnMinKindling();
        boolean isKindling = FuelTable.kindling(stack);
        int e = FuelTable.energy(stack);
        boolean takesEnergy = FireRules.accepts(energy, e, need);
        boolean takesKindling = isKindling && kindling < min;
        if (!takesEnergy && !takesKindling) {
            Component why;
            if (e <= 0 && !isKindling) why = Component.translatable("exile_core.pottery.kiln.wont_burn");
            else if (FireRules.kilnReady(energy, need, kindling, min)) why = Component.translatable("exile_core.pottery.kiln.packed");
            else why = Component.translatable("exile_core.pottery.kiln.needs_kindling");
            player.displayClientMessage(why, true);
            return;
        }
        energy = FireRules.add(energy, e, need);
        if (isKindling) kindling++;
        if (!stack.hasCraftingRemainingItem()) remember(stack.copyWithCount(1)); // a lava bucket isn't handed back
        FuelTable.consume(player, stack);
        if (level != null) {
            level.playSound(null, worldPosition, isKindling ? SoundEvents.GRASS_PLACE : SoundEvents.WOOD_PLACE,
                    SoundSource.BLOCKS, 0.7f, 1f);
        }
        restage();
        changed();
        player.displayClientMessage(status(), true);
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

    /** The fill line for the action bar: how much of the firing's need is in, and whether it will catch. */
    private Component status() {
        int need = need(), min = FuelTable.kilnMinKindling();
        if (FireRules.kilnReady(energy, need, kindling, min)) return Component.translatable("exile_core.pottery.kiln.ready");
        if (energy >= need) return Component.translatable("exile_core.pottery.kiln.needs_kindling");
        int pct = FireRules.percent(energy, need);
        return Component.translatable(kindling < min ? "exile_core.pottery.kiln.fuel_no_kindling"
                : "exile_core.pottery.kiln.fuel", pct);
    }

    public boolean light(ServerPlayer player) {
        restage();
        if (level == null || stage() != FUELLED) return false;
        if (!PitKilnBlock.lined(level, worldPosition)) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.kiln.not_lined"), true);
            return false;
        }
        if (level.isRainingAt(worldPosition.above())) {
            player.displayClientMessage(Component.translatable("exile_core.pottery.kiln.rain"), true);
            return false;
        }
        int ticks = 0;
        for (ItemStack s : pieces) {
            PotteryTables.Firing f = PotteryTables.firing(s);
            if (f != null) ticks = Math.max(ticks, f.ticks());
        }
        burnTotal = ticks > 0 ? ticks : DEFAULT_TICKS;
        burnLeft = burnTotal;
        level.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
        setStage(BURNING, true);
        player.displayClientMessage(Component.translatable("exile_core.pottery.kiln.lit"), true);
        return true;
    }

    private boolean isEmpty() {
        for (ItemStack s : pieces) if (!s.isEmpty()) return false;
        return true;
    }

    /** An empty hand: take a piece back (before any fuel goes in) or a fired piece out; otherwise the status. */
    public void handUse(ServerPlayer player) {
        restage();
        int stage = stage();
        if ((stage == PIECES && !filled()) || stage == FIRED) {
            for (int i = SLOTS - 1; i >= 0; i--) {
                ItemStack s = pieces.get(i);
                if (s.isEmpty()) continue;
                pieces.set(i, ItemStack.EMPTY);
                if (!player.getInventory().add(s)) player.drop(s, false);
                if (isEmpty() && level != null) {
                    BlockState after = Blocks.AIR.defaultBlockState();
                    if (stage == FIRED && BuiltInRegistries.BLOCK.containsKey(ASH)) after = BuiltInRegistries.BLOCK.get(ASH).defaultBlockState();
                    level.setBlock(worldPosition, after, Block.UPDATE_ALL);
                } else {
                    changed();
                }
                return;
            }
        }
        Component msg = stage >= BURNING
                ? Component.translatable("exile_core.pottery.kiln.burning", Math.round(progress() * 100))
                : status();
        player.displayClientMessage(msg, true);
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
        if (t % 20 == 0 && level.isRainingAt(pos.above())) {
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

    private void fire() {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = pieces.get(i);
            PotteryTables.Firing f = PotteryTables.firing(s);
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

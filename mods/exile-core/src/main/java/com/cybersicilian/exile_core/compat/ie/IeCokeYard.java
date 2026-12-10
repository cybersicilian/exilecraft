package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.crafting.CokeOvenRecipe;
import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.process.hub.HubStores;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * The coke oven's yard (#2729, docs/process-command-centers.md § The coke yard): Immersive Engineering's formed coke
 * oven as a process hub, as the kiln yard is the built kiln's. Coal waits in the yard's containers (any chest or crate
 * within {@link #RADIUS} of the oven's master, never an IE machine's own cells). The courier ({@link Courier}) carries
 * one load at a time: the oven's coke out first (so it never stops full), then a filled creosote can, then an empty can
 * to the oven's container slot when its tank holds a bucket's worth (IE fills it itself), then coal to top up the input.
 * It only puts things in the oven's slots as a hand would; IE runs the batch on its own clock ({@code process}, upgrades
 * and all), so the coking time is the oven's own.
 *
 * <p>Every load is a row on the panel's Jobs band: carried in, coking (time left: the batch under way and the rest of
 * the stack), carried out, done (in a chest). The courier runs while the oven runs and its Yard setting is
 * {@code Courier carries}; By hand stops it. The state lives in the master's panel data under {@link #TAG}; server side,
 * loaded only with IE.
 */
final class IeCokeYard {
    static final MachineSettings.Def SETTING = new MachineSettings.Def("yard", Items.CHEST, IeFurnacePanel.KEY + "setting.yard", 2);
    static final String TAG = "coke_yard";
    /** How far from the oven's master the yard reaches, across and up/down. */
    static final int RADIUS = 6, BELOW = 3, ABOVE = 3;
    /** How often an idle courier looks for its next carry. */
    static final int DECIDE_EVERY = 10;
    /** Why the yard waits (keys under {@code exile_core.hub.why.}). */
    static final String CHESTS_FULL = "chests_full", BY_HAND = "by_hand", OVEN_HELD = "oven_held";
    /** Done rows kept for the board. */
    private static final int DONE_ROWS = 4;
    private static final String CARRY = "carry", DONE = "done", WHY = "why", IN = "in", CAN = "can", OUT = "out";
    private static final ResourceLocation COKE_BRICK = ResourceLocation.fromNamespaceAndPath("immersiveengineering", "cokebrick");

    private IeCokeYard() {}

    /** A load on the board: as it is now, what it cokes into, and where it stands. */
    record Load(ItemStack shown, ItemStack product, BlockPos at) {}

    // --- the courier --------------------------------------------------------------------------------------------

    /** One tick of the yard, from the master's tick while the oven runs; {@code byHand} stops the courier. */
    static void tick(ServerLevel level, BlockEntity master, CokeOvenLogic.State oven, boolean byHand) {
        boolean kept = master.hasData(BlockEntityHost.DATA);
        CompoundTag yard = kept ? master.getData(BlockEntityHost.DATA).getCompound(TAG) : new CompoundTag();
        boolean changed = false;
        Optional<Carry> carry = Carry.read(yard, CARRY, level.registryAccess());
        if (carry.isPresent()) {
            Optional<Carry> on = carry.get().step(level);
            if (on.isPresent()) on.get().write(yard, CARRY, level.registryAccess());
            else {
                yard.remove(CARRY);
                arrive(level, master.getBlockPos(), oven, yard, carry.get());
                changed = true;
            }
        } else if (!byHand && Math.floorMod(level.getGameTime() + master.getBlockPos().asLong(), DECIDE_EVERY) == 0) {
            String why = plan(level, master.getBlockPos(), oven, yard, bins(level, master.getBlockPos()));
            if (yard.contains(CARRY) || !why.equals(yard.getString(WHY))) {
                yard.putString(WHY, why);
                changed = true;
            }
        }
        if (!kept && !changed) return;   // an oven with no yard keeps no data
        master.getData(BlockEntityHost.DATA).put(TAG, yard);
        if (changed) master.setChanged();
    }

    /** Starts the next carry, or says why it can't (empty: nothing to do). */
    private static String plan(ServerLevel level, BlockPos oven, CokeOvenLogic.State state, CompoundTag yard, List<HubStores.Bin> bins) {
        if (bins.isEmpty()) return "";
        IItemHandlerModifiable inv = state.getInventory();
        for (int slot : new int[] {CokeOvenLogic.OUTPUT_SLOT, CokeOvenLogic.FULL_CONTAINER_SLOT}) {   // out first: the oven never stops full
            ItemStack made = inv.getStackInSlot(slot);
            if (made.isEmpty()) continue;
            Optional<HubStores.Bin> to = HubStores.roomFor(bins, made);
            if (to.isEmpty()) return CHESTS_FULL;
            ItemStack got = made.copy();
            inv.setStackInSlot(slot, ItemStack.EMPTY);   // as the panel's Take does
            Carry.start(OUT, got, oven, to.get().at()).write(yard, CARRY, level.registryAccess());
            return "";
        }
        if (state.getTank().getFluidAmount() >= FluidType.BUCKET_VOLUME && inv.getStackInSlot(CokeOvenLogic.EMPTY_CONTAINER_SLOT).isEmpty()
                && fetch(level, yard, bins, s -> emptyCan(inv, s), 1, CAN, oven)) return "";
        ItemStack in = inv.getStackInSlot(CokeOvenLogic.INPUT_SLOT);
        int room = in.isEmpty() ? Integer.MAX_VALUE : in.getMaxStackSize() - in.getCount();
        if (room > 0) fetch(level, yard, bins, s -> coal(level, inv, s) && (in.isEmpty() || ItemStack.isSameItemSameComponents(in, s)), room, IN, oven);
        return "";
    }

    /**
     * What the courier carries to the oven: anything IE cokes, but never logs (a chest of building logs near the oven
     * isn't charred; charcoal stays the hand's at the oven).
     */
    private static boolean coal(ServerLevel level, IItemHandlerModifiable inv, ItemStack s) {
        return !s.isEmpty() && !s.is(ItemTags.LOGS) && inv.isItemValid(CokeOvenLogic.INPUT_SLOT, s) && CokeOvenRecipe.findRecipe(level, s) != null;
    }

    /** An empty fluid container the oven's container slot takes (a bucket, a jerrycan). */
    private static boolean emptyCan(IItemHandlerModifiable inv, ItemStack s) {
        return !s.isEmpty() && FluidUtil.getFluidHandler(s).isPresent() && FluidUtil.getFluidContained(s).isEmpty()
                && inv.isItemValid(CokeOvenLogic.EMPTY_CONTAINER_SLOT, s);
    }

    /** Takes up to {@code most} of the first yard stack {@code takes} accepts and sets it off to the oven. */
    private static boolean fetch(ServerLevel level, CompoundTag yard, List<HubStores.Bin> bins, Predicate<ItemStack> takes, int most,
                                 String kind, BlockPos oven) {
        Optional<HubStores.Taken> got = HubStores.take(bins, takes, most);
        got.ifPresent(t -> Carry.start(kind, t.stack(), t.from().at(), oven).write(yard, CARRY, level.registryAccess()));
        return got.isPresent();
    }

    /** The carry is set down: coal and cans go in as a hand puts them (what doesn't fit goes back), coke and cans go in a chest. */
    private static void arrive(ServerLevel level, BlockPos oven, CokeOvenLogic.State state, CompoundTag yard, Carry c) {
        List<HubStores.Bin> bins = bins(level, oven);
        IItemHandlerModifiable inv = state.getInventory();
        switch (c.kind()) {
            case IN -> HubStores.store(level, bins, c.from(), inv.insertItem(CokeOvenLogic.INPUT_SLOT, c.item().copy(), false));
            case CAN -> HubStores.store(level, bins, c.from(), inv.insertItem(CokeOvenLogic.EMPTY_CONTAINER_SLOT, c.item().copy(), false));
            default -> {
                ItemStack done = c.item().copy();
                HubStores.store(level, bins, c.to(), c.item().copy());
                ListTag list = yard.getList(DONE, Tag.TAG_COMPOUND);
                CompoundTag d = new CompoundTag();
                d.put("item", done.saveOptional(level.registryAccess()));
                d.putLong("at", c.to().asLong());
                list.add(d);
                while (list.size() > DONE_ROWS) list.remove(0);
                yard.put(DONE, list);
            }
        }
    }

    /** The containers in the yard; never an IE machine's own cells (this oven's or another's). */
    static List<HubStores.Bin> bins(ServerLevel level, BlockPos oven) {
        return HubStores.around(level, oven, RADIUS, BELOW, ABOVE, be -> be instanceof IMultiblockBE<?>);
    }

    // --- the board ----------------------------------------------------------------------------------------------

    /** Every load as a job: carried in, coking, carried out, done. {@code running}: the oven's Run and redstone settings. */
    static List<StageBoard.Entry<Load>> entries(ServerLevel level, BlockEntity master, CokeOvenLogic.State state, boolean byHand, boolean running) {
        BlockPos oven = master.getBlockPos();
        CompoundTag yard = master.hasData(BlockEntityHost.DATA) ? master.getData(BlockEntityHost.DATA).getCompound(TAG) : new CompoundTag();
        String said = byHand ? BY_HAND : !running ? OVEN_HELD : yard.getString(WHY);
        @Nullable String why = said.isEmpty() ? null : said;
        IItemHandlerModifiable inv = state.getInventory();
        List<HubStores.Bin> bins = bins(level, oven);
        int walk = bins.isEmpty() ? ProcessJob.MIN_CARRY_TICKS : Courier.ticks(oven, bins.get(0).at());
        List<StageBoard.Entry<Load>> out = new ArrayList<>();
        ItemStack in = inv.getStackInSlot(CokeOvenLogic.INPUT_SLOT);
        if (!in.isEmpty()) {   // the load in the oven: the batch under way, then the rest of the stack
            CokeOvenRecipe r = CokeOvenRecipe.findRecipe(level, in);
            int time = r == null ? 1 : Math.max(1, r.time), batches = batches(in, r), process = state.get(CokeOvenLogic.State.BURN_TIME);
            int left = process > 0 ? process + (batches - 1) * time : batches * time;
            out.add(entry(new Load(in.copy(), product(in, r), oven), 0, Math.max(left, batches * time), 1, left, running ? null : OVEN_HELD));
        }
        for (int slot : new int[] {CokeOvenLogic.OUTPUT_SLOT, CokeOvenLogic.FULL_CONTAINER_SLOT}) {   // made, waiting for the courier
            ItemStack made = inv.getStackInSlot(slot);
            if (!made.isEmpty()) out.add(entry(new Load(made.copy(), made.copy(), oven), 0, 1, 2, walk, CHESTS_FULL.equals(why) || byHand ? why : null));
        }
        Carry.read(yard, CARRY, level.registryAccess()).ifPresent(c -> {
            ItemStack item = c.item();
            if (OUT.equals(c.kind())) out.add(entry(new Load(item, item, c.to()), 0, 1, 2, c.left(), null));
            else if (IN.equals(c.kind())) {
                CokeOvenRecipe r = CokeOvenRecipe.findRecipe(level, item);
                out.add(entry(new Load(item, product(item, r), oven), c.total(), batches(item, r) * (r == null ? 1 : Math.max(1, r.time)), 0, c.left(), null));
            }
        });
        for (Tag t : yard.getList(DONE, Tag.TAG_COMPOUND)) {
            CompoundTag d = (CompoundTag) t;
            ItemStack item = ItemStack.parseOptional(level.registryAccess(), d.getCompound("item"));
            out.add(entry(new Load(item, item, BlockPos.of(d.getLong("at"))), 0, 1, 3, 0, null));
        }
        if (!byHand) {   // coal waiting in the yard's containers
            for (HubStores.Bin b : bins) {
                for (int i = 0; i < b.items().getSlots(); i++) {
                    ItemStack s = b.items().getStackInSlot(i);
                    if (!coal(level, inv, s)) continue;
                    CokeOvenRecipe r = CokeOvenRecipe.findRecipe(level, s);
                    int carry = Courier.ticks(b.at(), oven);
                    out.add(entry(new Load(s.copy(), product(s, r), b.at()), carry, batches(s, r) * Math.max(1, r.time), 0, carry, why));
                }
            }
        }
        return out;
    }

    /** How many batches a stack makes. */
    private static int batches(ItemStack s, @Nullable CokeOvenRecipe r) {
        return Math.max(1, s.getCount() / Math.max(1, r == null ? 1 : r.input.getCount()));
    }

    /** What a stack cokes into (itself if the oven doesn't coke it). */
    private static ItemStack product(ItemStack s, @Nullable CokeOvenRecipe r) {
        if (r == null) return s.copy();
        ItemStack one = r.output.get();
        return one.copyWithCount(Math.max(1, one.getCount() * batches(s, r)));
    }

    /**
     * A load's job: carry in ({@code in} ticks), coke ({@code coke}), carry out, done; at stage {@code index} with
     * {@code left} ticks of it to go, stopped for {@code why} or not.
     */
    private static StageBoard.Entry<Load> entry(Load l, int in, int coke, int index, int left, @Nullable String why) {
        int outTicks = index == 2 ? Math.max(left, ProcessJob.MIN_CARRY_TICKS) : ProcessJob.MIN_CARRY_TICKS;
        List<ProcessJob.Stage> stages = List.of(new ProcessJob.Stage(ProcessJob.Kind.CARRY, IN, Math.max(in, ProcessJob.MIN_CARRY_TICKS)),
                ProcessJob.Stage.work("coke", coke), new ProcessJob.Stage(ProcessJob.Kind.CARRY, OUT, outTicks), ProcessJob.Stage.collect());
        return new StageBoard.Entry<>(l, ProcessJob.restore(stages, index, left, why));
    }

    /** A carry in shows the coal, the coking the oven, a carry out the coke, done the chest it is in. */
    private static final HubBoard.Lookups<Load> LOOKUPS = new HubBoard.Lookups<>(Load::product, Load::at, (l, chip) ->
            switch (chip.kind()) {
                case CARRY -> IN.equals(chip.what()) ? l.shown() : l.product();
                case WORK -> new ItemStack(BuiltInRegistries.ITEM.get(COKE_BRICK));
                case COLLECT -> new ItemStack(Items.CHEST);
            });

    /** The Jobs band: a row per load, stopped first. */
    static List<MachinePanel.Job> jobs(ServerLevel level, BlockEntity master, CokeOvenLogic.State state, boolean byHand, boolean running) {
        return HubBoard.jobs(entries(level, master, state, byHand, running), LOOKUPS);
    }
}
